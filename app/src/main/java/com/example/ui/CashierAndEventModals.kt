package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.*
import com.example.ui.theme.*

const val NAYREX_APP_VERSION = "2.1.0"
const val PREF_UPDATE_LOG = "nayrex_release_prefs"
const val KEY_LAST_SEEN_VERSION = "last_seen_release_version"

/**
 * Clean 2-pane horizontal POS cashier modal in Nayrex dark glossy navy theme.
 * Supports Counter Queue (Cash / QRIS / Tawar), Ready Pickups, Unpaid Bills, and Transfer Verification.
 */
@Composable
fun NayrexPosCashierOverlay(
    state: GameState,
    npcAgents: List<NpcCustomerAgent>,
    isProcessingPayment: Boolean,
    onServeCounterQueue: () -> Unit,
    onStartBargain: (String?) -> Unit,
    onHandoverPickup: (String) -> Unit,
    onPayOffline: (String, PaymentMethod) -> Unit,
    onVerifyTransfer: (String) -> Unit,
    onOpenReceipt: (TransactionRecord) -> Unit,
    onOpenPackageArrival: () -> Unit,
    onClose: () -> Unit
) {
    val standingQueue = remember(npcAgents) {
        npcAgents.filter {
            !it.isNanaySpecial && !it.isCourier && !it.angryLeaving &&
                (it.state == NpcState.INTERACTING || it.queueSlot in 0..1)
        }.sortedBy { if (it.queueSlot >= 0) it.queueSlot else 2 }
    }
    val readyPickups = remember(state.jobs) {
        state.jobs.filter { it.readyForPickup && it.status != JobStatus.COMPLETED }
    }
    val unpaidCustomers = remember(state.customers) {
        state.customers.filter { it.hasUnpaidBill || it.status == CustomerStatus.DUE_SOON }
    }
    val pendingTransfers = remember(state.transactions) {
        state.transactions.filter { !it.isVerified && it.method == PaymentMethod.TRANSFER }
    }
    val activeWaiter = standingQueue.firstOrNull()
        ?: npcAgents.firstOrNull { !it.isNanaySpecial && !it.isCourier && !it.angryLeaving && it.state == NpcState.WAITING }

    var activeTab by remember(activeWaiter != null, readyPickups.isNotEmpty(), pendingTransfers.isNotEmpty()) {
        mutableIntStateOf(
            when {
                activeWaiter != null || readyPickups.isNotEmpty() -> 0
                unpaidCustomers.isNotEmpty() -> 1
                else -> 2
            }
        )
    }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var cashInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050D1A))
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 940.dp)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF0F2342), Color(0xFF091529))))
                .border(2.dp, NayrexCyanBright.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
                .padding(14.dp)
                .testTag("cashier_pos_modal"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Glossy POS Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(NayrexHeaderBlueStart, NayrexDeepNavy)))
                    .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.PointOfSale, contentDescription = null, tint = NayrexCtaGoldTop, modifier = Modifier.size(22.dp))
                Text("Nayrex POS", color = NayrexCyanBright, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Text("|", color = Color(0xFF475569), fontSize = 15.sp)
                Text("Pembayaran", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (state.arrivingShipments.isNotEmpty()) {
                    Surface(
                        color = NayrexCtaGoldMid,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onOpenPackageArrival)
                            .testTag("cashier_open_package_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = NayrexCtaGoldInk, modifier = Modifier.size(14.dp))
                            Text("Paket (${state.arrivingShipments.size})", color = NayrexCtaGoldInk, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                Surface(
                    color = Color(0xFF0A1B33),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.border(1.dp, Color(0xFF334155), RoundedCornerShape(9.dp))
                ) {
                    Text(
                        "Hari ${state.day} • ${state.timeFormatted}",
                        color = Color(0xFFBAE6FD),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    color = Color(0xFF0B253A),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.border(1.dp, NayrexEmerald.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                ) {
                    Text(
                        "Kas ${formatRupiah(state.balance)}",
                        color = Color(0xFF4ADE80),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                GlossyRedCloseButton(onClick = onClose, testTag = "close_cashier_button")
            }

            // Tab Bar
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PosTabChip("Antrian (${standingQueue.size + readyPickups.size})", activeTab == 0, "pos_tab_queue") { activeTab = 0 }
                PosTabChip("Tagihan (${unpaidCustomers.size})", activeTab == 1, "pos_tab_bills") { activeTab = 1 }
                PosTabChip("Transfer & Struk (${pendingTransfers.size})", activeTab == 2, "pos_tab_transfers") { activeTab = 2 }
            }

            // Body Content
            when (activeTab) {
                0 -> {
                    val featuredPickup = readyPickups.firstOrNull()
                    if (activeWaiter != null || featuredPickup != null) {
                        val isPickup = activeWaiter == null && featuredPickup != null
                        val custName = activeWaiter?.name ?: featuredPickup!!.customerName
                        val ticketCode = if (isPickup) "AMB-${featuredPickup.id.takeLast(4).uppercase()}" else "NRX-${(activeWaiter!!.id.hashCode().and(0x3FF)).coerceIn(100, 999)}"
                        val itemName = if (isPickup) featuredPickup.type.label else if (activeWaiter!!.intentRepair) "Servis Router WiFi" else "Tagihan Internet"
                        val issueText = if (isPickup) featuredPickup.issueSummary.ifBlank { "Perangkat selesai & siap diambil" } else if (activeWaiter!!.intentRepair) "Perlu cek & servis perangkat" else "Pembayaran langganan aktif"
                        val totalAmount = if (isPickup) featuredPickup.effectiveFee else activeWaiter!!.amountDue
                        val payMethod = if (isPickup) PaymentMethod.QRIS else activeWaiter!!.paymentMethod
                        val speechText = if (isPickup) "Permisi, Mas. Mau ambil servisan." else activeWaiter!!.bubbleText.ifBlank { "Permisi, Mas. Saya mau bayar / servis di konter." }
                        val cashVal = cashInput.toLongOrNull() ?: totalAmount
                        val changeVal = (cashVal - totalAmount).coerceAtLeast(0L)

                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // LEFT TICKET CARD
                            Column(
                                modifier = Modifier
                                    .weight(0.46f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF122749))
                                    .border(1.5.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column {
                                        Text(
                                            if (isPickup) "MENGAMBIL SERVISAN" else "ANTREAN KONTER",
                                            color = Color(0xFF93C5FD),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(custName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                    }
                                    Surface(
                                        color = Color(0xFF1E3A68),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.border(1.dp, NayrexCyanBright.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    ) {
                                        Text(
                                            "NOTA #$ticketCode",
                                            color = NayrexCyanBright,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1E3A68))
                                            .border(2.dp, NayrexCyanBright.copy(alpha = 0.7f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (isPickup || (activeWaiter?.intentRepair == true)) Icons.Default.Router else Icons.Default.Wifi,
                                            contentDescription = null,
                                            tint = NayrexCyanBright,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Barang: $itemName", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("Keluhan: $issueText", color = Color(0xFFCBD5E1), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(color = Color(0xFF14532D), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            if (isPickup) "SIAP DIAMBIL" else "MENUNGGU",
                                            color = Color(0xFF4ADE80),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(color = Color(0xFF1E293B), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            if (isPickup) "Garansi" else "Sabar ${activeWaiter?.patience ?: 100}%",
                                            color = if ((activeWaiter?.patience ?: 100) < 35) Color(0xFFFCA5A5) else Color(0xFFBAE6FD),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                HorizontalDivider(color = Color(0xFF284776))

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Total", color = Color(0xFF93C5FD), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(formatRupiah(totalAmount), color = NayrexCtaGoldTop, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Dibayar dengan", color = Color(0xFF93C5FD), fontSize = 11.sp)
                                    Surface(
                                        color = if (payMethod == PaymentMethod.CASH) Color(0xFF14532D) else Color(0xFF1E3A8A),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.border(1.dp, if (payMethod == PaymentMethod.CASH) NayrexEmerald else NayrexCyanBright, RoundedCornerShape(8.dp))
                                    ) {
                                        Text(
                                            if (payMethod == PaymentMethod.CASH) "Tunai" else "QRIS / Transfer",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (standingQueue.size > 1 || readyPickups.size > 1) {
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "Antrian berikutnya: ${((standingQueue.size - 1).coerceAtLeast(0) + (readyPickups.size - if (isPickup) 1 else 0).coerceAtLeast(0))} pelanggan",
                                        color = Color(0xFF9EC3F2),
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            // RIGHT ACTION PANEL (Customer bubble + QRIS / Cash panel + Primary CTA)
                            Column(
                                modifier = Modifier
                                    .weight(0.54f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF102240))
                                    .border(1.5.dp, Color(0xFF3B82F6).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = Color(0xFF19325C),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                        Text("$custName berkata:", color = Color(0xFF93C5FD), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(speechText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }

                                if (payMethod != PaymentMethod.CASH) {
                                    // QRIS Visual Card in dark glossy navy style
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF0C1C36))
                                            .border(1.2.dp, NayrexCyanBright.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        NayrexQrisMatrix(modifier = Modifier.size(64.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("QRIS NAYREX NETWORK", color = NayrexCyanBright, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                            Text("Nominal: ${formatRupiah(totalAmount)}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("Periksa notifikasi masuk sebelum menekan terima.", color = Color(0xFF94A3B8), fontSize = 10.sp)
                                        }
                                    }
                                } else {
                                    // Cash Change Calculator
                                    OutlinedTextField(
                                        value = cashInput,
                                        onValueChange = { cashInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Uang Tunai Diterima (Opsional)", fontSize = 11.sp, color = Color(0xFF93C5FD)) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = NayrexCyanBright,
                                            unfocusedBorderColor = Color(0xFF3B82F6).copy(alpha = 0.55f)
                                        ),
                                        modifier = Modifier.fillMaxWidth().testTag("pos_cash_input")
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Kembalian:", color = Color(0xFF93C5FD), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(formatRupiah(changeVal), color = Color(0xFF4ADE80), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }

                                Spacer(Modifier.weight(1f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (!isPickup && activeWaiter?.intentRepair == true) {
                                        NayrexGoldButton(
                                            text = "Tawar & Servis",
                                            leadingIcon = Icons.Default.Handshake,
                                            testTag = "cashier_bargain_button",
                                            modifier = Modifier.weight(0.46f).height(50.dp),
                                            onClick = { onStartBargain(activeWaiter.id) }
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (isProcessingPayment) return@Button
                                            if (isPickup) {
                                                onHandoverPickup(featuredPickup.id)
                                            } else {
                                                onServeCounterQueue()
                                            }
                                        },
                                        enabled = !isProcessingPayment,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF2563EB),
                                            contentColor = Color.White,
                                            disabledContainerColor = Color(0xFF1E3A5F)
                                        ),
                                        modifier = Modifier
                                            .weight(if (!isPickup && activeWaiter?.intentRepair == true) 0.54f else 1f)
                                            .height(50.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("serve_counter_npc_button")
                                    ) {
                                        Text(
                                            if (isProcessingPayment) "Memproses..."
                                            else if (payMethod == PaymentMethod.CASH) "Terima ${formatRupiah(totalAmount)}"
                                            else "Verifikasi & Terima ${formatRupiah(totalAmount)}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Storefront, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(46.dp))
                                Text("Belum ada pelanggan menunggu di konter.", color = Color(0xFFCBD5E1), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Cek tab Tagihan atau Transfer & Struk untuk transaksi lain.", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            }
                        }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(PaymentMethod.CASH to "Tunai (Cash)", PaymentMethod.QRIS to "QRIS Nayrex").forEach { (m, label) ->
                                PosTabChip(label, selectedMethod == m, "pos_method_${m.name.lowercase()}") { selectedMethod = m }
                            }
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.weight(1f)) {
                            if (unpaidCustomers.isEmpty()) {
                                item(key = "no_bills") {
                                    Text("Semua tagihan pelanggan sudah lunas!", color = Color(0xFF4ADE80), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                                }
                            }
                            itemsIndexed(unpaidCustomers, key = { idx, c -> "${idx}_${c.id}" }) { _, cust ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF132A52))
                                        .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                        .padding(11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                        Text("Tagihan: ${formatRupiah(cust.monthlyFee)}", color = NayrexCtaGoldTop, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = { if (!isProcessingPayment) onPayOffline(cust.id, selectedMethod) },
                                        enabled = !isProcessingPayment,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White),
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("pos_pay_${cust.id}")
                                    ) {
                                        Text(if (isProcessingPayment) "Proses..." else "Terima", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
                        itemsIndexed(pendingTransfers, key = { idx, tx -> "${idx}_pend_${tx.id}" }) { _, tx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF153466))
                                    .border(1.5.dp, NayrexCyanBright, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tx.customerName} (${tx.txCode})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("${formatRupiah(tx.amount)} • ${tx.packageName}", color = NayrexCyanBright, fontSize = 10.sp)
                                }
                                Button(
                                    onClick = { onVerifyTransfer(tx.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue, contentColor = Color.White),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("pos_verify_${tx.id}")
                                ) {
                                    Text("Verifikasi", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                }
                            }
                        }
                        itemsIndexed(state.transactions.filter { it.isVerified }.take(12), key = { idx, tx -> "${idx}_ver_${tx.id}" }) { _, tx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF12274B))
                                    .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .clickable { onOpenReceipt(tx) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tx.txCode} — ${tx.customerName}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("${formatRupiah(tx.amount)} • ${tx.method.label}", color = if (tx.isExpense) Color(0xFFF87171) else Color(0xFF4ADE80), fontSize = 10.sp)
                                }
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "Lihat Struk", tint = NayrexCyanBright)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PosTabChip(label: String, active: Boolean, testTag: String, onClick: () -> Unit) {
    Surface(
        color = if (active) NayrexCtaGoldMid else Color(0xFF132A52),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.4.dp, if (active) Color(0xFFFFF3B0) else Color(0xFF3B82F6).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            label,
            color = if (active) NayrexCtaGoldInk else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun NayrexQrisMatrix(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .padding(5.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cells = 7
            val step = size.width / cells
            val pattern = listOf(
                1, 1, 1, 0, 1, 1, 1,
                1, 0, 1, 1, 1, 0, 1,
                1, 1, 1, 0, 1, 1, 1,
                0, 1, 0, 1, 0, 1, 0,
                1, 1, 1, 1, 0, 1, 1,
                1, 0, 1, 0, 1, 0, 1,
                1, 1, 1, 0, 1, 1, 1
            )
            for (r in 0 until cells) {
                for (c in 0 until cells) {
                    if (pattern[r * cells + c] == 1) {
                        drawRect(
                            color = Color(0xFF0F172A),
                            topLeft = Offset(c * step, r * step),
                            size = Size(step * 0.92f, step * 0.92f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 5-Star Post-Payment Customer Rating Celebration Modal (SS8 layout, Nayrex dark glossy theme).
 */
@Composable
fun CustomerRatingModal(
    summary: CustomerRatingSummary,
    onDone: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050D1A))
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 420.dp, max = 660.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF132A52), Color(0xFF091529))))
                .border(2.dp, NayrexCtaGoldMid, RoundedCornerShape(20.dp))
                .padding(20.dp)
                .testTag("customer_rating_modal"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Polaroid-style Portrait Card in dark navy
                Column(
                    modifier = Modifier
                        .width(108.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1B3563))
                        .border(1.5.dp, NayrexCtaGoldTop.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.verticalGradient(
                                    if (summary.isFemale) listOf(Color(0xFF6B21A8), Color(0xFF3B0764))
                                    else listOf(Color(0xFF0284C7), Color(0xFF1E3A8A))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (summary.isFemale) Icons.Default.Face3 else Icons.Default.Person,
                            contentDescription = summary.customerName,
                            tint = Color.White,
                            modifier = Modifier.size(50.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        summary.customerName,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                if (summary.isPickupHandover) "MENGAMBIL SERVISAN" else "TRANSAKSI SELESAI",
                                color = Color(0xFF93C5FD),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(summary.customerName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            Text(summary.serviceTitle, color = NayrexCyanBright, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Surface(
                            color = Color(0xFF0B1930),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(1.dp, NayrexCyanBright.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                "NOTA ${summary.ticketCode}",
                                color = NayrexCyanBright,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Customer Speech Bubble
                    Surface(
                        color = Color(0xFF0C1E3A),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().border(1.4.dp, Color(0xFF3B82F6), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            summary.comment,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF284776))

            // 5 Gold Stars + Sentiment Label
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(5) { idx ->
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = if (idx < summary.stars) NayrexCtaGoldTop else Color(0xFF334155),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Text(summary.sentimentLabel, color = Color(0xFF4ADE80), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)

            // Reward Stat Boxes
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                RatingRewardBox(Icons.Default.MonetizationOn, NayrexCtaGoldTop, "Pelunasan", formatRupiah(summary.payoutAmount), Color.White, Modifier.weight(1.2f))
                RatingRewardBox(Icons.Default.Star, Color(0xFF4ADE80), "Reputasi", "+${summary.reputationDelta}", Color(0xFF4ADE80), Modifier.weight(0.9f))
                RatingRewardBox(Icons.Default.Bolt, NayrexCyanBright, "Pengalaman", "+${summary.xpDelta} XP", NayrexCyanBright, Modifier.weight(0.9f))
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                NayrexGoldButton(
                    text = "Selesai",
                    leadingIcon = Icons.Default.Check,
                    testTag = "rating_done_button",
                    modifier = Modifier.width(156.dp).height(48.dp),
                    onClick = onDone
                )
            }
        }
    }
}

@Composable
private fun RatingRewardBox(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF102446))
            .border(1.2.dp, Color(0xFF3B82F6).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
            Text(label, color = Color(0xFF93C5FD), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

/**
 * Courier Package Arrival Modal (SS9 layout, Nayrex dark glossy theme).
 */
@Composable
fun PackageArrivalModal(
    shipments: List<StockShipment>,
    onDefer: () -> Unit,
    onAccept: (String) -> Unit
) {
    val current = shipments.firstOrNull() ?: return
    val items = buildList {
        if (current.routers > 0) add(Triple(Icons.Default.Router, "Router Dual-Band WiFi 6", "${current.routers} unit siap pasang"))
        if (current.cables > 0) add(Triple(Icons.Default.Cable, "Kabel Fiber Optic Dropcore", "${current.cables} rol gulungan"))
        if (current.connectors > 0) add(Triple(Icons.Default.SettingsInputComponent, "Konektor SC-APC & RJ45", "${current.connectors} pcs"))
        if (current.modems > 0) add(Triple(Icons.Default.Memory, "Modem ONT XPON", "${current.modems} unit cadangan"))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050D1A))
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 420.dp, max = 640.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF132A52), Color(0xFF091529))))
                .border(2.dp, NayrexCtaGoldMid, RoundedCornerShape(20.dp))
                .padding(20.dp)
                .testTag("package_arrival_modal"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NayrexCtaGoldMid.copy(alpha = 0.22f))
                        .border(1.5.dp, NayrexCtaGoldTop, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Inventory2, contentDescription = null, tint = NayrexCtaGoldTop, modifier = Modifier.size(28.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("PAKET DATANG", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Pengiriman dari ${current.supplierName}", color = Color(0xFF93C5FD), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Surface(
                    color = Color(0xFF1E3A68),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(1.dp, NayrexCyanBright, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        if (shipments.size > 1) "${shipments.size} Paket" else "Reguler",
                        color = NayrexCyanBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFF284776))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { (icon, title, detail) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0E2242))
                            .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(detail, color = Color(0xFF93C5FD), fontSize = 11.sp)
                        }
                    }
                }
            }

            Text(
                "Semua item akan langsung masuk ke gudang stok & siap dipakai di meja kerja.",
                color = Color(0xFF4ADE80),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDefer,
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF64748B)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).minimumInteractiveComponentSize().testTag("package_defer_button")
                ) {
                    Text("Nanti Dulu", color = Color(0xFFE2E8F0), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                NayrexGoldButton(
                    text = "Terima Paket",
                    leadingIcon = Icons.Default.CheckCircle,
                    testTag = "package_accept_button",
                    modifier = Modifier.width(172.dp).height(48.dp),
                    onClick = { onAccept(current.id) }
                )
            }
        }
    }
}

/**
 * Release Notes / Update Log Modal (SS10 layout, Nayrex dark glossy theme).
 */
@Composable
fun UpdateLogModal(
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD0050D1A))
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 440.dp, max = 680.dp)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF132A52), Color(0xFF091529))))
                .border(2.dp, NayrexCyanBright.copy(alpha = 0.78f), RoundedCornerShape(20.dp))
                .padding(20.dp)
                .testTag("update_log_modal"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CATATAN RILIS", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Versi $NAYREX_APP_VERSION", color = NayrexCyanBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                GlossyRedCloseButton(onClick = onDismiss, testTag = "update_log_close_button")
            }

            HorizontalDivider(color = Color(0xFF284776))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // v2.1.0
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Versi 2.1.0", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    Surface(color = NayrexCtaGoldMid, shape = RoundedCornerShape(6.dp)) {
                        Text("BARU", color = NayrexCtaGoldInk, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
                Text("YANG BARU & DIPERBAIKI", color = Color(0xFF93C5FD), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                UpdateLogBullet("Kamera 3D & Bangunan Eksterior: Semua gedung, tiang, pohon & jalan tetap terlihat saat zoom-out maksimal.")
                UpdateLogBullet("Tangan 3D & Alat Servis: Pergelangan lengan menyatu rapi dan obeng, tang crimping, solder, serta probe multimeter menempel tepat di telapak tangan.")
                UpdateLogBullet("Kasir POS Baru & Rating 5 Bintang: Tampilan Tunai & QRIS modern, anti double-tap, serta popup bintang kepuasan yang otomatis lanjut ke pelanggan berikutnya.")
                UpdateLogBullet("Kurir Paket Datang: Pesanan stok supplier kini diantar kurir membawa kardus ke konter kasir dengan popup terima paket.")
                UpdateLogBullet("AI Pegawai & Sapu 3D: Teknisi otomatis memilih tugas prioritas sesuai keahlian, selalu terlihat berjalan/bekerja, dan sapu pegawai tidak lagi terpisah.")
                UpdateLogBullet("Minigame Acak Berbasis Seed: Standar RJ45 (T568B/T568A), urutan kabel, komponen PCB rusak & quiz multimeter kini variatif tiap tiket.")
                UpdateLogBullet("Tombol Menu Upgrade Lebih Responsif: Konflik sentuh 3D preview diperbaiki dengan status BELI, UPGRADE, DIMILIKI, TERKUNCI & SALDO KURANG yang jelas.")

                HorizontalDivider(color = Color(0xFF1E3A68))

                Text("Versi 2.0.0", color = Color(0xFFCBD5E1), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Text("SEBELUMNYA", color = Color(0xFF64748B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                UpdateLogBullet("Tema gelap glossy navy dengan tombol tutup X merah, jendela kaca toko besar, dan dropdown SERVISAN beranimasi.")
                UpdateLogBullet("Papan Meja Kerja untuk memilih servisan & menentukan apakah dikerjakan sendiri atau pegawai.")
                UpdateLogBullet("Efek suara lonceng pintu masuk baru dan transisi fade hitam antar scene.")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Catatan ini dapat dibuka kembali lewat tombol Update Log di menu utama.",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                NayrexGoldButton(
                    text = "Mengerti",
                    testTag = "update_log_ok_button",
                    modifier = Modifier.width(142.dp).height(48.dp),
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
private fun UpdateLogBullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Default.Star, contentDescription = null, tint = NayrexCtaGoldTop, modifier = Modifier.padding(top = 2.dp).size(15.dp))
        Text(text, color = Color(0xFFE2E8F0), fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun GlossyRedCloseButton(onClick: () -> Unit, testTag: String) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C))))
            .border(2.dp, Color(0xFFFFD4D4), CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(18.dp))
    }
}
