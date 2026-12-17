package com.taopik.mediadownloader.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import com.taopik.mediadownloader.data.Platform
import com.taopik.mediadownloader.ui.theme.DownlyColors
import com.taopik.mediadownloader.ui.theme.LocalDownlyPalette
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

/** Frosted card: Haze background blur (no liquid-glass refraction), translucent
 *  fill, subtle border, soft shadow. Falls back to solid when reduceTransparency. */
@Composable
fun Modifier.frosted(
    haze: HazeState?,
    radius: Dp = 26.dp,
    reduceTransparency: Boolean = false,
): Modifier {
    val palette = LocalDownlyPalette.current
    val shape = RoundedCornerShape(radius)
    val style = remember { HazeBlurStyle { blurRadius(22.dp) } }
    var m = this
        .shadow(if (palette.dark) 10.dp else 14.dp, shape,
            ambientColor = DownlyColors.Purple.copy(alpha = 0.12f),
            spotColor = DownlyColors.Purple.copy(alpha = 0.18f))
        .clip(shape)
    if (haze != null && !reduceTransparency) {
        m = m.hazeBlur(input = HazeInput.Sources(haze), style = style)
    }
    return m
        .background(if (reduceTransparency) palette.card else palette.cardTranslucent)
        .border(1.dp, palette.border, shape)
}

@Composable
fun FrostedCard(
    haze: HazeState?,
    modifier: Modifier = Modifier,
    radius: Dp = 26.dp,
    reduceTransparency: Boolean = false,
    contentPadding: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier.fillMaxWidth()
            .frosted(haze, radius, reduceTransparency)
            .padding(contentPadding),
    ) { content() }
}

/** Soft lavender/charcoal backdrop with two blurred color blobs (haze source). */
@Composable
fun DownlyBackdrop(modifier: Modifier = Modifier) {
    val palette = LocalDownlyPalette.current
    Box(modifier.fillMaxSize().background(palette.background)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(palette.blob, palette.blob.copy(alpha = 0f)),
                    center = Offset(size.width * 1.05f, size.height * 0.02f),
                    radius = size.width * 0.75f,
                ),
                radius = size.width * 0.75f,
                center = Offset(size.width * 1.05f, size.height * 0.02f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(palette.blob.copy(alpha = 0.7f), palette.blob.copy(alpha = 0f)),
                    center = Offset(size.width * -0.1f, size.height * 0.55f),
                    radius = size.width * 0.6f,
                ),
                radius = size.width * 0.6f,
                center = Offset(size.width * -0.1f, size.height * 0.55f),
            )
        }
    }
}

@Composable
fun PurpleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f), label = "btnScale",
    )
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(12.dp, RoundedCornerShape(50),
                spotColor = DownlyColors.Purple.copy(alpha = 0.45f))
            .clip(RoundedCornerShape(50))
            .background(
                if (enabled) DownlyColors.Purple
                else DownlyColors.Purple.copy(alpha = 0.4f),
            )
            .clickable(interaction, indication = null, enabled = enabled) { onClick() }
            .padding(horizontal = 22.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon?.invoke()
            if (icon != null) Spacer(Modifier.width(10.dp))
            Text(
                text, color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    val palette = LocalDownlyPalette.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title, style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary, modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                "$actionLabel  ›", color = DownlyColors.Purple,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    .clickable { onAction() }.padding(6.dp),
            )
        }
    }
}

@Composable
fun EmptyState(title: String, message: String) {
    val palette = LocalDownlyPalette.current
    Column(
        Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape)
                .background(DownlyColors.Purple.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(28.dp)) {
                val p = Path().apply {
                    moveTo(size.width * 0.5f, size.height * 0.08f)
                    lineTo(size.width * 0.5f, size.height * 0.62f)
                    moveTo(size.width * 0.28f, size.height * 0.44f)
                    lineTo(size.width * 0.5f, size.height * 0.66f)
                    lineTo(size.width * 0.72f, size.height * 0.44f)
                    moveTo(size.width * 0.16f, size.height * 0.86f)
                    lineTo(size.width * 0.84f, size.height * 0.86f)
                }
                drawPath(p, DownlyColors.Purple, style = Stroke(width = 5f))
            }
        }
        Spacer(Modifier.size(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        Spacer(Modifier.size(6.dp))
        Text(
            message, style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
        )
    }
}

/** Simple nominative platform marks drawn in code (no copied brand assets). */
@Composable
fun PlatformIcon(platform: Platform, size: Dp = 52.dp) {
    val palette = LocalDownlyPalette.current
    val bg = when (platform) {
        Platform.YOUTUBE -> Color.White
        Platform.TIKTOK, Platform.X -> Color(0xFF111111)
        Platform.INSTAGRAM -> Color(0xFFC13584)
        Platform.FACEBOOK -> Color(0xFF1877F2)
        else -> if (palette.dark) Color(0xFF2A2538) else Color(0xFFE9E3F7)
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.58f)) {
            val w = this.size.width; val h = this.size.height
            when (platform) {
                Platform.YOUTUBE -> {
                    drawRoundRect(Color(0xFFFF0000), cornerRadius =
                        androidx.compose.ui.geometry.CornerRadius(w * 0.22f, h * 0.22f))
                    val p = Path().apply {
                        moveTo(w * 0.42f, h * 0.32f); lineTo(w * 0.42f, h * 0.68f)
                        lineTo(w * 0.70f, h * 0.5f); close()
                    }
                    drawPath(p, Color.White)
                }
                Platform.INSTAGRAM -> {
                    drawRoundRect(Color.White, topLeft = Offset(w * 0.14f, h * 0.14f),
                        size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.72f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.22f, h * 0.22f),
                        style = Stroke(width = w * 0.09f))
                    drawCircle(Color.White, radius = w * 0.17f,
                        center = Offset(w / 2, h / 2), style = Stroke(width = w * 0.09f))
                    drawCircle(Color.White, radius = w * 0.055f,
                        center = Offset(w * 0.74f, h * 0.26f))
                }
                Platform.FACEBOOK -> {
                    val p = Path().apply {
                        moveTo(w * 0.62f, h * 0.95f); lineTo(w * 0.62f, h * 0.55f)
                        lineTo(w * 0.78f, h * 0.55f); lineTo(w * 0.82f, h * 0.38f)
                        lineTo(w * 0.62f, h * 0.38f); lineTo(w * 0.62f, h * 0.28f)
                        cubicTo(w * 0.62f, h * 0.2f, w * 0.68f, h * 0.18f, w * 0.8f, h * 0.18f)
                        lineTo(w * 0.8f, h * 0.05f); lineTo(w * 0.62f, h * 0.05f)
                        cubicTo(w * 0.45f, h * 0.05f, w * 0.4f, h * 0.16f, w * 0.4f, h * 0.3f)
                        lineTo(w * 0.4f, h * 0.38f); lineTo(w * 0.24f, h * 0.38f)
                        lineTo(w * 0.24f, h * 0.55f); lineTo(w * 0.4f, h * 0.55f)
                        lineTo(w * 0.4f, h * 0.95f); close()
                    }
                    drawPath(p, Color.White)
                }
                Platform.X -> {
                    val s = Stroke(width = w * 0.14f)
                    drawLine(Color.White, Offset(w * 0.2f, h * 0.18f), Offset(w * 0.8f, h * 0.82f), strokeWidth = w * 0.14f)
                    drawLine(Color.White, Offset(w * 0.8f, h * 0.18f), Offset(w * 0.2f, h * 0.82f), strokeWidth = w * 0.14f)
                }
                Platform.TIKTOK -> {
                    // musical-note-ish mark in cyan/pink offset
                    fun note(color: Color, dx: Float) {
                        drawCircle(color, radius = w * 0.16f, center = Offset(w * 0.38f + dx, h * 0.74f))
                        drawLine(color, Offset(w * 0.52f + dx, h * 0.74f),
                            Offset(w * 0.52f + dx, h * 0.2f), strokeWidth = w * 0.11f)
                        val p = Path().apply {
                            moveTo(w * 0.52f + dx, h * 0.2f)
                            quadraticBezierTo(w * 0.86f + dx, h * 0.24f, w * 0.8f + dx, h * 0.48f)
                            quadraticBezierTo(w * 0.72f + dx, h * 0.34f, w * 0.52f + dx, h * 0.36f)
                            close()
                        }
                        drawPath(p, color)
                    }
                    note(Color(0xFF25F4EE), -w * 0.045f)
                    note(Color(0xFFFE2C55), w * 0.045f)
                    note(Color.White, 0f)
                }
                else -> {
                    listOf(0.26f, 0.5f, 0.74f).forEach { x ->
                        drawCircle(palette.textSecondary, radius = w * 0.075f,
                            center = Offset(w * x, h * 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
fun DownlyLogoMark(size: Dp = 56.dp) {
    Box(
        Modifier.size(size)
            .shadow(10.dp, RoundedCornerShape(size * 0.3f),
                spotColor = DownlyColors.Purple.copy(alpha = 0.5f))
            .clip(RoundedCornerShape(size * 0.3f))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF8B5CF6), DownlyColors.PurpleDeep),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.58f)) {
            val w = this.size.width; val h = this.size.height
            val p = Path().apply {
                moveTo(w * 0.38f, h * 0.06f); lineTo(w * 0.62f, h * 0.06f)
                lineTo(w * 0.62f, h * 0.44f); lineTo(w * 0.84f, h * 0.44f)
                lineTo(w * 0.5f, h * 0.78f); lineTo(w * 0.16f, h * 0.44f)
                lineTo(w * 0.38f, h * 0.44f); close()
            }
            drawPath(p, Color.White)
            drawRoundRect(
                Color.White, topLeft = Offset(w * 0.14f, h * 0.86f),
                size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.1f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
            )
        }
    }
}

/** Press feedback: spring scale-down while pressed, bouncy release. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 420f), label = "pressScale",
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Staggered fade+rise entrance for cards/list items (index capped). */
@Composable
fun EnterAnim(index: Int = 0, content: @Composable () -> Unit) {
    var visible by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { visible = true }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.fadeIn(
            androidx.compose.animation.core.tween(320, delayMillis = (index.coerceAtMost(6)) * 45),
        ) + androidx.compose.animation.slideInVertically(
            androidx.compose.animation.core.spring(
                dampingRatio = 0.82f, stiffness = 320f,
            ),
        ) { it / 6 },
    ) { content() }
}
