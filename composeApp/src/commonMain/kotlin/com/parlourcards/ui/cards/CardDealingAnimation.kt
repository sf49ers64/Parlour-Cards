package com.parlourcards.ui.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.parlourcards.model.CardGameType
import com.parlourcards.model.PlayMode
import com.parlourcards.ui.theme.*
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

val LocalDealSequenceId = compositionLocalOf { 0 }
val LocalIsDealing = compositionLocalOf { false }

private enum class DealLayoutStyle {
    STANDARD_HANDS,
    HANDS_WITH_DISCARD,
    WAR_SPLIT
}

private data class DealAnimationSpec(
    val totalFlights: Int,
    val style: DealLayoutStyle,
    val bannerTitle: String
)

private fun dealSpecFor(gameType: CardGameType): DealAnimationSpec = when (gameType) {
    CardGameType.CRAZY_EIGHTS -> DealAnimationSpec(
        totalFlights = 11,
        style = DealLayoutStyle.HANDS_WITH_DISCARD,
        bannerTitle = "Dealing 7-Card Hands..."
    )
    CardGameType.GO_FISH -> DealAnimationSpec(
        totalFlights = 12,
        style = DealLayoutStyle.STANDARD_HANDS,
        bannerTitle = "Dealing 7-Card Hands..."
    )
    CardGameType.WAR -> DealAnimationSpec(
        totalFlights = 12,
        style = DealLayoutStyle.WAR_SPLIT,
        bannerTitle = "Splitting 52-Card Deck..."
    )
    CardGameType.SPADES -> DealAnimationSpec(
        totalFlights = 14,
        style = DealLayoutStyle.STANDARD_HANDS,
        bannerTitle = "Dealing 13-Card Hands..."
    )
    CardGameType.GIN_RUMMY -> DealAnimationSpec(
        totalFlights = 13,
        style = DealLayoutStyle.HANDS_WITH_DISCARD,
        bannerTitle = "Dealing 10-Card Hands..."
    )
    CardGameType.CRIBBAGE -> DealAnimationSpec(
        totalFlights = 12,
        style = DealLayoutStyle.STANDARD_HANDS,
        bannerTitle = "Dealing 6-Card Hands..."
    )
}

/**
 * Full-tabletop animated riffle cut and alternating flying-card deal tailored to each card game.
 * Tapping anywhere on the overlay skips immediately to the dealt table.
 */
@Composable
fun CardDealingOverlay(
    gameType: CardGameType,
    dealSequenceId: Int,
    playMode: PlayMode,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = remember(gameType) { dealSpecFor(gameType) }
    val progressAnim = remember(dealSequenceId) { Animatable(0f) }

    LaunchedEffect(dealSequenceId) {
        progressAnim.snapTo(0f)
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 880, easing = LinearEasing)
        )
    }

    val progress = progressAnim.value
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ParlorEspresso.copy(alpha = 0.24f),
                        ParlorEspresso.copy(alpha = 0.48f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onSkip
            )
            .testTag("card_dealing_overlay"),
        contentAlignment = Alignment.Center
    ) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val cardW = 54.dp
        val cardH = 78.dp

        // Phase 1: Crisp riffle cut of the center deck (progress 0.00..0.20)
        val rifflePhase = (progress / 0.20f).coerceIn(0f, 1f)
        val riffleSplitPx = sin(rifflePhase * PI).toFloat() * with(density) { 22.dp.toPx() }
        val riffleTilt = sin(rifflePhase * PI).toFloat() * 7f

        // Center deck stack shrinks slightly as cards fly off
        val dealtFraction = ((progress - 0.18f) / 0.65f).coerceIn(0f, 1f)

        Box(contentAlignment = Alignment.Center) {
            if (dealtFraction < 0.75f) {
                CardBackView(
                    width = cardW,
                    height = cardH,
                    modifier = Modifier.graphicsLayer {
                        translationX = -riffleSplitPx + 3.dp.toPx()
                        translationY = 3.dp.toPx()
                        rotationZ = -riffleTilt
                    }
                )
            }
            if (dealtFraction < 0.90f || spec.style != DealLayoutStyle.WAR_SPLIT) {
                CardBackView(
                    width = cardW,
                    height = cardH,
                    modifier = Modifier.graphicsLayer {
                        translationX = riffleSplitPx
                        rotationZ = riffleTilt
                    }
                )
            }
        }

        // Phase 2: Alternating flying cards arcing smoothly from center deck to each seat
        val handFlightCount = if (spec.style == DealLayoutStyle.HANDS_WITH_DISCARD) {
            spec.totalFlights - 1
        } else {
            spec.totalFlights
        }
        val perSideCount = (handFlightCount / 2).coerceAtLeast(1)

        for (i in 0 until spec.totalFlights) {
            val startT = 0.16f + (i.toFloat() / spec.totalFlights.coerceAtLeast(1)) * 0.58f
            val flightSpan = 0.24f
            val localT = ((progress - startT) / flightSpan).coerceIn(0f, 1f)
            if (localT <= 0f) continue

            val ease = 1f - (1f - localT) * (1f - localT) * (1f - localT)
            val arcLift = sin(localT * PI).toFloat()

            val isDiscardCard = spec.style == DealLayoutStyle.HANDS_WITH_DISCARD && i == spec.totalFlights - 1
            val isPlayerTarget = !isDiscardCard && (i % 2 == 1)
            val sideIndex = i / 2
            val sideFrac = if (perSideCount > 1) {
                (sideIndex.toFloat() / (perSideCount - 1)) - 0.5f
            } else {
                0f
            }

            val targetX: Float
            val targetY: Float
            val targetRot: Float
            val targetScale: Float

            when {
                isDiscardCard -> {
                    targetX = maxW * 0.26f
                    targetY = -maxH * 0.03f
                    targetRot = 6f
                    targetScale = 1.04f
                }
                spec.style == DealLayoutStyle.WAR_SPLIT -> {
                    val jitterX = ((sideIndex % 3) - 1) * with(density) { 2.5.dp.toPx() }
                    targetX = -maxW * 0.28f + jitterX
                    targetY = if (isPlayerTarget) maxH * 0.28f else -maxH * 0.22f
                    targetRot = if (isPlayerTarget) -4f + (sideIndex % 3) * 3f else 4f - (sideIndex % 3) * 3f
                    targetScale = if (isPlayerTarget) 0.96f else 0.84f
                }
                else -> {
                    val fanSpread = if (isPlayerTarget) maxW * 0.62f else maxW * 0.46f
                    targetX = sideFrac * fanSpread
                    targetY = if (isPlayerTarget) maxH * 0.34f else -maxH * 0.34f
                    targetRot = sideFrac * if (isPlayerTarget) 14f else -12f
                    targetScale = if (isPlayerTarget) 0.98f else 0.74f
                }
            }

            val curveDirection = if (isDiscardCard) 1f else if (isPlayerTarget) -1f else 1f
            val curveOffsetX = arcLift * curveDirection * with(density) { 24.dp.toPx() }
            val spinRot = (1f - ease) * (if (isDiscardCard) 160f else curveDirection * 32f)

            CardBackView(
                width = cardW,
                height = cardH,
                modifier = Modifier.graphicsLayer {
                    translationX = targetX * ease + curveOffsetX
                    translationY = targetY * ease
                    rotationZ = targetRot * ease + spinRot
                    val dynamicScale = (0.94f + (targetScale - 0.94f) * ease) + arcLift * 0.14f
                    scaleX = dynamicScale
                    scaleY = dynamicScale
                    alpha = (localT * 4f).coerceIn(0f, 1f)
                }
            )
        }

        // Crisp brass dealing ribbon below center deck
        val statusText = if (spec.style == DealLayoutStyle.WAR_SPLIT) {
            val splitCards = (dealtFraction * 26f).roundToInt().coerceIn(0, 26)
            "Splitting Deck · $splitCards / 26"
        } else {
            val modeTag = if (playMode == PlayMode.PASS_AND_PLAY) "Pass & Play" else spec.bannerTitle
            if (playMode == PlayMode.PASS_AND_PLAY) "${spec.bannerTitle} ($modeTag)" else spec.bannerTitle
        }

        Surface(
            color = ParlorEspresso.copy(alpha = 0.90f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.2.dp, BrassGoldBright.copy(alpha = 0.75f)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 58.dp)
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = BrassGoldBright,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}
