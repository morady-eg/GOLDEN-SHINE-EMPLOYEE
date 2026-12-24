package com.goldenshine.employee.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.ui.design.D
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pull down from the top of a screen to read it again from the server.
 *
 * 16 Dec 2026, his request: every screen that shows data can be pulled. The screen does not guess
 * what to re-read — the caller hands in the same call it already makes (one refresh of the whole
 * snapshot, or one month's reads), so a pull can never fetch something a screen would not show.
 *
 * A pull that fails on the network says so once, in one short line that clears itself; the screens
 * keep the data they already had instead of emptying.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GsPullRefresh(
    onRefresh: suspend () -> Unit,
    /** The sentence to show when the pull could not reach the server; null when it went through. */
    failure: () -> String? = { null },
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = busy,
        state = pullState,
        // The bar is part of the screen, so the spinner sits just under it instead of over the logo.
        indicator = { GsPullIndicator(pullState, busy, Modifier.align(Alignment.TopCenter)) },
        onRefresh = {
            scope.launch {
                busy = true
                notice = null
                // The reads report their own failure in state rather than throwing, so a pull compares
                // the message before and after: only something this pull caused becomes the notice.
                val before = failure()
                val threw = runCatching { onRefresh() }.isFailure
                val after = failure()
                val failureText = pullNotice(before = before, after = after, threw = threw)
                busy = false
                if (failureText != null) {
                    notice = failureText
                    delay(4_000)
                    notice = null
                }
            }
        },
        modifier = modifier,
    ) {
        content()
        val line = notice
        if (line != null) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp, start = 16.dp, end = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(D.amberBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = line,
                    color = D.amberInk,
                    fontFamily = CairoFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Normal,
                )
            }
        }
    }
}

/**
 * What a finished pull should say, if anything. A read that fails leaves its reason in the screen's
 * state instead of throwing, so only a message that was not there before the pull counts as this
 * pull's failure; a thrown error with no message of its own gets the plain line.
 */
internal fun pullNotice(
    before: String?,
    after: String?,
    threw: Boolean,
): String? =
    when {
        after != null && after != before -> after
        threw -> after ?: GENERIC_FAILURE
        else -> null
    }

/** Shown when the pull threw and the caller had nothing more specific to say. */
internal const val GENERIC_FAILURE = "مفيش اتصال بالسيرفر دلوقتي. اللي على الشاشة محفوظ زي ما هو."

/**
 * The spinner a pull shows. It hangs 60dp down, which is just under the 56dp bar every one of these
 * screens draws at the top, so a pull reads as the content being pulled and not as the logo moving.
 *
 * Drawn here rather than taken from the library so that it is unmistakable: a solid card-coloured
 * disc with the app's green ring, at full size the whole time a refresh is running, and growing in
 * as the finger drags before that.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GsPullIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val dragged = state.distanceFraction.coerceIn(0f, 1f)
    if (!isRefreshing && dragged <= 0f) return
    val shown = if (isRefreshing) 1f else dragged
    Box(
        modifier =
            modifier
                .padding(top = 60.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(D.card)
                .border(1.dp, D.green.copy(alpha = 0.35f), CircleShape)
                .alpha(shown),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = D.green,
            strokeWidth = 2.5.dp,
        )
    }
}

/** The same box, sized to a whole screen: what a screen's root uses. */
@Composable
fun GsPullRefreshScreen(
    onRefresh: suspend () -> Unit,
    failure: () -> String? = { null },
    content: @Composable BoxScope.() -> Unit,
) = GsPullRefresh(onRefresh = onRefresh, failure = failure, modifier = Modifier.fillMaxSize(), content = content)
