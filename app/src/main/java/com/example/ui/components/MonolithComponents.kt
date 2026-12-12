package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AshInk
import com.example.ui.theme.BasaltClay
import com.example.ui.theme.CarbonDepth
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.DeepShadow
import com.example.ui.theme.GraphiteClay
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk
import com.example.ui.theme.SlateClay
import com.example.ui.theme.SpatialGlass
import com.example.ui.theme.SpatialGlassBright
import com.example.ui.theme.SpecularRim

/**
 * Tactile 3D monochrome claymorphic card with layered drop shadow, vertical graphite gradient,
 * and subtle top-left specular highlight rim.
 */
@Composable
fun ClayCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "clay_card_scale"
    )

    val topColor = if (elevated) SlateClay else GraphiteClay
    val bottomColor = if (elevated) GraphiteClay else BasaltClay

    val baseModifier = modifier
        .scale(scale)
        .shadow(
            elevation = if (elevated) 18.dp else 12.dp,
            shape = shape,
            ambientColor = DeepShadow,
            spotColor = DeepShadow
        )
        .clip(shape)
        .background(
            brush = Brush.linearGradient(
                colors = listOf(topColor, bottomColor),
                start = Offset(0f, 0f),
                end = Offset(0f, Float.POSITIVE_INFINITY)
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    SpecularRim,
                    HairlineBorder,
                    Color(0x0AFFFFFF)
                ),
                start = Offset(0f, 0f),
                end = Offset(600f, 600f)
            ),
            shape = shape
        )
        .drawBehind {
            // Subtle inner clay bevel highlight along upper edge
            val radiusPx = cornerRadius.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x1EFFFFFF), Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.25f
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

    val clickableModifier = if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = PureWhite.copy(alpha = 0.2f)),
            onClick = onClick
        )
    } else {
        baseModifier
    }

    Column(
        modifier = clickableModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Floating glassmorphic spatial panel hovering above the OLED dark background.
 */
@Composable
fun SpatialGlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    bright: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(
                elevation = 24.dp,
                shape = shape,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (bright) SpatialGlassBright else SpatialGlass,
                        Color(0xD80E0E0E)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0x40FFFFFF),
                        Color(0x18FFFFFF),
                        Color(0x2AFFFFFF)
                    )
                ),
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

/**
 * Tactile high-contrast monochrome clay button (primary pure white or secondary sculpted graphite).
 */
@Composable
fun ClayButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String = "",
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val shape = RoundedCornerShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.97f else 1f,
        animationSpec = spring(stiffness = 600f),
        label = "clay_button_scale"
    )

    val containerBrush = when {
        !enabled -> Brush.verticalGradient(listOf(Color(0xFF202020), Color(0xFF171717)))
        primary -> Brush.verticalGradient(listOf(PureWhite, Color(0xFFE6E6E6)))
        else -> Brush.verticalGradient(listOf(SlateClay, GraphiteClay))
    }
    val contentColor = when {
        !enabled -> AshInk
        primary -> ObsidianVoid
        else -> ChalkInk
    }
    val borderBrush = if (primary && enabled) {
        Brush.verticalGradient(listOf(PureWhite, Color(0xFFC8C8C8)))
    } else {
        Brush.linearGradient(listOf(SpecularRim, HairlineBorder))
    }

    Row(
        modifier = modifier
            .then(if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier)
            .scale(scale)
            .minimumInteractiveComponentSize()
            .height(52.dp)
            .shadow(
                elevation = if (primary && enabled) 12.dp else 8.dp,
                shape = shape,
                ambientColor = DeepShadow,
                spotColor = DeepShadow
            )
            .clip(shape)
            .background(containerBrush)
            .border(1.dp, borderBrush, shape)
            .clickable(
                enabled = enabled && !loading,
                interactionSource = interactionSource,
                indication = ripple(color = if (primary) ObsidianVoid.copy(alpha = 0.15f) else PureWhite.copy(alpha = 0.2f)),
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Monochrome status or metadata pill with crisp hairline border.
 */
@Composable
fun MonochromePill(
    label: String,
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    icon: ImageVector? = null
) {
    val bg = if (inverted) PureWhite else Color(0xFF1F1F1F)
    val fg = if (inverted) ObsidianVoid else ChalkInk
    val border = if (inverted) PureWhite else HairlineBorder

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Recessed monochrome input field with crisp focus outline.
 */
@Composable
fun MonolithTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    leadingIcon: ImageVector? = null,
    trailingContent: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = AshInk) }
        } else null,
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, tint = SilverInk, modifier = Modifier.size(18.dp)) }
        },
        trailingIcon = trailingContent,
        singleLine = singleLine,
        maxLines = maxLines,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ChalkInk),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = CarbonDepth,
            unfocusedContainerColor = CarbonDepth,
            focusedBorderColor = PureWhite,
            unfocusedBorderColor = HairlineBorder,
            focusedLabelColor = PureWhite,
            unfocusedLabelColor = SilverInk,
            cursorColor = PureWhite
        )
    )
}

/**
 * Strict monochrome high-contrast notice/error banner (zero red/color mixing).
 */
@Composable
fun MonolithBanner(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1F1F1F))
            .border(1.5.dp, PureWhite.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = PureWhite,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = actionLabel.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = ObsidianVoid,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(PureWhite)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * Monochrome shimmer box for long-running AI synthesis (e.g., 30-60s cover generation).
 */
@Composable
fun MonochromeShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp)
) {
    val transition = rememberInfiniteTransition(label = "monochrome_shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(BasaltClay, SlateClay, BasaltClay),
                    start = Offset(progress * 600f, 0f),
                    end = Offset((progress + 0.8f) * 600f, 300f)
                )
            )
            .border(1.dp, HairlineBorder, shape)
    )
}
