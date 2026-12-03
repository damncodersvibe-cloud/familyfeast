package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppSansFontFamily
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.pressScale

/**
 * Semantic auth styling proxies mapped directly to the centralized Material 3 theme
 * so Light, Dark, and System themes remain 100% consistent and WCAG 2.2 AA accessible.
 */
internal object AuthColors {
    val Purple @Composable get() = MaterialTheme.colorScheme.primary
    val DeepPurple @Composable get() = MaterialTheme.colorScheme.onBackground
    val Pink @Composable get() = FamilyFeastThemeTokens.extended.warmAccent
    val PinkButton @Composable get() = MaterialTheme.colorScheme.primary
    val Cream @Composable get() = MaterialTheme.colorScheme.background
    val Ink @Composable get() = MaterialTheme.colorScheme.onSurface
    val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val Line @Composable get() = MaterialTheme.colorScheme.outline
    val White @Composable get() = MaterialTheme.colorScheme.surface
    val Error @Composable get() = MaterialTheme.colorScheme.error
    val Success @Composable get() = FamilyFeastThemeTokens.extended.success
}

internal val AuthFont = AppSansFontFamily

@Composable
internal fun AuthFrame(
    welcome: Boolean = false,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onBackground,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .widthIn(max = 530.dp)
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .heightIn(min = maxHeight)
                        .padding(horizontal = 24.dp, vertical = if (welcome) 20.dp else 14.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
internal fun AuthProduce(modifier: Modifier = Modifier, size: Dp = 64.dp) {
    Image(
        painter = painterResource(R.drawable.auth_tomato_basil),
        contentDescription = null,
        modifier = modifier.size(size),
    )
}

@Composable
internal fun FeastWordmark(large: Boolean = false) {
    val extended = FamilyFeastThemeTokens.extended
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (large) 44.dp else 36.dp)
                .clip(CircleShape)
                .background(extended.secondarySurface),
        ) {
            Icon(
                imageVector = Icons.Rounded.RestaurantMenu,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(if (large) 24.dp else 20.dp),
            )
        }
        Text(
            text = "Family Feast",
            style = if (large) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun AuthHeading(title: String, subtitle: String, large: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            style = if (large) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
    }
}

@Composable
internal fun AuthButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pink: Boolean = false,
    busy: Boolean = false,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        interactionSource = interaction,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .pressScale(interaction, enabled && !busy),
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun AuthMessage(message: String?, error: Boolean = true) {
    if (message == null) return
    val extended = FamilyFeastThemeTokens.extended
    val bg = if (error) MaterialTheme.colorScheme.errorContainer else extended.successContainer
    val fg = if (error) MaterialTheme.colorScheme.onErrorContainer else extended.onSuccessContainer
    val borderColor = if (error) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else extended.success.copy(alpha = 0.45f)
    Surface(
        color = bg,
        contentColor = fg,
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = if (error) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircleOutline,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
            )
        }
    }
}

@Composable
internal fun GoogleMark() {
    Canvas(Modifier.size(18.dp)) {
        val stroke = Stroke(width = size.width * .19f)
        val inset = size.width * .125f
        val ring = Size(size.width - 2 * inset, size.height - 2 * inset)
        val topLeft = Offset(inset, inset)
        drawArc(Color(0xFF4285F4), -1f, 46f, false, topLeft, ring, style = stroke)
        drawArc(Color(0xFF34A853), 45f, 95f, false, topLeft, ring, style = stroke)
        drawArc(Color(0xFFFBBC05), 140f, 64f, false, topLeft, ring, style = stroke)
        drawArc(Color(0xFFEA4335), 204f, 109f, false, topLeft, ring, style = stroke)
        drawLine(Color(0xFF4285F4), Offset(size.width * .52f, size.height * .49f), Offset(size.width * .96f, size.height * .49f), stroke.width)
    }
}
