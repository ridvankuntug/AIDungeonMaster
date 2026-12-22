package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.DiceRollResult
import com.example.domain.model.DiceType
import com.example.domain.model.PendingRoll
import com.example.domain.model.RollMode
import com.example.domain.rules.RpgRulesEngine
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.ExperienceEmerald
import com.example.ui.theme.FumbleBurgundy
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson
import com.example.ui.viewmodel.DiceOverlayState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FacetedD20Emblem(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    numberText: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    glowColor: Color = accentColor.copy(alpha = 0.25f)
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) * 0.44f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 1.18f
                ),
                radius = r * 1.18f,
                center = Offset(cx, cy)
            )

            val outerPoints = (0 until 6).map { i ->
                val angle = (PI / 3.0) * i - PI / 2.0
                Offset(
                    x = cx + (r * cos(angle)).toFloat(),
                    y = cy + (r * sin(angle)).toFloat()
                )
            }
            val hexPath = Path().apply {
                moveTo(outerPoints[0].x, outerPoints[0].y)
                for (i in 1 until outerPoints.size) lineTo(outerPoints[i].x, outerPoints[i].y)
                close()
            }

            drawPath(
                path = hexPath,
                brush = Brush.linearGradient(
                    colors = listOf(accentColor.copy(alpha = 0.92f), accentColor.copy(alpha = 0.55f), ObsidianVoid),
                    start = Offset(cx - r, cy - r),
                    end = Offset(cx + r, cy + r)
                )
            )

            val innerTop = Offset(cx, cy - r * 0.56f)
            val innerRight = Offset(cx + r * 0.56f, cy + r * 0.36f)
            val innerLeft = Offset(cx - r * 0.56f, cy + r * 0.36f)

            val facePath = Path().apply {
                moveTo(innerTop.x, innerTop.y)
                lineTo(innerRight.x, innerRight.y)
                lineTo(innerLeft.x, innerLeft.y)
                close()
            }
            drawPath(path = facePath, color = ObsidianVoid.copy(alpha = 0.55f))
            drawPath(path = hexPath, color = accentColor, style = Stroke(width = w * 0.032f))
            drawPath(path = facePath, color = accentColor.copy(alpha = 0.85f), style = Stroke(width = w * 0.022f))

            val lineColor = accentColor.copy(alpha = 0.65f)
            val lw = w * 0.018f
            drawLine(lineColor, outerPoints[0], innerTop, lw)
            drawLine(lineColor, outerPoints[1], innerTop, lw)
            drawLine(lineColor, outerPoints[1], innerRight, lw)
            drawLine(lineColor, outerPoints[2], innerRight, lw)
            drawLine(lineColor, outerPoints[3], innerRight, lw)
            drawLine(lineColor, outerPoints[3], innerLeft, lw)
            drawLine(lineColor, outerPoints[4], innerLeft, lw)
            drawLine(lineColor, outerPoints[5], innerLeft, lw)
            drawLine(lineColor, outerPoints[5], innerTop, lw)
        }

        if (numberText != null) {
            Text(
                text = numberText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.25f).sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = (size.value * 0.06f).dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PendingRollCard(
    pendingRoll: PendingRoll,
    statModifier: Int,
    inspirationAvailable: Int,
    isTestModeEnabled: Boolean = false,
    onRollClick: (spendInspiration: Boolean, forcedRawRoll: Int?) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val accent = when (pendingRoll.rollMode) {
        RollMode.ADVANTAGE -> ExperienceEmerald
        RollMode.DISADVANTAGE -> VitalityCrimson
        RollMode.NORMAL -> MaterialTheme.colorScheme.primary
    }
    var useInspiration by remember(pendingRoll) { mutableStateOf(false) }
    var forcedRoll by remember(pendingRoll) { mutableStateOf<Int?>(null) }
    val canUseInspiration = inspirationAvailable > 0 && pendingRoll.rollMode != RollMode.ADVANTAGE

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_roll_card"),
        shape = RoundedCornerShape(18.dp),
        color = SlateElevated,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FacetedD20Emblem(
                    size = 44.dp,
                    numberText = if (pendingRoll.rollMode != RollMode.NORMAL) "2×" else "20",
                    accentColor = accent
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (pendingRoll.rollMode) {
                            RollMode.ADVANTAGE -> "AVANTAJLI ZAR (2D20)"
                            RollMode.DISADVANTAGE -> "DEZAVANTAJLI ZAR (2D20)"
                            RollMode.NORMAL -> "ZAR KONTROLÜ GEREKLİ"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(
                        text = pendingRoll.actionLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "DC ${pendingRoll.dc}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (pendingRoll.reason.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pendingRoll.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                val modText = RpgRulesEngine.formatModifier(statModifier)
                val modeHint = when {
                    useInspiration && pendingRoll.rollMode == RollMode.DISADVANTAGE -> " • İlham ile normale döner"
                    useInspiration || pendingRoll.rollMode == RollMode.ADVANTAGE -> " • 2 zar atılır, yüksek alınır"
                    pendingRoll.rollMode == RollMode.DISADVANTAGE -> " • 2 zar atılır, düşük alınır"
                    else -> ""
                }
                Text(
                    text = "Zar İpucu: 1D20 ${pendingRoll.stat.shortCode} ($modText) ≥ ${pendingRoll.dc}$modeHint",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            if (canUseInspiration) {
                Spacer(modifier = Modifier.height(8.dp))
                FilterChip(
                    selected = useInspiration,
                    onClick = { useInspiration = !useInspiration },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (useInspiration) CriticalGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (pendingRoll.rollMode == RollMode.DISADVANTAGE) {
                                "İlham Harca ($inspirationAvailable) → Normale Çevir"
                            } else {
                                "İlham Harca ($inspirationAvailable) → Avantajlı (2D20)"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    modifier = Modifier.testTag("use_inspiration_chip")
                )
            }
            if (isTestModeEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Test Zarı Seç (İsteğe Bağlı): ${forcedRoll?.toString() ?: "Rastgele"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CriticalGold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(null to "Rastgele", 1 to "1", 10 to "10", 15 to "15", 20 to "20").forEach { (valChoice, label) ->
                            FilterChip(
                                selected = forcedRoll == valChoice,
                                onClick = { forcedRoll = valChoice },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { onRollClick(useInspiration, forcedRoll) },
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianVoid),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("roll_d20_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Casino, contentDescription = "D20 zar at", modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                val labelPrefix = if (pendingRoll.rollMode != RollMode.NORMAL || useInspiration) "2×D20 At" else "D20 At"
                Text(
                    text = "$labelPrefix (${pendingRoll.stat.turkishName} ${RpgRulesEngine.formatModifier(statModifier)})",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun DiceRollDialog(
    state: DiceOverlayState,
    hapticsEnabled: Boolean = true,
    soundEnabled: Boolean = true,
    onContinue: () -> Unit
) {
    if (!state.isVisible) return

    val haptics = LocalHapticFeedback.current
    val soundPlayer = remember { DiceSoundPlayer() }
    DisposableEffect(soundPlayer) {
        onDispose { soundPlayer.release() }
    }

    val targetRotation = if (state.isRolling) 360f else 0f
    val rotA by animateFloatAsState(
        targetValue = targetRotation,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "dice_spin_a"
    )
    val rotB by animateFloatAsState(
        targetValue = -targetRotation,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "dice_spin_b"
    )

    LaunchedEffect(state.displayNumber, state.isRolling) {
        if (state.isRolling && soundEnabled) {
            soundPlayer.playRollTick()
        }
    }

    LaunchedEffect(state.finalResult) {
        val result = state.finalResult ?: return@LaunchedEffect
        if (hapticsEnabled) {
            haptics.performHapticFeedback(
                if (result.isCriticalSuccess || result.isCriticalFailure) HapticFeedbackType.LongPress
                else HapticFeedbackType.TextHandleMove
            )
        }
        if (soundEnabled) {
            soundPlayer.playOutcome(result.isCriticalSuccess, result.isCriticalFailure, result.isSuccess)
        }
    }

    val result = state.finalResult
    val accent = when {
        result?.isCriticalSuccess == true -> CriticalGold
        result?.isCriticalFailure == true -> FumbleBurgundy
        result?.isSuccess == true -> ExperienceEmerald
        result?.isSuccess == false -> VitalityCrimson
        state.rollMode == RollMode.ADVANTAGE -> ExperienceEmerald
        state.rollMode == RollMode.DISADVANTAGE -> VitalityCrimson
        else -> MaterialTheme.colorScheme.primary
    }
    val isDual = state.secondDisplayNumber != null

    Dialog(
        onDismissRequest = { if (!state.isRolling && result != null) onContinue() },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dice_roll_dialog")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.pendingRoll?.actionLabel ?: "D20 Kontrolü",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (state.rollMode != RollMode.NORMAL) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (state.rollMode == RollMode.ADVANTAGE) "Avantajlı Atış — Yüksek olan seçilir"
                        else "Dezavantajlı Atış — Düşük olan seçilir",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))

                if (isDual) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FacetedD20Emblem(
                                size = 104.dp,
                                numberText = state.displayNumber.toString(),
                                accentColor = accent,
                                glowColor = accent.copy(alpha = 0.35f),
                                modifier = Modifier.rotate(rotA)
                            )
                            if (!state.isRolling) {
                                Text(
                                    text = "Seçilen",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FacetedD20Emblem(
                                size = 90.dp,
                                numberText = state.secondDisplayNumber.toString(),
                                accentColor = MaterialTheme.colorScheme.outline,
                                glowColor = Color.Transparent,
                                modifier = Modifier
                                    .rotate(rotB)
                                    .alpha(if (state.isRolling) 1f else 0.45f)
                            )
                            if (!state.isRolling) {
                                Text(
                                    text = "Atılan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    FacetedD20Emblem(
                        size = 132.dp,
                        numberText = state.displayNumber.toString(),
                        accentColor = accent,
                        glowColor = accent.copy(alpha = if (state.isRolling) 0.45f else 0.3f),
                        modifier = Modifier.rotate(rotA)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (state.isRolling || result == null) {
                    Text(
                        text = if (isDual) "İki zar aynı anda dönüyor…" else "Zar dönüyor…",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    val outcomeTitle = when {
                        result.isCriticalSuccess -> "KRİTİK BAŞARI!"
                        result.isCriticalFailure -> "KRİTİK HATA!"
                        result.isSuccess == true -> "BAŞARILI"
                        else -> "BAŞARISIZ"
                    }
                    Text(text = outcomeTitle, style = MaterialTheme.typography.headlineSmall, color = accent)
                    Spacer(modifier = Modifier.height(6.dp))
                    val modStr = RpgRulesEngine.formatModifier(result.modifier)
                    Text(
                        text = "Zar ${result.rawRoll} ($modStr) = Toplam ${result.total} • DC ${result.dc ?: "-"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("dice_continue_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Hikâyeye Devam Et", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FreeDiceRollerSheet(
    lastRoll: DiceRollResult?,
    hapticsEnabled: Boolean = true,
    soundEnabled: Boolean = true,
    onRollDie: (DiceType) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val soundPlayer = remember { DiceSoundPlayer() }
    DisposableEffect(soundPlayer) {
        onDispose { soundPlayer.release() }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Serbest Zar Tepsisi", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "İstediğin zarı atabilirsin; sonuç hikâye akışına kaydedilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (lastRoll != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Son Atış (${lastRoll.diceLabel})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = lastRoll.rawRoll.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DiceType.entries.forEach { die ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (soundEnabled) soundPlayer.playRollTick()
                                onRollDie(die)
                            }
                            .testTag("free_die_${die.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Casino, contentDescription = die.label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(die.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
