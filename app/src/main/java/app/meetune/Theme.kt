package app.meetune

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult

val Ink = Color(0xFF1C1C1E)
val Ink2 = Color(0xFF6D6D72)
val Paper = Color(0xFFF8F7F5)
val DefaultTint = Color(0xFFF3B6A0)

@Composable
fun MeeTuneTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Ink, background = Paper, surface = Paper, onSurface = Ink), content = content)
}

/** Glass: translucent white + album tint, white hairline, soft top highlight. (Real backdrop blur arrives in phase 2.) */
fun Modifier.glass(shape: Shape, tint: Color, alpha: Float = 0.55f): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(
        Color.White.copy(alpha),
        tint.copy(alpha = 0.22f).compositeOver(Color.White.copy(alpha * 0.8f)))))
    .border(0.6.dp, Brush.verticalGradient(listOf(Color.White.copy(0.95f), Color.White.copy(0.35f))), shape)

fun Modifier.washBehind(tint: Color): Modifier = drawBehind {
    drawRect(Brush.radialGradient(listOf(tint.copy(0.55f), Color.Transparent),
        center = Offset(size.width * 0.2f, size.height * 0.1f), radius = size.width * 0.95f))
    drawRect(Brush.radialGradient(listOf(tint.copy(0.35f), Color.Transparent),
        center = Offset(size.width * 0.9f, size.height * 0.55f), radius = size.width))
}

/** Click without ripple. */
fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}

@Composable
fun Art(url: String?, modifier: Modifier, radius: Dp) {
    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(radius)).background(Color(0x14000000)))
}

@Composable
fun rememberTint(url: String?): State<Color> {
    val ctx = LocalContext.current
    val s = remember { mutableStateOf(DefaultTint) }
    LaunchedEffect(url) {
        if (url != null) {
            val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(url).allowHardware(false).size(96).build())
            val bmp = (r as? SuccessResult)?.drawable?.toBitmap()
            if (bmp != null) {
                val p = Palette.from(bmp).generate()
                s.value = Color(p.getLightVibrantColor(p.getVibrantColor(DefaultTint.hashCode().let { 0xFFF3B6A0.toInt() })))
            }
        }
    }
    return s
}
