package com.goldenshine.employee.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.ui.design.D
import com.goldenshine.employee.ui.design.DsAvatar
import com.goldenshine.employee.ui.design.DsCard
import java.io.ByteArrayOutputStream

/**
 * The photo the person picks, cropped square and compressed before it ever leaves the phone.
 *
 * The bucket takes at most 1 MB, and the free tier is charged by what is stored and served, so the
 * upload is a 512×512 JPEG at quality 85 — a few dozen kilobytes, sharp at any avatar size the app
 * draws, and never a full-resolution camera file.
 */
fun squareJpeg(
    source: Bitmap,
    zoom: Float,
    offsetX: Float,
    offsetY: Float,
    rotationDegrees: Int,
    flipped: Boolean,
    out: Int = 512,
): ByteArray {
    val matrix = Matrix()
    matrix.postRotate(rotationDegrees.toFloat())
    if (flipped) matrix.postScale(-1f, 1f)
    val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    val side = minOf(rotated.width, rotated.height).toFloat() / zoom.coerceAtLeast(1f)
    val left = ((rotated.width - side) / 2f + offsetX * rotated.width).coerceIn(0f, rotated.width - side)
    val top = ((rotated.height - side) / 2f + offsetY * rotated.height).coerceIn(0f, rotated.height - side)
    val cropped = Bitmap.createBitmap(rotated, left.toInt(), top.toInt(), side.toInt(), side.toInt())
    val scaled = Bitmap.createScaledBitmap(cropped, out, out, true)
    val bytes = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 85, bytes)
    return bytes.toByteArray()
}

/** The avatar with the camera badge: tapping it opens the photo sheet. */
@Composable
fun ProfileAvatar(
    name: String,
    bitmap: Bitmap?,
    size: Dp = 70.dp,
    ring: Color = D.purple,
    onTap: (() -> Unit)? = null,
) {
    Box {
        DsAvatar(name, size = size, ring = ring, photo = bitmap)
        if (onTap != null) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(D.green)
                        .border(2.dp, Color.White, CircleShape)
                        .pressable()
                        .clickable { onTap() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PhotoCamera, contentDescription = "تغيير الصورة", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
    }
}

/** «صورة الملف الشخصي»: camera, gallery, or remove — remove asks first, as the design does. */
@Composable
fun PhotoSheet(
    hasPhoto: Boolean,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmingRemove by remember { mutableStateOf(false) }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .pressable()
                .clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        DsCard(modifier = Modifier.fillMaxWidth().padding(10.dp), padding = 16.dp) {
            Column {
                Text("صورة الملف الشخصي", color = D.ink, fontSize = 16.sp, fontWeight = FontWeight.Normal)
                Spacer(Modifier.height(3.dp))
                Text("اختار صورتك من الكاميرا أو من صور الموبايل", color = D.muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                SheetRow(Icons.Filled.PhotoCamera, "التقاط صورة", "افتح الكاميرا وصوّر نفسك دلوقتي", D.purple) { onCamera() }
                SheetRow(Icons.Filled.PhotoLibrary, "الاختيار من المعرض", "اختار صورة موجودة على الموبايل", D.purple) { onGallery() }
                if (hasPhoto) {
                    if (!confirmingRemove) {
                        SheetRow(Icons.Filled.Delete, "إزالة الصورة", "هترجع لحرف اسمك الأول", D.redInk) { confirmingRemove = true }
                    } else {
                        Spacer(Modifier.height(6.dp))
                        Text("هترجع لحرف اسمك الأول. متأكد؟", color = D.redInk, fontSize = 12.5.sp, fontWeight = FontWeight.Normal)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "أيوة، شيلها",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(D.redInk)
                                        .pressable()
                                        .clickable { onRemove() }
                                        .padding(vertical = 10.dp),
                            )
                            Text(
                                "لا، سيبها",
                                color = D.ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(D.pill)
                                        .pressable()
                                        .clickable { confirmingRemove = false }
                                        .padding(vertical = 10.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "إلغاء",
                    color = D.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(D.pill)
                            .pressable()
                            .clickable { onDismiss() }
                            .padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun SheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .pressable()
                .clickable { onClick() }
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.size(10.dp))
        Column {
            Text(title, color = if (tint == D.redInk) D.redInk else D.ink, fontSize = 14.sp, fontWeight = FontWeight.Normal)
            Text(subtitle, color = D.muted, fontSize = 11.5.sp)
        }
    }
}

/**
 * «تعديل الصورة»: the square crop with rotate, flip and zoom, then save.
 *
 * 17 Dec 2026, his note: the sheet sits on a full dim scrim, the zoom control is a plain track with a
 * green fill and a small white thumb that actually drives the zoom while it is dragged (the Material
 * slider drew a long dark tick and a purple track), the preview shows the circle the photo is saved
 * for, and there is no hint line under anything.
 */
@Composable
fun CropScreen(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onSave: (ByteArray) -> Unit,
) {
    var zoom by remember { mutableStateOf(1f) }
    var dx by remember { mutableStateOf(0f) }
    var dy by remember { mutableStateOf(0f) }
    var rotation by remember { mutableStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    val scrimInteraction = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                // The scrim swallows taps: nothing behind the sheet can be pressed while it is open.
                // 18 Dec 2026, lint: the source is a value the scrim holds, not one built on every
                // recomposition. A new source each frame re-registers the interaction for no reason.
                .clickable(
                    indication = null,
                    interactionSource = scrimInteraction,
                ) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(D.page)
                    .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "حفظ",
                    color = D.green,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.pressable().clickable { onSave(squareJpeg(bitmap, zoom, dx, dy, rotation, flipped)) },
                )
                Spacer(Modifier.weight(1f))
                Text("تعديل الصورة", color = D.ink, fontSize = 15.sp, fontWeight = FontWeight.Normal)
                Spacer(Modifier.weight(1f))
                Text(
                    "إلغاء",
                    color = D.muted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.pressable().clickable { onCancel() },
                )
            }
            // The preview is the circle the photo is saved for: the square crop's inscribed circle is
            // exactly what the avatar draws, so what he frames here is what he gets.
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF12101B)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            // 17 Dec 2026, his report: «التدوير والعكس والتوسيط والسلايدر مش شغالين». They
                            // changed the state but nothing moved on screen, because the preview drew the
                            // untouched bitmap. The layer applies the same four transforms the save applies,
                            // so every tap and every drag shows up in the frame as it happens.
                            .graphicsLayer {
                                scaleX = if (flipped) -zoom else zoom
                                scaleY = zoom
                                rotationZ = rotation.toFloat()
                                translationX = dx * size.width
                                translationY = dy * size.height
                            }.pointerInput(Unit) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    zoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                    // Keep the frame covered: at 1x nothing moves, at 4x a quarter of the
                                    // picture can slide each way before an edge would show inside the circle.
                                    val limit = (1f - 1f / zoom) / 2f
                                    dx = (dx + pan.x / size.width).coerceIn(-limit, limit)
                                    dy = (dy + pan.y / size.height).coerceIn(-limit, limit)
                                }
                            },
                )
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val center =
                        androidx.compose.ui.geometry
                            .Offset(size.width / 2f, size.height / 2f)
                    // Everything outside the circle is dimmed, so the circle is what he is framing.
                    val outside =
                        androidx.compose.ui.graphics.Path().apply {
                            addRect(
                                androidx.compose.ui.geometry
                                    .Rect(0f, 0f, size.width, size.height),
                            )
                            addOval(
                                androidx.compose.ui.geometry
                                    .Rect(center, r),
                            )
                            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                        }
                    drawPath(outside, Color.Black.copy(alpha = 0.55f))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = r,
                        center = center,
                        style =
                            androidx.compose.ui.graphics.drawscope
                                .Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                CropTool(Icons.Filled.RotateRight, "تدوير") { rotation = (rotation + 90) % 360 }
                CropTool(Icons.Filled.Flip, "عكس") { flipped = !flipped }
                CropTool(Icons.Filled.Refresh, "توسيط") {
                    dx = 0f
                    dy = 0f
                    zoom = 1f
                }
            }
            Spacer(Modifier.height(14.dp))
            ZoomTrack(
                value = zoom,
                onChange = { zoom = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
        }
    }
}

/** The zoom control: a light track, the filled part in the app's green, and a small white thumb. */
@Composable
private fun ZoomTrack(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val min = 1f
    val max = 4f
    var width by remember { mutableStateOf(1f) }

    fun setFrom(x: Float) {
        val fraction = (x / width).coerceIn(0f, 1f)
        onChange(min + fraction * (max - min))
    }
    Box(
        modifier =
            modifier
                .height(36.dp)
                .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
                // One gesture loop for the whole track: a press jumps the thumb there, and a drag keeps it
                // under the finger. Two separate detectors used to fight over the same events, so a slow
                // drag was swallowed as a tap and the zoom never followed the finger.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        setFrom(down.position.x)
                        down.consume()
                        drag(down.id) { change ->
                            setFrom(change.position.x)
                            change.consume()
                        }
                    }
                },
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val trackH = 6.dp.toPx()
            val cy = size.height / 2f
            val r = trackH / 2f
            val thumbR = 10.dp.toPx()
            val left = thumbR
            val right = size.width - thumbR
            drawRoundRect(
                color = Color(0xFFE4DFD3),
                topLeft =
                    androidx.compose.ui.geometry
                        .Offset(left, cy - r),
                size =
                    androidx.compose.ui.geometry
                        .Size(right - left, trackH),
                cornerRadius =
                    androidx.compose.ui.geometry
                        .CornerRadius(r, r),
            )
            val fraction = ((value - min) / (max - min)).coerceIn(0f, 1f)
            val x = left + (right - left) * fraction
            drawRoundRect(
                color = Color(0xFF2DB35C),
                topLeft =
                    androidx.compose.ui.geometry
                        .Offset(left, cy - r),
                size =
                    androidx.compose.ui.geometry
                        .Size((x - left).coerceAtLeast(0f), trackH),
                cornerRadius =
                    androidx.compose.ui.geometry
                        .CornerRadius(r, r),
            )
            drawCircle(
                color = Color.White,
                radius = thumbR,
                center =
                    androidx.compose.ui.geometry
                        .Offset(x, cy),
            )
            drawCircle(
                color = Color(0xFF2DB35C),
                radius = thumbR,
                center =
                    androidx.compose.ui.geometry
                        .Offset(x, cy),
                style =
                    androidx.compose.ui.graphics.drawscope
                        .Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun CropTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier =
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .pressable()
                    .clickable { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = D.ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = D.muted, fontSize = 11.sp)
    }
}

/** Decodes a picked file, scaled down so a 12 MP camera photo never sits fully in memory. */
fun decodePicked(
    bytes: ByteArray,
    maxSide: Int = 2048,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}
