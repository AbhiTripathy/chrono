package com.example.studychrono

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState

internal object D {
    val bg = Color(0xFF090E17)
    val surface = Color(0xFF111A27)
    val raised = Color(0xFF192536)
    val outline = Color(0xFF29394C)
    val text = Color(0xFFE8EFF8)
    val muted = Color(0xFF9BAEC5)
    val accent = Color(0xFF4DA8FF)
    val onAccent = Color(0xFF071321)
    val accentSoft = Color(0xFF172D46)
    val breakColor = Color(0xFF8491A3)
    val laps = listOf(accent, Color(0xFF2C72C0), Color(0xFF9ACBFF), Color(0xFF536B9E), Color(0xFF3C91BF), Color(0xFFB2C7EC))
    val zero = 0.dp
    val s4 = 4.dp; val s8 = 8.dp; val s12 = 12.dp; val s16 = 16.dp
    val s20 = 20.dp; val s24 = 24.dp; val s32 = 32.dp; val s48 = 48.dp
    val r8 = RoundedCornerShape(8.dp); val r12 = RoundedCornerShape(12.dp)
    val r16 = RoundedCornerShape(16.dp); val r24 = RoundedCornerShape(24.dp)
    val touch = 48.dp; val control = 56.dp; val hairline = 1.dp
    val timeline = 12.dp; val timelineLarge = 24.dp; val marker = 8.dp
    val xs = 11.sp; val caption = 12.sp; val small = 14.sp; val body = 16.sp
    val label = 18.sp; val heading = 24.sp; val title = 32.sp; val timeSmall = 52.sp; val time = 76.sp
    const val feedback = 120; const val content = 220; const val navigation = 280
    const val pressedScale = .975f
    const val dragThreshold = 96
    const val stagger = 45L
    val ring = 3.dp
    val chart = 112.dp
    val dockHeight = 56.dp
    val detailHandle = 48.dp
    fun <T> settle(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
    fun <T> quick(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.90f, stiffness = Spring.StiffnessMedium)
    const val enterDivisor = 8; const val exitDivisor = 12; const val stateDivisor = 4
    const val digitWidthFactor = .60f
    val easing = FastOutSlowInEasing
    val digits = TextStyle(fontFeatureSettings = "tnum", fontWeight = FontWeight.Light)
    val scheme = darkColorScheme(primary = accent, onPrimary = onAccent, background = bg, onBackground = text,
        surface = surface, onSurface = text, surfaceVariant = raised, onSurfaceVariant = muted,
        outline = outline, outlineVariant = outline, secondary = muted, onSecondary = bg,
        secondaryContainer = accentSoft, onSecondaryContainer = accent)
}

@Composable internal fun ChronoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = D.scheme, shapes = Shapes(extraSmall = D.r8, small = D.r12,
        medium = D.r16, large = D.r24, extraLarge = D.r24), content = content)
}

/** Shared interaction treatment for cards, labels and navigation. */
@Composable internal fun PressSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    quiet: Boolean = false,
    role: Role = Role.Button,
    content: @Composable BoxScope.() -> Unit
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val fill by animateColorAsState(when {
        pressed -> D.raised
        selected -> D.accentSoft
        quiet -> Color.Transparent
        else -> D.surface
    }, D.quick(), label = "surface tone")
    val outline by animateColorAsState(if (focused) D.accent else if (quiet || selected) Color.Transparent else D.outline,
        tween(D.feedback), label = "focus outline")
    val scale by animateFloatAsState(if (pressed) D.pressedScale else 1f, D.quick(), label = "press")
    Box(modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(D.r16).background(fill)
        .border(D.hairline, outline, D.r16)
        .clickable(interactionSource = interactions, indication = ripple(), role = role, onClick = onClick)
        .heightIn(min = D.touch), content = content)
}

@Composable internal fun Action(label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    primary: Boolean = false, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val fill by animateColorAsState(if (primary) D.accent else if (pressed) D.raised else D.surface,
        D.quick(), label = "button tone")
    val scale by animateFloatAsState(if (pressed) D.pressedScale else 1f, D.quick(), label = "button press")
    Button(onClick = onClick, enabled = enabled, interactionSource = source,
        modifier = modifier.height(D.control).graphicsLayer { scaleX = scale; scaleY = scale }, shape = D.r16,
        colors = ButtonDefaults.buttonColors(containerColor = fill, contentColor = if (primary) D.onAccent else D.text,
            disabledContainerColor = D.surface, disabledContentColor = D.muted),
        border = BorderStroke(D.hairline, if (focused) D.accent else if (primary && enabled) D.accent else D.outline),
        contentPadding = PaddingValues(horizontal = D.s8)) {
        Text(label, fontSize = D.small, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
