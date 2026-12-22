package com.parlourcards.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parlourcards.R
import com.parlourcards.model.CardGameType
import com.parlourcards.model.RivalId
import com.parlourcards.model.SessionTally
import com.parlourcards.ui.theme.*

@Composable
fun ParlorHeroBanner(
    selectedRival: RivalId,
    totalTally: SessionTally,
    onChangeRival: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parlor_hero_banner"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, tableFinish.brassTrim.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_parlor_cards_hero_1797225250444),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x88140E0B),
                                Color(0x55140E0B),
                                Color(0xEB150F0C)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (totalTally.played > 0) {
                        Surface(
                            color = Color(0xCC241914),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "W ${totalTally.wins} · D ${totalTally.draws} · L ${totalTally.losses}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrassGoldBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = WarmIvory,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onChangeRival)
                            .testTag("hero_change_rival_chip"),
                        color = Color(0xCC241914),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(selectedRival.portraitRes),
                                contentDescription = stringResource(R.string.cd_rival_portrait),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, BrassGold, CircleShape)
                            )
                            Text(
                                text = "Rivals",
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmIvory
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RivalSelectorRow(
    selectedRival: RivalId,
    onSelectRival: (RivalId) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Rivals",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RivalId.entries.forEach { rival ->
                val selected = rival == selectedRival
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectRival(rival) }
                        .testTag("rival_selector_${rival.id}"),
                    color = if (selected) BrassGoldContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (selected) 1.8.dp else 1.dp,
                        color = if (selected) BrassGoldBright else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Image(
                            painter = painterResource(rival.portraitRes),
                            contentDescription = rival.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 1.8.dp else 1.dp,
                                    color = if (selected) BrassGoldBright else BrassOutline,
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = rival.shortName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                letterSpacing = 0.sp
                            ),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) BrassGoldBright else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = rival.defaultDifficulty.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (selected) WarmIvory else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GameCabinetCard(
    game: CardGameType,
    tally: SessionTally?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("game_card_${game.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(tableFinish.feltTop, tableFinish.feltBottom)
                        )
                    )
                    .border(
                        1.5.dp,
                        tableFinish.brassTrim.copy(alpha = 0.55f),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                MiniCardGameEmblemCanvas(
                    game = game,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )

                if (tally != null && tally.wins > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        color = ParlorEspresso.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "${tally.wins}W",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = game.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = game.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = game.deckDescriptor,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Deal ${game.title}",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniCardGameEmblemCanvas(
    game: CardGameType,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val cardH = h * 0.86f
        val cardW = cardH * 0.68f

        fun drawMiniCard(x: Float, y: Float, cw: Float, ch: Float, angle: Float = 0f, isBack: Boolean = false, accent: Color = BrassGold) {
            rotate(degrees = angle, pivot = Offset(x + cw / 2f, y + ch / 2f)) {
                drawRoundRect(
                    color = Color(0x44000000),
                    topLeft = Offset(x + 2f, y + 3f),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = if (isBack) Color(0xFF7B1B22) else PieceIvory,
                    topLeft = Offset(x, y),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(x, y),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 1.6f)
                )
                if (isBack) {
                    drawRoundRect(
                        color = BrassGold.copy(alpha = 0.65f),
                        topLeft = Offset(x + 4f, y + 4f),
                        size = Size(cw - 8f, ch - 8f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 1.1f)
                    )
                }
            }
        }

        when (game) {
            CardGameType.CRAZY_EIGHTS -> {
                // Fanned trio with bold brass-ringed Wild 8 center card
                drawMiniCard(cx - cardW * 0.95f, cy - cardH * 0.44f, cardW, cardH, angle = -16f, isBack = true)
                drawMiniCard(cx - cardW * 0.05f, cy - cardH * 0.44f, cardW, cardH, angle = 16f, isBack = false, accent = PieceCrimson)
                drawMiniCard(cx - cardW * 0.5f, cy - cardH * 0.5f, cardW, cardH, angle = 0f, isBack = false, accent = BrassGoldBright)
                // Stylized figure-8 wild emblem in center card
                val r = cardW * 0.19f
                drawCircle(BrassGoldDeep, r, Offset(cx, cy - r * 0.85f), style = Stroke(3.2f))
                drawCircle(BrassGoldDeep, r * 1.1f, Offset(cx, cy + r * 0.95f), style = Stroke(3.2f))
            }
            CardGameType.GO_FISH -> {
                // 4-of-a-kind overlapping Book stack + ocean-gold pip
                for (i in 0..3) {
                    val ox = cx - cardW * 0.85f + i * (cardW * 0.28f)
                    val oy = cy - cardH * 0.45f + (if (i % 2 == 0) -2f else 2f)
                    drawMiniCard(ox, oy, cardW * 0.84f, cardH * 0.88f, angle = -9f + i * 6f, accent = if (i == 3) BrassGoldBright else Color(0xFFBBA98E))
                }
                // Diamond pip on top card
                val px = cx + cardW * 0.36f
                val py = cy
                val d = Path().apply {
                    moveTo(px, py - 10f); lineTo(px + 8f, py); lineTo(px, py + 10f); lineTo(px - 8f, py); close()
                }
                drawPath(d, PieceCrimson)
            }
            CardGameType.WAR -> {
                // Two clashing angled royal cards with crimson & brass battle crest
                drawMiniCard(cx - cardW * 0.96f, cy - cardH * 0.44f, cardW * 0.88f, cardH * 0.88f, angle = -15f, accent = PieceCrimson)
                drawMiniCard(cx + cardW * 0.08f, cy - cardH * 0.44f, cardW * 0.88f, cardH * 0.88f, angle = 15f, accent = BrassGoldBright)
                // Central crimson & gold battle medallion
                drawCircle(ParlorEspresso, 13f, Offset(cx, cy))
                drawCircle(PieceCrimson, 11f, Offset(cx, cy))
                drawCircle(BrassGoldBright, 11f, Offset(cx, cy), style = Stroke(2f))
                // Crossed brass clash lines inside medallion
                drawLine(BrassGoldBright, Offset(cx - 5f, cy - 5f), Offset(cx + 5f, cy + 5f), strokeWidth = 2.4f)
                drawLine(BrassGoldBright, Offset(cx + 5f, cy - 5f), Offset(cx - 5f, cy + 5f), strokeWidth = 2.4f)
            }
            CardGameType.SPADES -> {
                // Two crossed trick cards with prominent obsidian/gold Spade pip
                drawMiniCard(cx - cardW * 0.8f, cy - cardH * 0.46f, cardW * 0.92f, cardH * 0.92f, angle = -12f)
                drawMiniCard(cx - cardW * 0.12f, cy - cardH * 0.46f, cardW * 0.92f, cardH * 0.92f, angle = 10f, accent = BrassGoldBright)
                // Spade glyph on right winning card
                val sx = cx + cardW * 0.34f
                val sy = cy - 2f
                val sp = Path().apply {
                    moveTo(sx, sy - 13f)
                    cubicTo(sx + 13f, sy - 1f, sx + 11f, sy + 9f, sx, sy + 4f)
                    cubicTo(sx - 11f, sy + 9f, sx - 13f, sy - 1f, sx, sy - 13f)
                    close()
                }
                drawPath(sp, PieceObsidian)
                drawRect(PieceObsidian, Offset(sx - 2.5f, sy + 3f), Size(5f, 8f))
            }
            CardGameType.GIN_RUMMY -> {
                // Fanned 3-card crimson-heart Meld Run with emerald meld underline
                val cw = cardW * 0.85f
                val ch = cardH * 0.88f
                for (i in 0..2) {
                    val x = cx - cw * 0.95f + i * (cw * 0.48f)
                    drawMiniCard(x, cy - ch * 0.52f, cw, ch, angle = (i - 1) * 7f, accent = EmeraldBaizeLight)
                    drawCircle(PieceCrimson, 4.2f, Offset(x + cw * 0.5f, cy - 2f))
                }
                drawRoundRect(
                    color = EmeraldBaizeLight,
                    topLeft = Offset(cx - cw * 0.9f, cy + ch * 0.36f),
                    size = Size(cw * 1.8f, 4.5f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
            CardGameType.CRIBBAGE -> {
                // Carved walnut Cribbage pegboard with brass tracks & crimson/gold pegs
                val bw = w * 0.90f
                val bh = h * 0.58f
                val bx = cx - bw / 2f
                val by = cy - bh / 2f
                drawRoundRect(WoodFrameInner, Offset(bx, by), Size(bw, bh), CornerRadius(14f, 14f))
                drawRoundRect(BrassGoldBright, Offset(bx, by), Size(bw, bh), CornerRadius(14f, 14f), style = Stroke(2f))
                val holes = 9
                for (i in 0..holes) {
                    val hx = bx + 12f + (i.toFloat() / holes) * (bw - 24f)
                    drawCircle(WoodFrameOuter, 2.5f, Offset(hx, by + bh * 0.33f))
                    drawCircle(WoodFrameOuter, 2.5f, Offset(hx, by + bh * 0.67f))
                }
                // Crimson & Gold pegs
                drawCircle(PieceCrimson, 5.2f, Offset(bx + bw * 0.68f, by + bh * 0.33f))
                drawCircle(BrassGoldBright, 2.2f, Offset(bx + bw * 0.68f, by + bh * 0.33f))
                drawCircle(BrassGoldBright, 5.2f, Offset(bx + bw * 0.52f, by + bh * 0.67f))
                drawCircle(ParlorEspresso, 2.0f, Offset(bx + bw * 0.52f, by + bh * 0.67f))
            }
        }
    }
}
