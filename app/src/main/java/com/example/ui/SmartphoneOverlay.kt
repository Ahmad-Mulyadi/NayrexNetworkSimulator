package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.NanayQuestEngine

private enum class RexmeApp(val label: String, val icon: ImageVector, val color: Color) {
    HOME("Home", Icons.Default.Apps, NayrexCyan),
    PHONE("Phone", Icons.Default.Call, NayrexEmerald),
    MESSAGES("Messages", Icons.AutoMirrored.Filled.Chat, NayrexBlue),
    CONTACTS("Contacts", Icons.Default.Contacts, Color(0xFF06B6D4)),
    NAYREX_BIZ("Nayrex Biz", Icons.Default.Router, NayrexCyanBright),
    FINANCE("Finance", Icons.Default.AccountBalanceWallet, NayrexAmber),
    PAYMENT("Payment", Icons.AutoMirrored.Filled.ReceiptLong, NayrexEmerald),
    EMPLOYEES("Employees", Icons.Default.Groups, NayrexViolet),
    JOB_REQUESTS("Job Orders", Icons.Default.Work, NayrexCyanBright),
    NOTIFICATIONS("Notifs", Icons.Default.Notifications, NayrexCrimson),
    CALENDAR("Calendar", Icons.Default.CalendarMonth, Color(0xFFF97316)),
    STATISTICS("Statistics", Icons.Default.BarChart, Color(0xFF10B981)),
    SETTINGS("Settings", Icons.Default.Settings, Color(0xFF94A3B8))
}

@Composable
fun SmartphoneOverlay(
    state: GameState,
    vm: GameViewModel,
    aiResponse: String,
    aiLoading: Boolean,
    aiError: String?,
    onClose: () -> Unit
) {
    var currentApp by remember { mutableStateOf(RexmeApp.HOME) }
    var recentApps by remember { mutableStateOf(listOf(RexmeApp.JOB_REQUESTS, RexmeApp.FINANCE)) }
    var showRecentsDrawer by remember { mutableStateOf(false) }

    fun launchApp(app: RexmeApp) {
        showRecentsDrawer = false
        currentApp = app
        if (app != RexmeApp.HOME) {
            recentApps = (listOf(app) + recentApps.filter { it != app }).take(4)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .clickable(enabled = false) {}
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        // Sleek Handheld REXME Android Smartphone Frame
        Column(
            modifier = Modifier
                .width(344.dp)
                .fillMaxHeight(0.96f)
                .clip(RoundedCornerShape(30.dp))
                .background(Color(0xFF090F1C))
                .border(3.5.dp, Color(0xFF3A4963), RoundedCornerShape(30.dp))
                .padding(10.dp)
        ) {
            // Top Speaker Slit + Punch-Hole Camera
            Box(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.width(42.dp).height(4.dp).clip(CircleShape).background(Color(0xFF283449)))
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF172236)).border(1.dp, Color(0xFF3C5375), CircleShape))
                }
            }

            // Inner Screen Canvas with Gradient Wallpaper
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0D1B32), Color(0xFF10192B), Color(0xFF090F1B))
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // Status Bar (Time, REXME 5G, Signal, Battery, Close)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.timeFormatted, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("REXME 5G", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                        Icon(Icons.Default.SignalCellularAlt, contentDescription = null, tint = NayrexEmerald, modifier = Modifier.size(13.dp))
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(13.dp))
                        Text("88%", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("close_phone_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C))))
                                .border(1.2.dp, Color(0xFFFFD4D4), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup Rexme", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // App Sub-Header when inside an app
                if (currentApp != RexmeApp.HOME && !showRecentsDrawer) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF18243A))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        IconButton(onClick = { launchApp(RexmeApp.HOME) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = NayrexCyanBright, modifier = Modifier.size(18.dp))
                        }
                        Icon(currentApp.icon, contentDescription = null, tint = currentApp.color, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(currentApp.label, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                // Active Screen / App Content with Transitions
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp)) {
                    if (showRecentsDrawer) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Aplikasi Terakhir Dibuka", style = MaterialTheme.typography.titleSmall, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                            recentApps.forEach { app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF18243A))
                                        .border(1.dp, app.color.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .clickable { launchApp(app) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(app.icon, contentDescription = null, tint = app.color)
                                    Text(app.label, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text("Buka", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    } else {
                        AnimatedContent(
                            targetState = currentApp,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "rexme_app_transition"
                        ) { screen ->
                            when (screen) {
                                RexmeApp.HOME -> RexmeHomeScreen(state, onSelectApp = { launchApp(it) })
                                RexmeApp.PHONE -> RexmePhoneApp(state, vm)
                                RexmeApp.MESSAGES -> RexmeMessagesApp(state)
                                RexmeApp.CONTACTS -> RexmeContactsApp(state, vm)
                                RexmeApp.NAYREX_BIZ -> RexmeBusinessApp(state)
                                RexmeApp.FINANCE -> RexmeFinanceApp(state)
                                RexmeApp.PAYMENT -> RexmePaymentApp(state, vm)
                                RexmeApp.EMPLOYEES -> RexmeEmployeesApp(state)
                                RexmeApp.JOB_REQUESTS -> RexmeJobsApp(state, vm)
                                RexmeApp.NOTIFICATIONS -> RexmeNotificationsApp(state)
                                RexmeApp.CALENDAR -> RexmeCalendarApp(state)
                                RexmeApp.STATISTICS -> RexmeStatisticsApp(state)
                                RexmeApp.SETTINGS -> RexmeSettingsApp(state, vm, aiResponse, aiLoading, aiError)
                            }
                        }
                    }
                }

                // Persistent Bottom Android Navigation Bar (Back, Home, Recents)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A101C))
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (showRecentsDrawer) showRecentsDrawer = false
                            else if (currentApp != RexmeApp.HOME) currentApp = RexmeApp.HOME
                            else onClose()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Back", tint = NayrexTextSecondary, modifier = Modifier.size(15.dp))
                    }
                    IconButton(
                        onClick = { launchApp(RexmeApp.HOME) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.RadioButtonUnchecked, contentDescription = "Home", tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                    IconButton(
                        onClick = { showRecentsDrawer = !showRecentsDrawer },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.CropSquare, contentDescription = "Recents", tint = NayrexTextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RexmeHomeScreen(state: GameState, onSelectApp: (RexmeApp) -> Unit) {
    val apps = remember { RexmeApp.entries.filter { it != RexmeApp.HOME } }
    val pendingCount = remember(state.jobs) { state.jobs.count { it.status != JobStatus.COMPLETED } }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        // Clock & Weather Widget
        Surface(
            color = Color(0xFF152238),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NayrexCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(state.timeFormatted, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text("${state.dayOfWeekLabel} • Hari ${state.day}", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(state.weather.label, style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                    Text(formatRupiah(state.balance), style = MaterialTheme.typography.labelSmall, color = NayrexEmerald, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Latest Notification Widget Strip
        Surface(
            color = Color(0xFF182640),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectApp(RexmeApp.NOTIFICATIONS) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(14.dp))
                Text(
                    state.notifications.firstOrNull() ?: "Semua sistem Rexme normal.",
                    style = MaterialTheme.typography.labelSmall,
                    color = NayrexTextPrimary,
                    maxLines = 1
                )
            }
        }

        // Daily Challenge Progress Card
        val challengeRatio = (state.dailyChallengeProgress.toFloat() / state.dailyChallengeTarget.coerceAtLeast(1)).coerceIn(0f, 1f)
        Surface(
            color = Color(0xFF152238),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (state.dailyChallengeClaimed) NayrexEmerald else NayrexAmber.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp)
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.dailyChallengeTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (state.dailyChallengeClaimed) "Selesai! +Rp 250rb" else "${state.dailyChallengeProgress}/${state.dailyChallengeTarget} • +Rp 250rb",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.dailyChallengeClaimed) NayrexEmerald else NayrexAmber,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                LinearProgressIndicator(
                    progress = { challengeRatio },
                    color = if (state.dailyChallengeClaimed) NayrexEmerald else NayrexAmber,
                    trackColor = Color(0xFF283752),
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                )
            }
        }

        // 12 App Launcher Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(apps) { app ->
                val badgeCount = when (app) {
                    RexmeApp.JOB_REQUESTS -> pendingCount
                    RexmeApp.MESSAGES -> state.phoneMessages.size
                    else -> 0
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectApp(app) }
                        .padding(vertical = 4.dp)
                        .testTag("phone_app_${app.name.lowercase()}")
                ) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(app.color.copy(alpha = 0.22f))
                                .border(1.dp, app.color.copy(alpha = 0.55f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(app.icon, contentDescription = app.label, tint = app.color, modifier = Modifier.size(21.dp))
                        }
                        if (badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(NayrexCrimson),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("$badgeCount", fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(app.label, style = MaterialTheme.typography.labelSmall, color = Color.White, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RexmePhoneApp(state: GameState, vm: GameViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { vm.triggerCustomerPhoneCall() },
            colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.PhoneInTalk, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Terima Panggilan Pelanggan")
        }
        Text("Riwayat Panggilan Orderan:", style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(state.jobs.filter { it.status != JobStatus.COMPLETED }, key = { idx, job -> "${idx}_${job.id}" }) { _, job ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF18243A)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(job.customerName, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("${job.type.label} • ${job.zone.displayName}", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright)
                    }
                    IconButton(onClick = { vm.startFieldJob(job) }) {
                        Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = "Berangkat", tint = NayrexEmerald)
                    }
                }
            }
        }
    }
}

@Composable
private fun RexmeMessagesApp(state: GameState) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(state.phoneMessages) { msg ->
            Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(18.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun RexmeContactsApp(state: GameState, vm: GameViewModel) {
    val nq = state.nanayQuest
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (nq.isSecretDiscovered) {
            item {
                Surface(
                    color = Color(0xFF28172B),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, Color(0xFFF472B6).copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .testTag("nanay_contact_card")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Face3, contentDescription = "Nanay", tint = Color(0xFFF9A8D4), modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Nanay", color = Color.White, fontWeight = FontWeight.ExtraBold)
                                Text("${nq.relationshipStage.label} • Pertemuan ${nq.meetingsCount}x", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF9A8D4))
                            }
                            Text("${nq.affection}%", style = MaterialTheme.typography.labelLarge, color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { (nq.affection / 100f).coerceIn(0f, 1f) },
                            color = Color(0xFFF472B6),
                            trackColor = Color(0xFF3E2444),
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )

                        if (nq.highestCompletedChapter >= 5 || nq.isMarried) {
                            Text("Bantuan Operasional Harian:", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { vm.performNanayAssist("admin") },
                                    enabled = !nq.assistAdminDoneToday,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("nanay_assist_admin")
                                ) { Text(if (nq.assistAdminDoneToday) "Admin ✓" else "Admin", fontSize = 10.sp) }
                                OutlinedButton(
                                    onClick = { vm.performNanayAssist("stock") },
                                    enabled = !nq.assistStockDoneToday,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("nanay_assist_stock")
                                ) { Text(if (nq.assistStockDoneToday) "Stok ✓" else "Stok", fontSize = 10.sp) }
                                OutlinedButton(
                                    onClick = { vm.performNanayAssist("customer") },
                                    enabled = !nq.assistCustomerDoneToday,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("nanay_assist_customer")
                                ) { Text(if (nq.assistCustomerDoneToday) "Tamu ✓" else "Tamu", fontSize = 10.sp) }
                            }
                        }

                        if (!nq.isMarried && nq.highestCompletedChapter >= 5 && nq.relationshipStage == NanayRelationshipStage.DATING && nq.affection >= 80) {
                            HorizontalDivider(color = Color(0xFF4C2952))
                            Text("Persiapan Pernikahan:", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(1 to "Besok", 3 to "+3 Hari").forEach { (ofs, lbl) ->
                                    val chosen = nq.weddingDateDay == state.day + ofs
                                    FilterChip(
                                        selected = chosen,
                                        onClick = { vm.chooseWeddingDate(ofs) },
                                        label = { Text(lbl, fontSize = 10.sp) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                NanayQuestEngine.weddingVenueOptions.take(2).forEach { venue ->
                                    FilterChip(
                                        selected = nq.weddingVenue == venue,
                                        onClick = { vm.chooseWeddingVenue(venue) },
                                        label = { Text(venue.substringBefore(" "), fontSize = 10.sp) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                NanayQuestEngine.weddingInviteTargets.take(2).forEach { inv ->
                                    FilterChip(
                                        selected = inv in nq.weddingInvitesSent,
                                        onClick = { vm.toggleWeddingInvite(inv) },
                                        label = { Text(inv.substringBefore(" "), fontSize = 10.sp) }
                                    )
                                }
                            }
                            Button(
                                onClick = { vm.payWeddingBudget() },
                                enabled = !nq.weddingBudgetPaid,
                                colors = ButtonDefaults.buttonColors(containerColor = NayrexAmber, contentColor = NayrexOnAccent),
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("wedding_budget_button")
                            ) {
                                Text(if (nq.weddingBudgetPaid) "Biaya Acara Lunas ✓" else "Siapkan Dana Acara (${formatRupiah(NanayQuestEngine.WEDDING_BUDGET_COST)})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { vm.launchWeddingCeremony() },
                                enabled = nq.weddingPrepStage >= 2,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899), contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("launch_wedding_button")
                            ) {
                                Text("Mulai Upacara Pernikahan", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            }
                        } else if (nq.isMarried) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (nq.weddingPhotoUnlocked) "Foto Kenangan Tersimpan ♥ (Hari ${nq.marriedDay})" else "Menikah Hari ${nq.marriedDay}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFDE68A)
                                )
                                TextButton(onClick = {
                                    val (_, entries) = NanayQuestEngine.buildCasualVisitDialogue(state)
                                    vm.enqueueDialogueSequence(entries)
                                }) {
                                    Text("Sapa", color = Color(0xFFF9A8D4), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Text("Tim Pegawai Nayrex (${state.employees.size})", style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright) }
        items(state.employees, key = { it.id }) { emp ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF18243A)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(emp.name, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(emp.role.title, style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright)
                }
                IconButton(onClick = { vm.showDialogue(emp.name, emp.role.title, "Siaga", "Halo Bos Derrex, saya siap menerima instruksi operasional!", voiceType = "tech") }) {
                    Icon(Icons.Default.Call, contentDescription = "Hubungi", tint = NayrexEmerald)
                }
            }
        }
        item { Text("Daftar Pelanggan (${state.customers.size})", style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright) }
        items(state.customers, key = { it.id }) { c ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF18243A)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(c.name, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("${c.zone.displayName} • Sinyal ${c.signalQuality}%", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                }
                Text(c.status.name, style = MaterialTheme.typography.labelSmall, color = NayrexEmerald)
            }
        }
    }
}

@Composable
private fun RexmeBusinessApp(state: GameState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Pelanggan Aktif: ${state.activeCustomersCount}", color = NayrexEmerald, fontWeight = FontWeight.Bold)
                Text("Beban OLT: ${state.usedBandwidthMbps}/${state.bandwidthCapacityMbps} Mbps", color = NayrexCyanBright)
                Text("Kantor Lv.${state.officeLevel.level}: ${state.officeLevel.title} • Cabang: ${state.branchCount}", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.customers, key = { it.id }) { c ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF18243A)).padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(c.name, color = Color.White, style = MaterialTheme.typography.bodySmall)
                    Text("${c.signalQuality}% • ${c.status.name}", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun RexmeFinanceApp(state: GameState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Saldo Kas Perusahaan", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                Text(formatRupiah(state.balance), style = MaterialTheme.typography.titleLarge, color = NayrexEmerald, fontWeight = FontWeight.ExtraBold)
                HorizontalDivider(color = Color(0xFF2B3A54))
                Text("Pemasukan Hari Ini: ${formatRupiah(state.todayRevenue)}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                Text("Pengeluaran Hari Ini: ${formatRupiah(state.todayExpenses)}", color = NayrexAmber, style = MaterialTheme.typography.bodySmall)
                Text("Omzet Bulanan: ${formatRupiah(state.monthlyRevenue)}", color = NayrexCyanBright, style = MaterialTheme.typography.bodySmall)
                Text("Tagihan Belum Lunas: ${state.bills.count { !it.isPaid }}", color = NayrexCrimson, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun RexmePaymentApp(state: GameState, vm: GameViewModel) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(state.transactions, key = { idx, tx -> "${idx}_${tx.id}" }) { _, tx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF18243A))
                    .clickable {
                        if (!tx.isVerified) vm.verifyTransferTransaction(tx.id) else vm.openReceipt(tx)
                    }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${tx.txCode} • ${tx.customerName}", fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                    Text("${formatRupiah(tx.amount)} • ${tx.status}", style = MaterialTheme.typography.labelSmall, color = if (tx.isVerified) NayrexEmerald else NayrexAmber)
                }
                Text(if (tx.isVerified) "Struk" else "Verif", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RexmeEmployeesApp(state: GameState) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (state.employees.isEmpty()) {
            item { Text("Belum ada pegawai. Rekrut di Nayrex OS atau Upgrade NOC.", color = NayrexTextSecondary) }
        }
        items(state.employees, key = { it.id }) { emp ->
            Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("${emp.name} (${emp.role.title})", fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        if (emp.assignedJobId != null) "Status: Mengerjakan orderan lapangan" else "Status: Siaga di Kantor • Moral ${emp.morale}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = NayrexCyanBright
                    )
                }
            }
        }
    }
}

@Composable
private fun RexmeJobsApp(state: GameState, vm: GameViewModel) {
    val pending = state.jobs.filter { it.status != JobStatus.COMPLETED }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (pending.isEmpty()) {
            item { Text("Semua orderan hari ini sudah selesai!", color = NayrexEmerald, fontWeight = FontWeight.Bold) }
        }
        itemsIndexed(pending, key = { idx, j -> "${idx}_${j.id}" }) { _, j ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF18243A)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${j.customerName} • ${j.type.label}", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${j.zone.displayName} • ${formatRupiah(j.rewardFee)}", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright)
                }
                Button(
                    onClick = {
                        if (j.type == JobType.SERVICE_REPAIR) vm.startOfficeBenchRepair(j) else vm.startFieldJob(j)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) { Text("Kerjakan", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
private fun RexmeNotificationsApp(state: GameState) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(state.notifications) { n ->
            Surface(color = Color(0xFF182640), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(n, style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.padding(10.dp))
            }
        }
    }
}

@Composable
private fun RexmeCalendarApp(state: GameState) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(state.dateFormatted, fontWeight = FontWeight.Bold, color = NayrexCyanBright)
                    Text("Cuaca: ${state.weather.label}", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                }
            }
        }
        items(state.events, key = { it.id }) { ev ->
            Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(ev.title, fontWeight = FontWeight.Bold, color = NayrexAmber)
                    Text("Hari ${ev.startDay} - ${ev.endDay} • ${ev.description}", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                }
            }
        }
    }
}

@Composable
private fun RexmeStatisticsApp(state: GameState) {
    val rank = state.technicianRank
    val nextRank = TechnicianRank.nextRank(rank)
    val prevMin = rank.minXp
    val nextMin = nextRank?.minXp ?: (prevMin + 500)
    val xpProgress = ((state.technicianXp - prevMin).toFloat() / (nextMin - prevMin).coerceAtLeast(1)).coerceIn(0.05f, 1f)
    val weeklyFrac = (state.weeklyJobsCompleted.toFloat() / state.weeklyJobsTarget.coerceAtLeast(1)).coerceIn(0f, 1f)

    val achievementCatalog = remember {
        listOf(
            Triple("first_perfect", "Teknisi Perfeksionis", "Raih Grade S pertama kali"),
            Triple("network_builder_5", "Pembangun Jaringan", "Selesaikan 5 proyek jaringan"),
            Triple("network_builder_10", "Master Infrastruktur", "Selesaikan 10 proyek jaringan"),
            Triple("loyal_vip_5", "Mitra Kepercayaan Warga", "Capai 5 pelanggan loyal VIP"),
            Triple("outage_hero", "Pahlawan Tanggap Darurat", "Selesaikan darurat outage saat cuaca buruk")
        )
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Surface(
                color = Color(0xFF18243A),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, NayrexCyanBright.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("DERREX TECHNICIAN RANK", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                    Text(rank.title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    LinearProgressIndicator(
                        progress = { xpProgress },
                        color = NayrexCyanBright,
                        trackColor = Color(0xFF283752),
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Text(
                        if (nextRank != null) "${state.technicianXp} / ${nextRank.minXp} EXP menuju ${nextRank.title}" else "${state.technicianXp} EXP (MAX)",
                        style = MaterialTheme.typography.labelSmall,
                        color = NayrexCyanBright
                    )
                }
            }
        }

        item {
            val st = state.technicianStats
            Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Total Servis Selesai: ${st.totalServices}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                    Text("Total Pemasangan Baru: ${st.totalInstalls}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                    Text("Nilai Sempurna (Grade S): ${st.perfectCount}x", color = NayrexStarAmber, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text("Rata-Rata Rating Teknis: ${st.averageScore}%", color = NayrexEmerald, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text("Pelanggan Dilayani: ${st.customersServed}", color = NayrexCyanBright, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            Surface(
                color = Color(0xFF18243A),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, NayrexEmerald.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TARGET MINGGUAN", style = MaterialTheme.typography.labelSmall, color = NayrexEmerald, fontWeight = FontWeight.Bold)
                        Text("${state.weeklyJobsCompleted}/${state.weeklyJobsTarget} Proyek", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { weeklyFrac },
                        color = NayrexEmerald,
                        trackColor = Color(0xFF283752),
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Text("Pelanggan Loyal VIP: ${state.loyalCustomersCount} Pelanggan", color = NayrexStarAmber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Text(
                "PENCAPAIAN TEKNIS (${state.unlockedAchievementIds.size}/${achievementCatalog.size})",
                style = MaterialTheme.typography.labelSmall,
                color = NayrexCyanBright,
                fontWeight = FontWeight.ExtraBold
            )
        }

        items(achievementCatalog, key = { it.first }) { (achId, title, desc) ->
            val unlocked = achId in state.unlockedAchievementIds
            Surface(
                color = if (unlocked) NayrexEmerald.copy(alpha = 0.16f) else Color(0xFF141E30),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (unlocked) NayrexEmerald else Color(0xFF273752),
                        RoundedCornerShape(10.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock,
                        contentDescription = title,
                        tint = if (unlocked) NayrexStarAmber else NayrexTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, color = if (unlocked) Color.White else NayrexTextMuted, fontWeight = FontWeight.Bold)
                        Text(desc, style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                    }
                    if (unlocked) {
                        Text("TERBUKA", style = MaterialTheme.typography.labelSmall, color = NayrexEmerald, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RexmeSettingsApp(
    state: GameState,
    vm: GameViewModel,
    aiResponse: String,
    aiLoading: Boolean,
    aiError: String?
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { vm.askNayrexAi("Berikan 2 saran prioritas cepat untuk Nayrex Network hari ini.") },
            enabled = !aiLoading,
            colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (aiLoading) "AI Menganalisis..." else "Tanya AI Assistant (${state.aiTier.displayName})") }
        if (aiError != null) Text(aiError, color = NayrexCrimson, style = MaterialTheme.typography.labelSmall)
        if (aiResponse.isNotBlank()) {
            Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(aiResponse, style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.padding(10.dp))
            }
        }
        Button(
            onClick = { vm.manualSaveAndSync("Rexme Quick Save") },
            colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Simpan Progres Sekarang") }
    }
}

@Composable
fun IncomingCallModal(
    job: JobOrder,
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NayrexNavySurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(NayrexEmerald.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PhoneInTalk, contentDescription = null, tint = NayrexEmerald)
                }
                Column {
                    Text("Panggilan Masuk • Rexme", style = MaterialTheme.typography.labelSmall, color = NayrexEmerald)
                    Text(job.customerName, style = MaterialTheme.typography.titleLarge, color = NayrexTextPrimary)
                }
            }
        },
        text = {
            Text("\"${job.issueSummary}\"\n\nLokasi: ${job.zone.displayName} • Imbalan: ${formatRupiah(job.rewardFee)}", color = NayrexTextSecondary)
        },
        confirmButton = {
            Button(onClick = onAccept, colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald)) {
                Text("Terima & Berangkat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Catat di Rexme") }
        }
    )
}
