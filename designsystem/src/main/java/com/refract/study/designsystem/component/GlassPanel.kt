package com.refract.study.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractDimens

/**
 * Frosted laboratory plate from the reference: square corners, milky translucent gradient,
 * crisp hairline border, soft low shadow and technical corner ticks instead of glass aurora.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    radius: Dp = RefractDimens.panelRadius,
    auroraEdge: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val c = Refract.colors
    val corner = radius.coerceAtMost(4.dp)
    val shape = RoundedCornerShape(corner)
    val fill = if (strong) c.glassFillStrong else c.glassFill
    val base = fill.copy(alpha = fill.alpha.coerceIn(0f, 1f))
    val topFill = base.copy(alpha = (base.alpha + 0.08f).coerceAtMost(1f))

    Box(
        modifier = modifier
            .shadow(
                elevation = if (strong) 8.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.12f),
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topFill, base)))
            .border(1.dp, c.glassStroke, shape),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .drawWithContent {
                    drawContent()
                    val tick = 12.dp.toPx()
                    val line = 1.dp.toPx()
                    val mark = if (c.isDark) c.inkPrimary.copy(alpha = 0.5f) else c.inkPrimary.copy(alpha = 0.32f)
                    drawLine(mark, Offset(0f, 0f), Offset(tick, 0f), strokeWidth = line)
                    drawLine(mark, Offset(0f, 0f), Offset(0f, tick), strokeWidth = line)
                    if (auroraEdge) {
                        drawRect(
                            color = c.acid,
                            topLeft = Offset(0f, size.height - 2.dp.toPx()),
                            size = Size(size.width, 2.dp.toPx()),
                        )
                    } else {
                        drawRect(
                            color = mark,
                            topLeft = Offset(size.width - tick, size.height - line),
                            size = Size(tick, line),
                        )
                    }
                },
        )
        Box(Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun PanelSheen(modifier: Modifier = Modifier) {
    val c = Refract.colors
    Box(
        modifier.drawWithContent {
            drawContent()
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (c.isDark) 0.03f else 0.20f), Color.Transparent),
                    endY = 48.dp.toPx(),
                ),
            )
        },
    )
}
