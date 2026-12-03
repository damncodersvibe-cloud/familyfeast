package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

internal object AuthColors {
    val Purple = Color(0xFF6515F5)
    val DeepPurple = Color(0xFF301078)
    val Pink = Color(0xFFFF176F)
    val PinkButton = Color(0xFFD70756)
    val Yellow = Color(0xFFFFD928)
    val Orange = Color(0xFFF79009)
    val Cream = Color(0xFFFFF9EE)
    val Ink = Color(0xFF24124D)
    val Muted = Color(0xFF6B507F)
    val Line = Color(0xFFE5D7EE)
    val White = Color.White
    val Error = Color(0xFF9D1949)
    val Success = Color(0xFF286A43)
    val PurpleGradient = listOf(Color(0xFF5300CE), Color(0xFF8613EE))
    val PinkGradient = listOf(PinkButton, Color(0xFFE00B60))
}

@OptIn(ExperimentalTextApi::class)
internal val AuthFont = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val weights = listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)
    FontFamily(weights.map { weight ->
        Font(
            R.font.auth_outfit,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    })
} else {
    FontFamily(Font(R.font.outfit))
}

@Composable
internal fun AuthFrame(
    welcome: Boolean = false,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    content: @Composable () -> Unit,
) {
    val background = Brush.verticalGradient(
        listOf(AuthColors.White, AuthColors.Cream, Color(0xFFFFF1E6)),
    )
    CompositionLocalProvider(
        LocalTextStyle provides TextStyle(
            fontFamily = AuthFont,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = AuthColors.Ink,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(background),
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
                AuthDecorations(welcome)
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .verticalScroll(scrollState)
                        .heightIn(min = maxHeight)
                        .padding(horizontal = 24.dp, vertical = if (welcome) 14.dp else 7.dp),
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
private fun AuthDecorations(welcome: Boolean) {
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val x = if (welcome) 0f else w
            val direction = if (welcome) 1 else -1
            val layer = Path().apply {
                moveTo(x, 0f)
                lineTo(x + direction * w * .52f, 0f)
                cubicTo(
                    x + direction * w * .49f, h * .065f,
                    x + direction * w * .36f, h * .075f,
                    x + direction * w * .24f, h * .07f,
                )
                cubicTo(
                    x + direction * w * .13f, h * .06f,
                    x + direction * w * .10f, h * .13f,
                    x, h * .14f,
                )
                close()
            }
            drawPath(
                layer,
                Brush.linearGradient(listOf(AuthColors.Yellow, Color(0xFFFFF0AC))),
                alpha = if (welcome) .94f else .73f,
            )
            val base = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * .92f)
                cubicTo(w * .22f, h * .88f, w * .40f, h * .985f, w * .63f, h * .94f)
                quadraticTo(w * .85f, h * .90f, w, h * .92f)
                lineTo(w, h)
                close()
            }
            drawPath(base, Color(0xFFFFE47B).copy(alpha = if (welcome) .46f else .68f))
        }
        AuthProduce(
            modifier = Modifier.align(if (welcome) Alignment.CenterStart else Alignment.TopEnd)
                .offset(x = if (welcome) (-28).dp else 19.dp, y = if (welcome) (-84).dp else 25.dp)
                .rotate(if (welcome) -24f else 18f),
            size = if (welcome) 78.dp else 55.dp,
        )
        AuthProduce(
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 24.dp, y = 12.dp).rotate(-27f),
            size = 71.dp,
        )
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
    val scale = if (large) 1.45f else 1f
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((-6 * scale).dp),
        modifier = Modifier.rotate(-4f),
    ) {
        Canvas(Modifier.size((53 * scale).dp, (34 * scale).dp)) {
            val w = size.width
            val h = size.height
            val hat = Path().apply {
                moveTo(.23f * w, .87f * h)
                lineTo(.2f * w, .67f * h)
                cubicTo(-.04f * w, .67f * h, .04f * w, .20f * h, .25f * w, .22f * h)
                cubicTo(.35f * w, -.08f * h, .66f * w, -.08f * h, .75f * w, .22f * h)
                cubicTo(.97f * w, .20f * h, 1.04f * w, .67f * h, .80f * w, .67f * h)
                lineTo(.77f * w, .87f * h)
            }
            val stroke = Stroke(width = (2.6f * scale).dp.toPx(), cap = StrokeCap.Round)
            drawPath(hat, AuthColors.DeepPurple, style = stroke)
            drawLine(AuthColors.DeepPurple, Offset(.37f * w, .70f * h), Offset(.38f * w, .84f * h), stroke.width, StrokeCap.Round)
            drawLine(AuthColors.DeepPurple, Offset(.63f * w, .70f * h), Offset(.62f * w, .84f * h), stroke.width, StrokeCap.Round)
        }
        val wordStyle = TextStyle(
            fontFamily = AuthFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (31 * scale).sp,
            lineHeight = (32 * scale).sp,
            letterSpacing = (-1.7 * scale).sp,
        )
        Text("Family", color = AuthColors.DeepPurple, style = wordStyle)
        Box(contentAlignment = Alignment.Center) {
            Text("Feast", color = AuthColors.Pink, style = wordStyle)
            Icon(
                imageVector = Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = AuthColors.Pink,
                modifier = Modifier.align(Alignment.TopEnd)
                    .offset(x = (16 * scale).dp, y = (3 * scale).dp)
                    .size((14 * scale).dp).rotate(17f),
            )
        }
    }
}

@Composable
internal fun AuthHeading(title: String, subtitle: String, large: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            title,
            color = AuthColors.DeepPurple,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (large) 32.sp else 27.sp,
            lineHeight = if (large) 34.sp else 30.sp,
            textAlign = TextAlign.Center,
        )
        Text(subtitle, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 290.dp))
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
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(if (pressed) .975f else 1f, label = "auth button press")
    val glow by animateColorAsState(
        if (pink) AuthColors.Pink.copy(alpha = if (hovered) .55f else .32f)
        else AuthColors.Purple.copy(alpha = if (hovered) .52f else .28f),
        label = "auth button shadow",
    )
    Box(
        modifier = modifier.fillMaxWidth().heightIn(min = 50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(8.dp, CircleShape, spotColor = glow, ambientColor = glow)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(if (pink) AuthColors.PinkGradient else AuthColors.PurpleGradient))
            .hoverable(interaction, enabled && !busy)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !busy,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = AuthColors.White, strokeWidth = 2.dp)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
            ) {
                Text(label, color = AuthColors.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = AuthColors.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
internal fun AuthMessage(message: String?, error: Boolean = true) {
    if (message == null) return
    val foreground = if (error) AuthColors.Error else AuthColors.Success
    Surface(
        color = foreground.copy(alpha = .07f),
        contentColor = foreground,
        border = BorderStroke(1.dp, foreground.copy(alpha = .18f)),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(message, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = foreground, fontSize = 13.sp)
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
