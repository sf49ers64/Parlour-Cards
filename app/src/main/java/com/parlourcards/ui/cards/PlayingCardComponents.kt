package com.parlourcards.ui.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parlourcards.engine.CardSeat
import com.parlourcards.engine.PlayingCard
import com.parlourcards.engine.Rank
import com.parlourcards.engine.Suit
import com.parlourcards.ui.theme.*

fun suitInkColor(suit: Suit, fourColorDeck: Boolean): Color = when {
    !fourColorDeck -> if (suit.isRed) Color(0xFFB5222A) else Color(0xFF1D1815)
    suit == Suit.HEARTS -> Color(0xFFB5222A)
    suit == Suit.DIAMONDS -> Color(0xFF1A549C)
    suit == Suit.CLUBS -> Color(0xFF186E42)
    else -> Color(0xFF1D1815)
}

@Composable
fun FeltTableFrame(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val finish = LocalTableFinish.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp),
        shape = RoundedCornerShape(24.dp),
        color = finish.frameOuter,
        border = BorderStroke(2.dp, finish.brassTrim.copy(alpha = 0.72f)),
        shadowElevation = 10.dp
    ) {
        Box(
            modifier = Modifier
                .padding(6.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(finish.feltTop, finish.feltBottom)
                    )
                )
                .border(1.2.dp, finish.brassTrim.copy(alpha = 0.35f), RoundedCornerShape(19.dp))
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
fun PlayingCardView(
    card: PlayingCard,
    fourColorDeck: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 66.dp,
    height: Dp = 96.dp,
    isPlayable: Boolean = true,
    isSelected: Boolean = false,
    isHinted: Boolean = false,
    badgeColor: Color? = null,
    badgeText: String? = null,
    onClick: (() -> Unit)? = null
) {
    val inkColor = suitInkColor(card.suit, fourColorDeck)
    val lift by animateDpAsState(
        targetValue = when {
            isSelected -> (-10).dp
            isHinted -> (-6).dp
            else -> 0.dp
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "card_lift"
    )
    val borderColor = when {
        isHinted -> HintGlow
        isSelected -> BrassGoldBright
        badgeColor != null -> badgeColor
        else -> Color(0xFFCBBBA0)
    }
    val borderWidth = if (isSelected || isHinted || badgeColor != null) 2.2.dp else 1.dp
    val cornerRadius = (width.value * 0.14f).dp.coerceIn(7.dp, 12.dp)

    Box(
        modifier = modifier
            .offset(y = lift)
            .size(width = width, height = height)
            .shadow(elevation = if (isSelected || isHinted) 8.dp else 4.dp, shape = RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFBF1), Color(0xFFF3E8D2))
                )
            )
            .border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))
            .alpha(if (isPlayable || isSelected || isHinted) 1f else 0.56f)
            .then(
                if (onClick != null) Modifier.clickable(enabled = isPlayable || isSelected, onClick = onClick)
                else Modifier
            )
            .testTag("card_${card.id}")
    ) {
        // Subtle antique inner hairline frame
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .border(0.6.dp, Color(0x33B09A76), RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp)))
        )

        val compact = width < 58.dp
        val rankSp = if (compact) 12.sp else 15.sp
        val pipSp = if (compact) 11.sp else 13.sp
        val centerSp = when {
            compact -> 20.sp
            card.rank == Rank.ACE -> 30.sp
            card.rank in listOf(Rank.JACK, Rank.QUEEN, Rank.KING) -> 24.sp
            else -> 25.sp
        }

        // Top-left corner index
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 5.dp, top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = card.rank.label,
                color = inkColor,
                fontSize = rankSp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = rankSp
            )
            Text(
                text = card.suit.symbol,
                color = inkColor,
                fontSize = pipSp,
                lineHeight = pipSp
            )
        }

        // Center emblem (ornate court medallion or crisp bold suit pip)
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (card.rank in listOf(Rank.JACK, Rank.QUEEN, Rank.KING)) {
                Surface(
                    color = inkColor.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.8.dp, BrassGold.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = card.rank.label,
                            color = inkColor,
                            fontSize = if (compact) 14.sp else 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = PlayfairDisplayFont
                        )
                        Text(
                            text = card.suit.symbol,
                            color = inkColor,
                            fontSize = if (compact) 11.sp else 14.sp
                        )
                    }
                }
            } else {
                Text(
                    text = card.suit.symbol,
                    color = inkColor,
                    fontSize = centerSp,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Bottom-right corner mini index
        if (!compact) {
            Text(
                text = "${card.rank.label}${card.suit.symbol}",
                color = inkColor.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 5.dp, bottom = 4.dp)
            )
        }

        // Optional meld / hint tag pill
        if (badgeText != null && badgeColor != null) {
            Surface(
                color = badgeColor,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
            ) {
                Text(
                    text = badgeText,
                    color = ParlorEspresso,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    width: Dp = 66.dp,
    height: Dp = 96.dp,
    isHinted: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val cornerRadius = (width.value * 0.14f).dp.coerceIn(7.dp, 12.dp)
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .shadow(elevation = if (isHinted) 8.dp else 4.dp, shape = RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFFF6ECD7))
            .border(
                width = if (isHinted) 2.2.dp else 1.dp,
                color = if (isHinted) HintGlow else Color(0xFFCBBBA0),
                shape = RoundedCornerShape(cornerRadius)
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val cr = CornerRadius(6f, 6f)
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xFF8C1E26), Color(0xFF5D1117))),
                cornerRadius = cr
            )
            drawRoundRect(
                color = BrassGold.copy(alpha = 0.85f),
                cornerRadius = cr,
                style = Stroke(width = 2.2f)
            )
            // Victorian diamond lattice
            val step = (size.width / 4.2f).coerceAtLeast(10f)
            var y = step
            while (y < size.height - 4f) {
                drawLine(
                    color = BrassGold.copy(alpha = 0.24f),
                    start = Offset(4f, y),
                    end = Offset(size.width - 4f, y),
                    strokeWidth = 1f
                )
                y += step
            }
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rx = size.width * 0.28f
            val ry = size.height * 0.22f
            drawOval(
                color = BrassGold.copy(alpha = 0.35f),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2, ry * 2)
            )
            drawOval(
                color = BrassGoldBright.copy(alpha = 0.85f),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2, ry * 2),
                style = Stroke(width = 1.6f)
            )
            drawCircle(
                color = BrassGoldBright,
                radius = minOf(size.width, size.height) * 0.08f,
                center = Offset(cx, cy)
            )
        }
    }
}

@Composable
fun CardDeckPile(
    count: Int,
    label: String,
    isHinted: Boolean = false,
    enabled: Boolean = true,
    tag: String = "deck_pile",
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 74.dp, height = 102.dp)
                .testTag(tag),
            contentAlignment = Alignment.Center
        ) {
            if (count > 0) {
                if (count > 6) {
                    Box(
                        modifier = Modifier
                            .offset(x = 4.dp, y = 4.dp)
                            .size(width = 66.dp, height = 94.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFFD5C6A8))
                    )
                }
                if (count > 2) {
                    Box(
                        modifier = Modifier
                            .offset(x = 2.dp, y = 2.dp)
                            .size(width = 66.dp, height = 94.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFFE7DAC0))
                    )
                }
                CardBackView(
                    width = 66.dp,
                    height = 94.dp,
                    isHinted = isHinted,
                    onClick = if (enabled) onClick else null
                )
                Surface(
                    color = ParlorEspresso.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (isHinted) HintGlow else BrassGold.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 4.dp)
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrassGoldBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            } else {
                Surface(
                    modifier = Modifier
                        .size(width = 66.dp, height = 94.dp)
                        .then(if (enabled && onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
                    shape = RoundedCornerShape(9.dp),
                    color = ParlorEspresso.copy(alpha = 0.35f),
                    border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.38f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Empty", style = MaterialTheme.typography.labelSmall, color = WarmSand.copy(alpha = 0.7f))
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isHinted) HintGlow else WarmSand
        )
    }
}

@Composable
fun OpponentCardFan(
    cardCount: Int,
    label: String,
    modifier: Modifier = Modifier
) {
    val isDealing = LocalIsDealing.current
    val dealSeq = LocalDealSequenceId.current
    val fanProgress = remember(dealSeq) { Animatable(if (isDealing) 0f else 1f) }

    LaunchedEffect(dealSeq, isDealing) {
        if (isDealing) {
            fanProgress.snapTo(0f)
        } else if (fanProgress.value < 1f) {
            fanProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f)
            )
        }
    }

    val p = fanProgress.value
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val visible = cardCount.coerceIn(0, 9)
        if (visible > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy((-22).dp)) {
                repeat(visible) { idx ->
                    val mid = (visible - 1) / 2f
                    val delta = idx - mid
                    CardBackView(
                        width = 36.dp,
                        height = 52.dp,
                        modifier = Modifier.graphicsLayer {
                            alpha = p.coerceIn(0f, 1f)
                            translationY = (1f - p) * 18.dp.toPx()
                            translationX = (1f - p) * (-delta * 6.dp.toPx())
                            rotationZ = (1f - p) * (delta * 3.5f)
                            val sc = 0.88f + 0.12f * p
                            scaleX = sc
                            scaleY = sc
                        }
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Surface(
            color = ParlorEspresso.copy(alpha = 0.72f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.4f))
        ) {
            Text(
                text = "$label · $cardCount",
                style = MaterialTheme.typography.labelSmall,
                color = WarmIvory,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun PlayerHandRow(
    cards: List<PlayingCard>,
    fourColorDeck: Boolean,
    playableIds: Set<String> = cards.map { it.id }.toSet(),
    selectedIds: Set<String> = emptySet(),
    hintedIds: Set<String> = emptySet(),
    badgeProvider: ((PlayingCard) -> Pair<Color, String>?)? = null,
    cardWidth: Dp = 66.dp,
    cardHeight: Dp = 96.dp,
    overlapDp: Dp = (-14).dp,
    onCardTap: (PlayingCard) -> Unit
) {
    val isDealing = LocalIsDealing.current
    val dealSeq = LocalDealSequenceId.current
    val spacing = if (cards.size <= 5) 6.dp else overlapDp
    val midIndex = (cards.size - 1) / 2f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 4.dp, start = 6.dp, end = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom
    ) {
        cards.forEachIndexed { index, card ->
            val cardProgress = remember(dealSeq, card.id) {
                Animatable(if (isDealing) 0f else 1f)
            }
            LaunchedEffect(dealSeq, isDealing) {
                if (isDealing) {
                    cardProgress.snapTo(0f)
                } else if (cardProgress.value < 1f) {
                    delay((index * 20L).coerceAtMost(200L))
                    cardProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 430f)
                    )
                }
            }

            val p = cardProgress.value
            val fanDelta = index - midIndex
            val badge = badgeProvider?.invoke(card)
            PlayingCardView(
                card = card,
                fourColorDeck = fourColorDeck,
                width = cardWidth,
                height = cardHeight,
                isPlayable = card.id in playableIds,
                isSelected = card.id in selectedIds,
                isHinted = card.id in hintedIds,
                badgeColor = badge?.first,
                badgeText = badge?.second,
                onClick = { onCardTap(card) },
                modifier = Modifier.graphicsLayer {
                    alpha = p.coerceIn(0f, 1f)
                    translationY = (1f - p) * (-24.dp.toPx())
                    rotationZ = (1f - p) * (fanDelta * 3.2f)
                    val sc = 0.88f + 0.12f * p
                    scaleX = sc
                    scaleY = sc
                }
            )
        }
    }
}

@Composable
fun PassAndPlayPrivacyOverlay(
    nextSeat: CardSeat,
    onReveal: () -> Unit
) {
    val playerLabel = if (nextSeat == CardSeat.PLAYER_ONE) "Player 1" else "Player 2"
    FeltTableFrame {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 36.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-16).dp)) {
                CardBackView(width = 52.dp, height = 74.dp)
                CardBackView(width = 52.dp, height = 74.dp)
                CardBackView(width = 52.dp, height = 74.dp)
            }
            Text(
                text = "Pass the Table to $playerLabel",
                style = MaterialTheme.typography.headlineSmall,
                color = WarmIvory,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Hands stay tucked face-down until $playerLabel is ready to look.",
                style = MaterialTheme.typography.bodyMedium,
                color = WarmSand,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onReveal,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pass_play_reveal_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrassGold,
                    contentColor = ParlorEspresso
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reveal $playerLabel's Hand", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
