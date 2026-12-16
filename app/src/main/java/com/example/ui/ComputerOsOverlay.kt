package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.ActiveModal
import com.example.viewmodel.GameViewModel

private enum class PcApp(val title: String, val shortLabel: String, val icon: ImageVector, val accent: Color) {
    CONTROL("Network Control OLT", "Network", Icons.Default.Router, NayrexCyan),
    CUSTOMER_DB("Database Pelanggan", "Customers", Icons.Default.People, NayrexEmerald),
    BILLING("Tagihan & Penagihan", "Billing", Icons.Default.RequestQuote, NayrexAmber),
    PAYMENT_VERIF("Verifikasi Pembayaran", "Payments", Icons.Default.Verified, NayrexEmerald),
    FINANCIAL("Laporan Keuangan", "Finance", Icons.Default.AccountBalance, NayrexBlue),
    INVENTORY("Stok & Supplier", "Inventory", Icons.Default.Inventory2, Color(0xFF06B6D4)),
    EMPLOYEES("Manajemen Pegawai", "Employees", Icons.Default.Badge, NayrexViolet),
    AI_ASSISTANT("Konsultan Nayrex AI", "AI Advisor", Icons.Default.AutoAwesome, NayrexViolet),
    COMPETITORS("Analisis Kompetitor", "Competitor", Icons.Default.Analytics, NayrexCrimson),
    CALENDAR("Kalender & Event", "Calendar", Icons.Default.CalendarMonth, Color(0xFFF97316)),
    MARKETING("Kampanye Marketing", "Marketing", Icons.Default.Campaign, NayrexCyan),
    SETTINGS("Pengaturan Sistem OS", "Settings", Icons.Default.Settings, Color(0xFF64748B))
}

@Composable
fun ComputerOsOverlay(
    state: GameState,
    vm: GameViewModel,
    aiResponse: String,
    aiLoading: Boolean,
    aiError: String?,
    onClose: () -> Unit
) {
    var openWindows by remember { mutableStateOf<List<PcApp>>(emptyList()) }
    var minimizedWindows by remember { mutableStateOf<Set<PcApp>>(emptySet()) }
    var activeWindow by remember { mutableStateOf<PcApp?>(null) }
    var isMaximized by remember { mutableStateOf(false) }
    var showStartMenu by remember { mutableStateOf(false) }

    fun openAppWindow(app: PcApp) {
        showStartMenu = false
        if (app !in openWindows) {
            openWindows = openWindows + app
        }
        minimizedWindows = minimizedWindows - app
        activeWindow = app
    }

    fun minimizeWindow(app: PcApp) {
        minimizedWindows = minimizedWindows + app
        if (activeWindow == app) {
            activeWindow = openWindows.lastOrNull { it !in minimizedWindows }
        }
    }

    fun closeWindow(app: PcApp) {
        openWindows = openWindows.filter { it != app }
        minimizedWindows = minimizedWindows - app
        if (activeWindow == app) {
            activeWindow = openWindows.lastOrNull { it !in minimizedWindows }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC00A0F18))
            .clickable(enabled = false) {}
            .safeDrawingPadding()
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        // Desktop Monitor Shell
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0E1B30), Color(0xFF152744), Color(0xFF0C1627))
                    )
                )
                .border(2.dp, Color(0xFF3A4E70), RoundedCornerShape(14.dp))
        ) {
            // Desktop Workspace Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                // Desktop Icons Grid (12 Apps)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    items(PcApp.entries) { app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x551A2A44))
                                .border(1.dp, Color(0x443B5985), RoundedCornerShape(12.dp))
                                .clickable { openAppWindow(app) }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                                .testTag("pc_app_${app.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(app.accent.copy(alpha = 0.22f))
                                    .border(1.dp, app.accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(app.icon, contentDescription = app.title, tint = app.accent, modifier = Modifier.size(24.dp))
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(app.title, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }

                // Active Desktop Window Overlay
                val currentWin = activeWindow?.takeIf { it !in minimizedWindows }
                if (currentWin != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .then(
                                if (isMaximized) Modifier.fillMaxSize()
                                else Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.92f)
                            )
                            .shadow(14.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(NayrexOsBackground)
                            .border(1.5.dp, Color(0xFF47648E), RoundedCornerShape(12.dp))
                    ) {
                        // Window Title Bar with Minimize / Maximize / Close
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1A2538))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(currentWin.icon, contentDescription = null, tint = currentWin.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                currentWin.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Minimize
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(NayrexAmber)
                                        .clickable { minimizeWindow(currentWin) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Minimize", tint = NayrexOsInk, modifier = Modifier.size(15.dp))
                                }
                                // Maximize / Restore
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(NayrexEmerald)
                                        .clickable { isMaximized = !isMaximized },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.CropSquare, contentDescription = "Maximize", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                                // Close Window
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(NayrexCrimson)
                                        .clickable { closeWindow(currentWin) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Tutup Jendela", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            }
                        }

                        // Window Body
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            when (currentWin) {
                                PcApp.CONTROL -> PcControlApp(state, vm)
                                PcApp.CUSTOMER_DB -> PcCustomerDbApp(state, vm)
                                PcApp.BILLING -> PcBillingApp(state, vm)
                                PcApp.PAYMENT_VERIF -> PcPaymentVerificationApp(state, vm)
                                PcApp.FINANCIAL -> PcFinancialReportApp(state, vm)
                                PcApp.INVENTORY -> PcInventoryApp(state, vm)
                                PcApp.EMPLOYEES -> PcEmployeeApp(state, vm)
                                PcApp.AI_ASSISTANT -> PcAiApp(state, vm, aiResponse, aiLoading, aiError)
                                PcApp.COMPETITORS -> PcCompetitorAnalysisApp(state)
                                PcApp.CALENDAR -> PcCalendarEventsApp(state)
                                PcApp.MARKETING -> PcMarketingApp(state, vm)
                                PcApp.SETTINGS -> PcSystemSettingsApp(state, vm, onClose)
                            }
                        }
                    }
                }

                // Start Menu Drawer
                if (showStartMenu) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .width(270.dp)
                            .heightIn(max = 310.dp)
                            .shadow(14.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xF5141D2E))
                            .border(1.dp, NayrexCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("NAYREX OS • MENU UTAMA", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.ExtraBold)
                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            items(PcApp.entries) { app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { openAppWindow(app) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(app.icon, contentDescription = null, tint = app.accent, modifier = Modifier.size(16.dp))
                                    Text(app.title, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        HorizontalDivider(color = Color(0xFF2D4163))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { vm.manualSaveAndSync("Nayrex OS Save") }, modifier = Modifier.weight(1f)) {
                                Text("Simpan", color = NayrexEmerald, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                                Text("Keluar PC", color = NayrexCrimson, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Bottom OS Taskbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A101B))
                    .border(1.dp, Color(0xFF263652))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Start Button
                Surface(
                    color = if (showStartMenu) NayrexCyan else NayrexBlue,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { showStartMenu = !showStartMenu }.testTag("pc_start_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.Hub, contentDescription = "Start", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Start", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }

                // Running / Minimized Window Tabs
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (openWindows.isEmpty()) {
                        Text(
                            "Klik ikon aplikasi di desktop untuk membuka jendela...",
                            style = MaterialTheme.typography.labelSmall,
                            color = NayrexTextMuted,
                            modifier = Modifier.align(Alignment.CenterVertically).padding(start = 4.dp)
                        )
                    }
                    openWindows.forEach { win ->
                        val focused = activeWindow == win && win !in minimizedWindows
                        Surface(
                            color = if (focused) Color(0xFF253C61) else Color(0xFF141E30),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .border(1.dp, if (focused) NayrexCyanBright else Color(0xFF2A3B59), RoundedCornerShape(7.dp))
                                .clickable { openAppWindow(win) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(win.icon, contentDescription = null, tint = win.accent, modifier = Modifier.size(14.dp))
                                Text(win.shortLabel, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }

                // System Tray: Kas, Clock, Close PC Monitor
                Surface(
                    color = Color(0xFF152236),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { vm.openModal(ActiveModal.BUKU_KAS) }
                ) {
                    Text(
                        "Kas: ${formatRupiah(state.balance)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NayrexEmerald,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Text(
                    "Hari ${state.day} • ${state.timeFormatted}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NayrexTextSecondary
                )

                Surface(
                    color = NayrexCrimson,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(onClick = onClose).testTag("close_pc_os_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = "Tutup Monitor PC", tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("Tutup PC", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PcControlApp(state: GameState, vm: GameViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Kapasitas Jaringan OLT: ${state.usedBandwidthMbps} / ${state.bandwidthCapacityMbps} Mbps", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
        LinearProgressIndicator(
            progress = { (state.usedBandwidthMbps.toFloat() / state.bandwidthCapacityMbps.coerceAtLeast(1)).coerceIn(0f, 1f) },
            color = NayrexBlue,
            modifier = Modifier.fillMaxWidth().height(10.dp)
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.customers, key = { it.id }) { cust ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(NayrexOsSurface)
                        .border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cust.name, fontWeight = FontWeight.Bold, color = NayrexOsInk)
                        Text("Sinyal: ${cust.signalQuality}% | Tagihan: ${if (cust.hasUnpaidBill) "BELUM LUNAS" else "Lunas"}", style = MaterialTheme.typography.labelSmall, color = if (cust.hasUnpaidBill) NayrexCrimson else NayrexEmerald)
                    }
                    Button(
                        onClick = { vm.toggleCustomerSuspension(cust.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (cust.status == CustomerStatus.SUSPENDED) NayrexEmerald else NayrexCrimson
                        )
                    ) {
                        Text(if (cust.status == CustomerStatus.SUSPENDED) "Aktifkan" else "Suspend")
                    }
                }
            }
        }
    }
}

@Composable
private fun PcCustomerDbApp(state: GameState, vm: GameViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Orderan Lapangan (${state.jobs.count { it.status != JobStatus.COMPLETED }})", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(state.jobs.filter { it.status != JobStatus.COMPLETED }, key = { idx, job -> "${idx}_${job.id}" }) { _, job ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NayrexOsSurface)
                            .border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${job.customerName} (${job.zone.displayName})", fontWeight = FontWeight.Bold, color = NayrexOsInk)
                            Text(formatRupiah(job.rewardFee), color = NayrexEmerald, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        }
                        Text("${job.type.label} • ${job.issueSummary}", style = MaterialTheme.typography.bodySmall, color = NayrexOsInkMuted)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { vm.startFieldJob(job) },
                                colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("start_job_${job.id}")
                            ) { Text("Turun Lapangan 3D", style = MaterialTheme.typography.labelSmall) }

                            val freeTech = state.employees.firstOrNull {
                                (it.role == EmployeeRole.INSTALL_TECH || it.role == EmployeeRole.SERVICE_TECH) && it.assignedJobId == null
                            }
                            if (job.assignedEmployeeId == null && freeTech != null) {
                                OutlinedButton(onClick = { vm.assignJobToEmployee(job.id, freeTech.id) }) {
                                    Text("Kirim ${freeTech.name.substringBefore(" ")}", color = NayrexOsInk, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("Pelanggan Terdaftar (${state.customers.size})", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.customers, key = { it.id }) { cust ->
                    val pkg = state.packages.firstOrNull { it.id == cust.packageId }?.name ?: "Fiber"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NayrexOsSurface)
                            .border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${cust.name} ${if (cust.isVip) "[VIP]" else ""}", fontWeight = FontWeight.Bold, color = NayrexOsInk)
                            Text("$pkg • ${formatRupiah(cust.monthlyFee)}/bln • Tgl ${cust.dueDayOfMonth}", style = MaterialTheme.typography.labelSmall, color = NayrexOsInkMuted)
                        }
                        Surface(
                            color = if (cust.status == CustomerStatus.ACTIVE) NayrexEmerald.copy(alpha = 0.16f) else NayrexCyan.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(cust.status.name, color = NayrexOsInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PcBillingApp(state: GameState, vm: GameViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Tagihan Pelanggan Jatuh Tempo", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val due = state.customers.filter { it.hasUnpaidBill || it.status == CustomerStatus.DUE_SOON }
                if (due.isEmpty()) {
                    item { Text("Semua pelanggan sudah membayar tepat waktu.", color = NayrexEmerald, fontWeight = FontWeight.Bold) }
                }
                items(due, key = { it.id }) { cust ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NayrexOsSurface).border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cust.name, fontWeight = FontWeight.Bold, color = NayrexOsInk)
                            Text("${formatRupiah(cust.monthlyFee)} • Jatuh tempo tgl ${cust.dueDayOfMonth}", style = MaterialTheme.typography.labelSmall, color = NayrexCrimson)
                        }
                        Button(onClick = { vm.processOfflineCashierPayment(cust.id, PaymentMethod.TRANSFER) }, colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue)) {
                            Text("Tagih", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("Tagihan Perusahaan", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.bills, key = { it.id }) { bill ->
                    val total = bill.amount + bill.lateFee
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NayrexOsSurface).border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bill.title, fontWeight = FontWeight.Bold, color = NayrexOsInk)
                            Text("${bill.category} • Hari ${bill.dueDay} • ${formatRupiah(total)}", style = MaterialTheme.typography.labelSmall, color = if (bill.isPaid) NayrexEmerald else NayrexCrimson)
                        }
                        if (!bill.isPaid) {
                            Button(onClick = { vm.payCompanyBill(bill.id) }, colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald)) { Text("Bayar") }
                        } else {
                            Text("LUNAS", color = NayrexEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PcPaymentVerificationApp(state: GameState, vm: GameViewModel) {
    val pending = state.transactions.filter { !it.isVerified }
    val verified = state.transactions.filter { it.isVerified }.take(12)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Menunggu Verifikasi (${pending.size})", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (pending.isEmpty()) {
                    item { Text("Tidak ada bukti transfer pending.", color = NayrexEmerald) }
                }
                itemsIndexed(pending, key = { idx, tx -> "${idx}_${tx.id}" }) { _, tx ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFE0F2FE)).border(1.dp, NayrexCyan, RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${tx.txCode} • ${tx.customerName}", fontWeight = FontWeight.Bold, color = NayrexOsInk)
                            Text(formatRupiah(tx.amount), style = MaterialTheme.typography.labelSmall, color = NayrexBlue, fontWeight = FontWeight.Bold)
                        }
                        Button(onClick = { vm.verifyTransferTransaction(tx.id) }, colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent)) {
                            Text("Verifikasi", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("Riwayat Terverifikasi & Struk", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(verified, key = { idx, tx -> "${idx}_${tx.id}" }) { _, tx ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NayrexOsSurface).border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp)).clickable { vm.openReceipt(tx) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${tx.txCode} • ${tx.customerName}", fontWeight = FontWeight.Bold, color = NayrexOsInk, maxLines = 1)
                            Text("${formatRupiah(tx.amount)} • ${tx.method.label}", style = MaterialTheme.typography.labelSmall, color = if (tx.isExpense) NayrexCrimson else NayrexEmerald)
                        }
                        Text("Struk", color = NayrexBlue, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PcFinancialReportApp(state: GameState, vm: GameViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(color = NayrexOsSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().border(1.dp, NayrexOsBorder, RoundedCornerShape(12.dp))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Neraca Keuangan Nayrex Network", style = MaterialTheme.typography.titleSmall, color = NayrexOsInk, fontWeight = FontWeight.ExtraBold)
                    Text("Saldo Perusahaan: ${formatRupiah(state.balance)}", fontWeight = FontWeight.ExtraBold, color = NayrexEmerald)
                    Text("Pendapatan Hari Ini: ${formatRupiah(state.todayRevenue)}", color = NayrexOsInk)
                    Text("Pengeluaran Hari Ini: ${formatRupiah(state.todayExpenses)}", color = NayrexCrimson)
                    Text("Omzet Bulanan: ${formatRupiah(state.monthlyRevenue)}", color = NayrexBlue, fontWeight = FontWeight.Bold)
                    Text("Gaji Mingguan (${state.employees.size} staf): ${formatRupiah(state.employees.sumOf { it.weeklySalary })}", color = NayrexOsInkMuted)
                }
            }
            if (!state.loan.active) {
                Button(onClick = { vm.takeBusinessLoan(15_000_000L) }, colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue), modifier = Modifier.fillMaxWidth()) {
                    Text("Ajukan Pinjaman Modal (Rp 15 Jt)")
                }
            } else {
                Text("Pinjaman Aktif: Sisa ${formatRupiah(state.loan.principalRemaining)} (${state.loan.daysRemaining} hari)", color = NayrexCrimson, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { vm.openModal(ActiveModal.BUKU_KAS) }, modifier = Modifier.fillMaxWidth()) {
                Text("Buka Buku Kas Lengkap", color = NayrexOsInk)
            }
        }

        Surface(color = NayrexOsSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).fillMaxHeight().border(1.dp, NayrexOsBorder, RoundedCornerShape(12.dp))) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Distribusi Pelanggan per Paket", style = MaterialTheme.typography.labelLarge, color = NayrexOsInk, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val barWidth = size.width / (state.packages.size * 2f)
                    state.packages.forEachIndexed { idx, pkg ->
                        val count = state.customers.count { it.packageId == pkg.id }.coerceAtLeast(0)
                        val barH = ((count + 1) / 8f).coerceIn(0.12f, 0.9f) * (size.height - 20f)
                        val left = barWidth * (idx * 2f + 0.5f)
                        drawRect(color = NayrexBlue, topLeft = Offset(left, size.height - barH), size = Size(barWidth, barH))
                    }
                }
            }
        }
    }
}

@Composable
private fun PcInventoryApp(state: GameState, vm: GameViewModel) {
    val activeEvt = state.events.firstOrNull { state.day in it.startDay..it.endDay }
    val mult = 1.0 + ((activeEvt?.priceDeltaPct ?: 0) / 100.0)
    var expressDelivery by remember { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OsStatTile("Router", "${state.inventory.routers}", state.inventory.routers <= 1, Modifier.weight(1f))
            OsStatTile("Kabel Fiber", "${state.inventory.fiberCables}", state.inventory.fiberCables <= 1, Modifier.weight(1f))
            OsStatTile("Konektor", "${state.inventory.connectors}", state.inventory.connectors <= 2, Modifier.weight(1f))
            OsStatTile("Modem ONT", "${state.inventory.modems}", false, Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Pengiriman:", color = NayrexOsInk, fontWeight = FontWeight.Bold)
            FilterChip(selected = expressDelivery, onClick = { expressDelivery = true }, label = { Text("Kilat (Langsung)") })
            FilterChip(selected = !expressDelivery, onClick = { expressDelivery = false }, label = { Text("Reguler (Besok, -8%)") })
        }

        val suppliers = listOf(
            Supplier("sup_1", "PT FiberNusantara", "Distributor Resmi (Kualitas 98%)", 1.0, 98),
            Supplier("sup_2", "GrosirNet Jakarta", "Diskon Pembelian Grosir (-12%)", 0.88, 92)
        )
        suppliers.forEach { sup ->
            val shipMult = if (expressDelivery) 1.0 else 0.92
            val bundleCost = ((3 * 320_000L + 5 * 180_000L + 10 * 25_000L + 2 * 280_000L) * sup.priceMultiplier * mult * shipMult).toLong()
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NayrexOsSurface).border(1.dp, NayrexOsBorder, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(sup.name, fontWeight = FontWeight.Bold, color = NayrexOsInk)
                    Text("${sup.tagline} • +3 Router, +5 Kabel, +10 Konektor, +2 Modem", style = MaterialTheme.typography.labelSmall, color = NayrexOsInkMuted)
                }
                Button(
                    onClick = { vm.buyInventory(3, 5, 10, 2, sup.priceMultiplier * shipMult, sup.name, expressDelivery) },
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue)
                ) {
                    Text("Pesan ${formatRupiah(bundleCost)}")
                }
            }
        }
    }
}

@Composable
private fun OsStatTile(label: String, value: String, alert: Boolean, modifier: Modifier) {
    Surface(
        color = NayrexOsSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, if (alert) NayrexCrimson else NayrexOsBorder, RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = if (alert) NayrexCrimson else NayrexBlue, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = NayrexOsInkMuted)
        }
    }
}

@Composable
private fun PcEmployeeApp(state: GameState, vm: GameViewModel) {
    val candidates = listOf(
        "Rizky Pratama" to EmployeeRole.INSTALL_TECH,
        "Bima Sakti" to EmployeeRole.SERVICE_TECH,
        "Nadia Putri" to EmployeeRole.CUSTOMER_SERVICE,
        "Dewi Anggraini" to EmployeeRole.CASHIER,
        "Fajar Nugroho" to EmployeeRole.ADMIN,
        "Hendra Kusuma" to EmployeeRole.OPS_MANAGER
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Karyawan Aktif (${state.employees.size}/${state.officeLevel.maxEmployees})", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.employees, key = { it.id }) { emp ->
                    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NayrexOsSurface).border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp)).padding(10.dp)) {
                        Text("${emp.name} — ${emp.role.title}", fontWeight = FontWeight.Bold, color = NayrexOsInk)
                        Text("Gaji: ${formatRupiah(emp.weeklySalary)}/mgg | Skill ${emp.skill} | Moral ${emp.morale}%", style = MaterialTheme.typography.labelSmall, color = NayrexEmerald)
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("Rekrutmen Staf Baru (Rp 500.000)", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(candidates) { (name, role) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NayrexOsSurface).border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.Bold, color = NayrexOsInk)
                            Text("${role.title} • ${formatRupiah(role.baseWeeklySalary)}/mgg", style = MaterialTheme.typography.labelSmall, color = NayrexOsInkMuted)
                        }
                        Button(onClick = { vm.hireEmployee(name, role) }, colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue)) { Text("Rekrut") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PcAiApp(
    state: GameState,
    vm: GameViewModel,
    aiResponse: String,
    aiLoading: Boolean,
    aiError: String?
) {
    var promptInput by remember { mutableStateOf("Analisis kondisi keuangan, stok, dan strategi ekspansi terbaik hari ini.") }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Langganan Nayrex AI Automation", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(AiTier.entries.filter { it != AiTier.NONE }) { tier ->
                    val active = state.aiTier == tier
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) NayrexBlue.copy(alpha = 0.08f) else NayrexOsSurface)
                            .border(1.dp, if (active) NayrexBlue else NayrexOsBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(tier.displayName, fontWeight = FontWeight.Bold, color = NayrexOsInk)
                            Text("${formatRupiah(tier.dailySubscriptionCost)}/hari", style = MaterialTheme.typography.labelSmall, color = NayrexBlue, fontWeight = FontWeight.Bold)
                        }
                        Text(tier.capabilities, style = MaterialTheme.typography.labelSmall, color = NayrexOsInkMuted)
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { vm.subscribeAiTier(tier) },
                            enabled = !active,
                            colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (active) "Aktif" else "Aktifkan (${formatRupiah(tier.unlockCost)})")
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Konsultasi Cerdas Nayrex AI", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                label = { Text("Tanya strategi bisnis ISP...") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.askNayrexAi(promptInput) },
                    enabled = !aiLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue),
                    modifier = Modifier.testTag("ask_ai_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (aiLoading) "Menganalisis..." else "Tanya Nayrex AI")
                }
            }
            Surface(
                color = NayrexOsSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().weight(1f).border(1.dp, NayrexOsBorder, RoundedCornerShape(12.dp))
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    when {
                        aiError != null -> Text("Error AI: $aiError", color = NayrexCrimson)
                        aiLoading && aiResponse.isBlank() -> CircularProgressIndicator(color = NayrexBlue, modifier = Modifier.align(Alignment.Center))
                        aiResponse.isNotBlank() -> Text(aiResponse, color = NayrexOsInk, style = MaterialTheme.typography.bodyMedium)
                        else -> Text("Tekan 'Tanya Nayrex AI' untuk mendapatkan analisis cerdas kondisi bisnis Nayrex Network saat ini.", color = NayrexOsInkMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun PcCompetitorAnalysisApp(state: GameState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Radar Kompetitor ISP & Pangsa Pasar", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.competitors, key = { it.id }) { comp ->
                Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NayrexOsSurface).border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp)).padding(12.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(comp.name, fontWeight = FontWeight.ExtraBold, color = NayrexOsInk)
                        Text(if (comp.isOutage) "GANGGUAN JARINGAN" else "${comp.customers} Pelanggan", color = if (comp.isOutage) NayrexCrimson else NayrexBlue, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Text("Kecepatan ${comp.speedMbps} Mbps • Harga ${formatRupiah(comp.avgPrice)} • Kualitas ${comp.qualityRating}/100", style = MaterialTheme.typography.bodySmall, color = NayrexOsInkMuted)
                    Text("Promo Aktif: ${comp.activePromo}", style = MaterialTheme.typography.labelSmall, color = NayrexBlue)
                }
            }
        }
    }
}

@Composable
private fun PcCalendarEventsApp(state: GameState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${state.dateFormatted} • Cuaca: ${state.weather.label}", style = MaterialTheme.typography.titleMedium, color = NayrexBlue, fontWeight = FontWeight.Bold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.events, key = { it.id }) { ev ->
                Surface(color = NayrexOsSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp))) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(ev.title, fontWeight = FontWeight.Bold, color = NayrexOsInk)
                        Text("Hari ke-${ev.startDay} s.d. ${ev.endDay} • ${ev.description}", style = MaterialTheme.typography.bodySmall, color = NayrexOsInkMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun PcMarketingApp(state: GameState, vm: GameViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Promosi Paket Internet (Biaya Kampanye Rp 1,5 Jt)", style = MaterialTheme.typography.titleMedium, color = NayrexOsInk, fontWeight = FontWeight.Bold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.packages, key = { it.id }) { pkg ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NayrexOsSurface).border(1.dp, NayrexOsBorder, RoundedCornerShape(10.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${pkg.name} (${pkg.speedMbps} Mbps)", fontWeight = FontWeight.Bold, color = NayrexOsInk)
                        Text("${formatRupiah(pkg.monthlyPrice)}/bln • Diskon aktif: ${pkg.promoDiscountPct}%", style = MaterialTheme.typography.labelSmall, color = NayrexEmerald)
                    }
                    Button(onClick = { vm.launchMarketingPromo(pkg.id, 15) }, colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue)) { Text("Iklankan 15%") }
                }
            }
        }
    }
}

@Composable
private fun PcSystemSettingsApp(state: GameState, vm: GameViewModel, onCloseOs: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(color = NayrexOsSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().border(1.dp, NayrexOsBorder, RoundedCornerShape(12.dp))) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Sistem Operasi: Nayrex OS Desktop 2.0", fontWeight = FontWeight.Bold, color = NayrexOsInk)
                Text("Komputer Kantor: Tier ${state.pcTier} / 3", color = NayrexBlue, fontWeight = FontWeight.Bold)
                Text("Kantor Aktif: ${state.officeLevel.title} (Cabang: ${state.branchCount})", color = NayrexOsInkMuted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.pcTier < 3) {
                Button(onClick = { vm.upgradePcTier() }, colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent)) {
                    Text("Upgrade PC Tier ${state.pcTier + 1}", fontWeight = FontWeight.Bold)
                }
            }
            Button(onClick = { vm.openModal(ActiveModal.SETTINGS) }, colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue)) {
                Text("Pengaturan Grafis & Audio")
            }
            Button(onClick = { vm.endDay(); onCloseOs() }, colors = ButtonDefaults.buttonColors(containerColor = NayrexCrimson)) {
                Text("Tutup Kantor (End Day)")
            }
        }
    }
}
