package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine3d.NpcHeadProjection
import com.example.model.*
import com.example.ui.theme.*
import kotlin.math.roundToInt

/**
 * Interactive Bargaining & Service Pickup Mode Modal (DITUNGGU vs DITINGGAL).
 */
@Composable
fun ServiceNegotiationModal(
    negotiation: ServiceNegotiationState,
    currentDay: Int,
    onBargainAction: (String) -> Unit,
    onSelectPickupMode: (ServicePickupMode, Int) -> Unit,
    onToggleWarranty: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onClose: () -> Unit
) {
    val patienceColor = when {
        negotiation.patience >= 65 -> Color(0xFF16A34A)
        negotiation.patience >= 35 -> Color(0xFFF59E0B)
        else -> Color(0xFFDC2626)
    }

    NayrexGlossyModal(
        title = "Tawar-Menawar Servis",
        subtitle = "${negotiation.customerName} • ${negotiation.deviceSummary}",
        headerIcon = Icons.Default.Handshake,
        balanceText = formatRupiah(
            if (negotiation.status == BargainStatus.AGREED) negotiation.playerCounterPrice else negotiation.customerOffer
        ),
        onClose = onClose,
        closeTestTag = "bargain_close_button",
        maxWidth = 760.dp,
        maxHeightFraction = 0.90f
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top summary row: Customer Quote + Patience Meter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .border(1.5.dp, Color(0xFFBFDBFE), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(NayrexHeaderBlueStart, NayrexBlue))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = negotiation.customerName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = NayrexDeepNavy
                            )
                            Text(
                                text = "\"${negotiation.customerMessage}\"",
                                fontSize = 12.sp,
                                color = NayrexOsInk,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.5.dp, Color(0xFFBFDBFE), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Kesabaran Pelanggan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NayrexOsInkMuted)
                            Text("${negotiation.patience}%", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = patienceColor)
                        }
                        LinearProgressIndicator(
                            progress = { (negotiation.patience / 100f).coerceIn(0f, 1f) },
                            color = patienceColor,
                            trackColor = Color(0xFFE2E8F0),
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Standar: ${formatRupiah(negotiation.basePrice)}", fontSize = 10.sp, color = NayrexOsInkMuted)
                            Text("Tawaran: ${formatRupiah(negotiation.customerOffer)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NayrexBlue)
                        }
                    }
                }
            }

            // Bargaining options (only active while NEGOTIATING)
            if (negotiation.status == BargainStatus.NEGOTIATING) {
                Text("Pilih Respon Negosiasi", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = NayrexDeepNavy)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BargainChoiceChip(
                        title = "Terima Tawaran",
                        priceText = formatRupiah(negotiation.customerOffer),
                        subtitle = "Cepat & ramah",
                        accent = Color(0xFF16A34A),
                        tag = "bargain_accept_button",
                        modifier = Modifier.weight(1f)
                    ) { onBargainAction("ACCEPT_OFFER") }

                    val mid = (((negotiation.customerOffer + negotiation.basePrice) / 2L) / 5_000L) * 5_000L
                    BargainChoiceChip(
                        title = "Harga Tengah",
                        priceText = formatRupiah(mid),
                        subtitle = "Peluang deal tinggi",
                        accent = NayrexBlue,
                        tag = "bargain_mid_button",
                        modifier = Modifier.weight(1f)
                    ) { onBargainAction("COUNTER_MID") }

                    BargainChoiceChip(
                        title = "Full + Garansi",
                        priceText = formatRupiah(((negotiation.basePrice * 1.05f).toLong() / 5_000L) * 5_000L),
                        subtitle = "Bonus garansi 7 hari",
                        accent = Color(0xFF7C3AED),
                        tag = "bargain_warranty_button",
                        modifier = Modifier.weight(1f)
                    ) { onBargainAction("WARRANTY_FULL") }

                    BargainChoiceChip(
                        title = "Bertahan Tinggi",
                        priceText = formatRupiah(negotiation.basePrice),
                        subtitle = "Risiko pelanggan pergi",
                        accent = Color(0xFFDC2626),
                        tag = "bargain_firm_button",
                        modifier = Modifier.weight(1f)
                    ) { onBargainAction("FIRM_HIGH") }
                }
            } else {
                val agreed = negotiation.status == BargainStatus.AGREED
                Surface(
                    color = if (agreed) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, if (agreed) Color(0xFF16A34A) else Color(0xFFDC2626), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (agreed) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = null,
                            tint = if (agreed) Color(0xFF15803D) else Color(0xFFB91C1C)
                        )
                        Text(
                            text = if (agreed) {
                                "DEAL SEPAKAT: ${formatRupiah(negotiation.playerCounterPrice)}${if (negotiation.includeWarranty) " • Termasuk Garansi 7 Hari" else ""}"
                            } else {
                                "Pelanggan membatalkan servis dan berjalan keluar."
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (agreed) Color(0xFF166534) else Color(0xFF991B1B)
                        )
                    }
                }
            }

            // Pickup Mode Selector: DITUNGGU vs DITINGGAL
            if (negotiation.status != BargainStatus.WALKED_AWAY) {
                Text("Mode Pengerjaan & Pengambilan", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = NayrexDeepNavy)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PickupModeCard(
                        title = "Ditunggu Langsung",
                        subtitle = "Pelanggan duduk menunggu & langsung bayar selesai.",
                        selected = negotiation.chosenPickupMode == ServicePickupMode.DITUNGGU,
                        icon = Icons.Default.EventSeat,
                        tag = "pickup_mode_wait",
                        modifier = Modifier.weight(1f)
                    ) { onSelectPickupMode(ServicePickupMode.DITUNGGU, 1) }

                    PickupModeCard(
                        title = "Ditinggal (Ambil Besok/Nanti)",
                        subtitle = "Router dititip di meja servis, diambil Hari ke-${currentDay + negotiation.pickupDaysAhead}.",
                        selected = negotiation.chosenPickupMode == ServicePickupMode.DITINGGAL,
                        icon = Icons.Default.Schedule,
                        tag = "pickup_mode_leave",
                        modifier = Modifier.weight(1f)
                    ) { onSelectPickupMode(ServicePickupMode.DITINGGAL, negotiation.pickupDaysAhead) }
                }

                if (negotiation.chosenPickupMode == ServicePickupMode.DITINGGAL) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Jadwal Ambil:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NayrexOsInkMuted)
                        listOf(1 to "Besok (H+1)", 2 to "Lusa (H+2)", 3 to "3 Hari (H+3)").forEach { (days, label) ->
                            val active = negotiation.pickupDaysAhead == days
                            Surface(
                                color = if (active) NayrexBlue else Color.White,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(1.5.dp, if (active) NayrexCyanBright else Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                    .clickable { onSelectPickupMode(ServicePickupMode.DITINGGAL, days) }
                                    .testTag("pickup_days_$days")
                            ) {
                                Text(
                                    label,
                                    color = if (active) Color.White else NayrexDeepNavy,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Checkbox(
                                checked = negotiation.includeWarranty,
                                onCheckedChange = onToggleWarranty
                            )
                            Text("Garansi 7 Hari", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NayrexDeepNavy)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NayrexGoldButton(
                text = when (negotiation.status) {
                    BargainStatus.WALKED_AWAY -> "Tutup"
                    BargainStatus.AGREED -> "Konfirmasi Order (${negotiation.chosenPickupMode.badge})"
                    BargainStatus.NEGOTIATING -> "Deal & Terima (${formatRupiah(negotiation.customerOffer)})"
                },
                leadingIcon = if (negotiation.status == BargainStatus.WALKED_AWAY) Icons.Default.Close else Icons.Default.Check,
                testTag = "bargain_confirm_button",
                onClick = onConfirm
            )
        }
    }
}

@Composable
private fun BargainChoiceChip(
    title: String,
    priceText: String,
    subtitle: String,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .shadow(3.dp, RoundedCornerShape(14.dp))
            .border(1.8.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(priceText, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = NayrexDeepNavy, maxLines = 1)
            Text(subtitle, fontSize = 9.sp, color = NayrexOsInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PickupModeCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) Color(0xFFE0F2FE) else Color.White,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) NayrexBlue else Color(0xFFCBD5E1),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (selected) NayrexBlue else Color(0xFFE2E8F0)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (selected) Color.White else NayrexOsInkMuted, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = NayrexDeepNavy, maxLines = 1)
                Text(subtitle, fontSize = 10.sp, color = NayrexOsInkMuted, lineHeight = 13.sp, maxLines = 2)
            }
        }
    }
}

/**
 * Dynamic Business Event Choice Modal (Price War, Rain Pickup, Flash Sale, Genset, etc.).
 */
@Composable
fun EventChoiceModal(
    event: PendingBusinessEvent,
    currentBalance: Long,
    onChoose: (String) -> Unit,
    onClose: () -> Unit
) {
    NayrexGlossyModal(
        title = event.title,
        subtitle = "Event Bisnis • Hari ke-${event.triggeredDay}",
        headerIcon = Icons.Default.Campaign,
        balanceText = formatRupiah(currentBalance),
        ticketBadge = event.kind.tagLabel,
        onClose = onClose,
        closeTestTag = "event_close_button",
        maxWidth = 740.dp,
        maxHeightFraction = 0.86f
    ) {
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, Color(0xFFBFDBFE), RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(NayrexCtaGoldTop, NayrexCtaGoldBot))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = NayrexCtaGoldInk, modifier = Modifier.size(26.dp))
                }
                Text(
                    text = event.description,
                    fontSize = 13.sp,
                    color = NayrexDeepNavy,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            event.choices.forEachIndexed { idx, opt ->
                val affordable = opt.costRupiah <= 0L || currentBalance >= opt.costRupiah
                Surface(
                    color = if (affordable) Color.White else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .shadow(if (affordable) 4.dp else 0.dp, RoundedCornerShape(14.dp))
                        .border(
                            width = 1.8.dp,
                            color = if (idx == 0) NayrexCtaGoldMid else Color(0xFF93C5FD),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(enabled = affordable) { onChoose(opt.id) }
                        .testTag("event_choice_${opt.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = opt.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (affordable) NayrexDeepNavy else Color(0xFF94A3B8)
                            )
                            Text(
                                text = opt.effectSummary,
                                fontSize = 11.sp,
                                color = NayrexOsInkMuted,
                                lineHeight = 15.sp
                            )
                        }
                        Surface(
                            color = if (opt.costRupiah > 0L) {
                                if (affordable) Color(0xFFDBEAFE) else Color(0xFFFEE2E2)
                            } else Color(0xFFDCFCE7),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (opt.costRupiah > 0L) formatRupiah(opt.costRupiah) else "GRATIS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (opt.costRupiah > 0L) {
                                    if (affordable) NayrexDeepNavy else Color(0xFFDC2626)
                                } else Color(0xFF15803D),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dynamic comic speech bubbles + circular patience rings hovering over 3D NPC heads.
 * Strictly excludes Nanay (Secret Quest keeps bottom-center portrait dialogue bar).
 */
@Composable
fun NpcSpeechBubbleAndPatienceOverlay(
    npcAgents: List<NpcCustomerAgent>,
    projectedHeads: Map<String, NpcHeadProjection>,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val visible = remember(npcAgents, projectedHeads) {
            val rawList = npcAgents.mapNotNull { npc ->
                if (npc.isNanaySpecial) return@mapNotNull null
                val p = projectedHeads[npc.id] ?: return@mapNotNull null
                if (p.normX < 0.04f || p.normX > 0.96f || p.normY < 0.06f || p.normY > 0.94f) return@mapNotNull null
                val showPatience = npc.state == NpcState.WAITING || npc.state == NpcState.INTERACTING
                val showBubble = npc.bubbleText.isNotBlank() && (npc.bubbleTimerTicks > 0 || npc.angryLeaving)
                if (!showPatience && !showBubble) return@mapNotNull null
                Triple(npc, p.normX * widthPx, p.normY * heightPx)
            }.sortedBy { it.second }.toMutableList()

            // Horizontal collision repulsion so speech bubbles do not overlap
            val minGapPx = with(density) { 124.dp.toPx() }
            for (i in 1 until rawList.size) {
                val prev = rawList[i - 1]
                val cur = rawList[i]
                if (kotlin.math.abs(cur.third - prev.third) < with(density) { 54.dp.toPx() } &&
                    cur.second - prev.second < minGapPx
                ) {
                    val shiftedX = (prev.second + minGapPx).coerceAtMost(widthPx - with(density) { 78.dp.toPx() })
                    rawList[i] = cur.copy(second = shiftedX)
                }
            }
            rawList
        }

        visible.forEach { (npc, sx, sy) ->
            val showPatience = npc.state == NpcState.WAITING || npc.state == NpcState.INTERACTING
            val showBubble = npc.bubbleText.isNotBlank() && (npc.bubbleTimerTicks > 0 || npc.angryLeaving)
            val patienceFrac = (npc.patience / 100f).coerceIn(0f, 1f)
            val ringColor = when {
                patienceFrac > 0.65f -> Color(0xFF22C55E)
                patienceFrac > 0.40f -> Color(0xFFFACC15)
                patienceFrac > 0.20f -> Color(0xFFF97316)
                else -> Color(0xFFEF4444)
            }

            Column(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (sx - with(density) { 70.dp.toPx() }).roundToInt().coerceIn(8, (widthPx - with(density) { 148.dp.toPx() }).roundToInt().coerceAtLeast(8)),
                            (sy - with(density) { (if (showBubble) 72.dp else 36.dp).toPx() }).roundToInt().coerceIn(8, (heightPx - with(density) { 56.dp.toPx() }).roundToInt().coerceAtLeast(8))
                        )
                    }
                    .widthIn(max = 148.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (showBubble) {
                    val bubbleBg = if (npc.angryLeaving) Color(0xFFFEE2E2) else Color.White
                    val bubbleBorder = if (npc.angryLeaving) Color(0xFFDC2626) else NayrexBlue
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            color = bubbleBg,
                            shape = RoundedCornerShape(10.dp),
                            shadowElevation = 5.dp,
                            modifier = Modifier.border(1.5.dp, bubbleBorder, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = npc.bubbleText,
                                color = if (npc.angryLeaving) Color(0xFF991B1B) else NayrexDeepNavy,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        // Little comic pointer triangle
                        Canvas(modifier = Modifier.size(width = 10.dp, height = 5.dp)) {
                            val path = Path().apply {
                                moveTo(0f, 0f)
                                lineTo(size.width, 0f)
                                lineTo(size.width / 2f, size.height)
                                close()
                            }
                            drawPath(path, bubbleBg)
                            drawLine(bubbleBorder, Offset(0f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 1.5f)
                            drawLine(bubbleBorder, Offset(size.width, 0f), Offset(size.width / 2f, size.height), strokeWidth = 1.5f)
                        }
                    }
                }
                if (showPatience) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color(0xEE0B1D3A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                            drawArc(
                                color = Color.White.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 3.dp.toPx())
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * patienceFrac,
                                useCenter = false,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                                topLeft = Offset.Zero,
                                size = Size(size.width, size.height)
                            )
                        }
                        Icon(
                            imageVector = when {
                                patienceFrac > 0.55f -> Icons.Default.SentimentSatisfied
                                patienceFrac > 0.25f -> Icons.Default.SentimentNeutral
                                else -> Icons.Default.SentimentVeryDissatisfied
                            },
                            contentDescription = "Kesabaran ${npc.name} ${npc.patience}%",
                            tint = ringColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}
