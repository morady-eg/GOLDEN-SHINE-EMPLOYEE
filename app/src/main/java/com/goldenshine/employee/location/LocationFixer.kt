package com.goldenshine.employee.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.goldenshine.employee.domain.CheckInPolicy
import com.goldenshine.employee.domain.Fix
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One GPS fix, taken the way the Flutter card takes it: read for up to 20 seconds, keep the most
 * accurate reading, and stop early once it is good enough (25 m). The same limits apply afterwards,
 * so a weak fix is refused on the phone instead of being sent and refused by the server.
 */
class LocationFixer(
    private val context: Context,
) {
    // Lazy, not eager: building the client touches Play Services, which throws on a device (or a
    // renderer) that has none. The home screen must still draw its card there instead of crashing.
    private val client by lazy { LocationServices.getFusedLocationProviderClient(context) }

    /**
     * B2: Android 12+ lets a person grant approximate location only, which arrives as COARSE. The
     * Flutter app accepts whatever the person allowed and uses the fix it gets, so accepting only
     * FINE here would refuse a technician who chose approximate.
     */
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    /**
     * 17 Dec 2026, his note: a fix the phone already has, when it is fresh enough to use as it is.
     * A reading from the last two minutes is the same place the person is standing in, and it answers
     * instantly instead of leaving the button on «جاري تحديد موقعك» while a new fix is hunted for.
     */
    @SuppressLint("MissingPermission")
    suspend fun lastKnown(maxAgeMillis: Long = CheckInPolicy.LAST_KNOWN_MAX_AGE_MILLIS): Fix? =
        withContext(Dispatchers.Main) {
            if (!hasPermission()) return@withContext null
            val answer = CompletableDeferred<Location?>()
            runCatching {
                client.lastLocation
                    .addOnSuccessListener { loc -> if (!answer.isCompleted) answer.complete(loc) }
                    .addOnFailureListener { if (!answer.isCompleted) answer.complete(null) }
            }.onFailure { return@withContext null }
            val location = withTimeoutOrNull(2_000) { answer.await() } ?: return@withContext null
            val fix = location.toFix()
            if (fix.ageMillis <= maxAgeMillis) fix else null
        }

    @SuppressLint("MissingPermission")
    suspend fun bestFix(
        maxWaitMillis: Long = CheckInPolicy.MAX_WAIT_SECONDS * 1000L,
        goodAccuracy: Double = CheckInPolicy.GOOD_ACCURACY_METERS,
    ): Fix? =
        withContext(Dispatchers.Main) {
            if (!hasPermission()) return@withContext null
            val result = CompletableDeferred<Fix?>()
            var best: Location? = null

            val callback =
                object : LocationCallback() {
                    override fun onLocationResult(locationResult: LocationResult) {
                        for (location in locationResult.locations) {
                            val current = best
                            if (current == null || location.accuracy < current.accuracy) best = location
                        }
                        val current = best
                        if (current != null && current.accuracy <= goodAccuracy && !result.isCompleted) {
                            result.complete(current.toFix())
                        }
                    }
                }

            val request =
                LocationRequest
                    .Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
                    .setMinUpdateIntervalMillis(500L)
                    .setMaxUpdateDelayMillis(0L)
                    .build()

            client.requestLocationUpdates(request, callback, Looper.getMainLooper())

            val timeout =
                launch {
                    delay(maxWaitMillis)
                    if (!result.isCompleted) result.complete(best?.toFix())
                }

            try {
                result.await()
            } finally {
                timeout.cancel()
                client.removeLocationUpdates(callback)
            }
        }

    @Suppress("DEPRECATION")
    private fun Location.toFix(): Fix {
        val mocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) isMock else isFromMockProvider
        val age = System.currentTimeMillis() - time
        return Fix(
            lat = latitude,
            lon = longitude,
            accuracyMeters = accuracy.toDouble(),
            mocked = mocked,
            // The true age, not a clamped one: clamping made an hour-old fix look thirty seconds old,
            // so the policy could never see staleness. Only a negative age (a clock that moved) is
            // floored, and 0 is the honest floor for it.
            ageMillis = age.coerceAtLeast(0L),
        )
    }
}
