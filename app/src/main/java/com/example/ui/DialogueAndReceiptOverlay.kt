package com.example.ui

import android.opengl.GLSurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.CrashReport
import com.example.engine3d.UpgradePreviewRenderer
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.ActiveModal
import com.example.viewmodel.GameViewModel

@Composable
fun DialogueBarOverlay(
    dialogue: DialogueEntry,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 18.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        StickyPaperCard(
            tapeAtTopLeft = true,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 760.dp)
                .clickable { onDismiss() }
                .testTag("dialogue_box")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(NayrexNavyElevated)
                        .border(2.dp, NayrexCyanBright, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (dialogue.isPhoneCall) Icons.Default.PhoneInTalk else Icons.Default.RecordVoiceOver,
                        contentDescription = dialogue.speakerName,
                        tint = NayrexCyanBright,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            dialogue.speakerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = NayrexTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Surface(
                            color = NayrexNavyElevated,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${dialogue.speakerRole} • ${dialogue.emotion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexCyanBright,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(dialogue.text, style = MaterialTheme.typography.bodyLarge, color = NayrexTextSecondary)
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("dialogue_next_button")
                ) {
                    Text("Lanjut", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PauseMenuModal(
    state: GameState,
    isGuestLocalMode: Boolean,
    onResume: () -> Unit,
    onHowToPlay: () -> Unit,
    onSettings: () -> Unit,
    onOpenBukuKas: () -> Unit,
    onSave: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB80E131D))
            .clickable(enabled = false) {}
            .safeDrawingPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        StickyPaperCard(
            tapeAtTopCenter = true,
            modifier = Modifier.widthIn(min = 320.dp, max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "JEDA",
                        style = MaterialTheme.typography.headlineSmall,
                        color = NayrexTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(NayrexNavyElevated)
                            .clickable(onClick = onResume)
                            .testTag("pause_close_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Lanjutkan", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                // Info Bar: Day • Time • Balance
                Surface(
                    color = NayrexNavySurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hari ${state.day} • ${state.dayOfWeekLabel}", style = MaterialTheme.typography.labelLarge, color = NayrexTextPrimary)
                        Text(state.timeFormatted, style = MaterialTheme.typography.labelLarge, color = NayrexTextMuted)
                        Text(formatRupiah(state.balance), style = MaterialTheme.typography.labelLarge, color = NayrexEmerald, fontWeight = FontWeight.Bold)
                    }
                }

                PauseOptionButton(Icons.Default.PlayArrow, "Lanjutkan", isPrimary = true, testTag = "pause_resume_button", onClick = onResume)
                PauseOptionButton(Icons.Default.Info, "Cara Bermain", testTag = "pause_howto_button", onClick = onHowToPlay)
                PauseOptionButton(Icons.Default.Settings, "Pengaturan", testTag = "pause_settings_button", onClick = onSettings)
                PauseOptionButton(Icons.AutoMirrored.Filled.ReceiptLong, "Buku Kas Harian", testTag = "pause_bukukas_button", onClick = onOpenBukuKas)
                PauseOptionButton(
                    Icons.Default.Save,
                    if (isGuestLocalMode) "Simpan ke Local Storage" else "Simpan & Sync Cloud",
                    testTag = "pause_save_button",
                    onClick = onSave
                )
                PauseOptionButton(Icons.Default.Home, "Simpan & ke Menu Utama", testTag = "pause_main_menu_button", onClick = onMainMenu)

                Text(
                    text = if (isGuestLocalMode) {
                        "✓ Tersimpan otomatis di Local Storage (Hilang jika game dihapus)"
                    } else {
                        "✓ Permainan tersimpan otomatis sepanjang hari"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = NayrexEmerald
                )
            }
        }
    }
}

@Composable
private fun PauseOptionButton(
    icon: ImageVector,
    label: String,
    isPrimary: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (isPrimary) NayrexCyanBright else NayrexNavySurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .border(1.dp, if (isPrimary) NayrexCyanBright else NayrexPanelBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            val fg = if (isPrimary) NayrexOnAccent else NayrexTextPrimary
            Icon(icon, contentDescription = null, tint = if (isPrimary) NayrexOnAccent else NayrexCyanBright, modifier = Modifier.align(Alignment.CenterStart).size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = fg,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
fun BukuKasModal(
    state: GameState,
    onOpenReceipt: (TransactionRecord) -> Unit,
    onClose: () -> Unit
) {
    val availableDays = remember(state.day, state.transactions) {
        ((state.day - 2).coerceAtLeast(1)..state.day).toList()
    }
    var selectedDay by remember(state.day) { mutableIntStateOf(state.day) }

    val dayTx = remember(state.transactions, selectedDay) {
        state.transactions.filter { it.day == selectedDay }
    }
    val cashIn = dayTx.filter { !it.isExpense }.sumOf { it.amount }
    val cashOut = dayTx.filter { it.isExpense }.sumOf { it.amount }

    PaperBoardModal(
        title = "BUKU KAS",
        subtitle = "Hari $selectedDay • ${state.dayOfWeekLabel} • catatan arus kas Nayrex Network",
        onClose = onClose,
        closeTestTag = "close_bukukas_button"
    ) {
        // Day filter tabs
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            availableDays.forEach { d ->
                val sel = d == selectedDay
                Surface(
                    color = if (sel) NayrexCyanBright else NayrexNavySurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .border(1.dp, if (sel) NayrexCyanBright else NayrexPanelBorder, RoundedCornerShape(8.dp))
                        .clickable { selectedDay = d }
                ) {
                    Text(
                        "Hari $d",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (sel) NayrexOnAccent else NayrexTextSecondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 4 Summary Stat Boxes
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KasSummaryBox("Kas awal hari", formatRupiah(state.openingBalanceToday), NayrexTextPrimary, Modifier.weight(1f))
            KasSummaryBox("Uang masuk", formatRupiah(cashIn), NayrexEmerald, Modifier.weight(1f))
            KasSummaryBox("Uang keluar", "-${formatRupiah(cashOut)}", NayrexCrimson, Modifier.weight(1f))
            KasSummaryBox("Kas sekarang", formatRupiah(state.balance), NayrexCyanBright, Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = NayrexPanelBorder, thickness = 1.5.dp)
        Spacer(Modifier.height(6.dp))

        // Table header
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text("Jam", style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, modifier = Modifier.width(64.dp))
            Text("Keterangan", style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, modifier = Modifier.weight(1f))
            Text("Jumlah", style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, modifier = Modifier.width(120.dp))
            Text("Sisa kas", style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, modifier = Modifier.width(120.dp))
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            if (dayTx.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text("Belum ada catatan transaksi untuk Hari $selectedDay.", color = NayrexTextMuted)
                    }
                }
            }
            itemsIndexed(dayTx, key = { idx, tx -> "${idx}_${tx.id}" }) { _, tx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(NayrexNavySurface)
                        .clickable { onOpenReceipt(tx) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tx.timeLabel, style = MaterialTheme.typography.labelLarge, color = NayrexTextMuted, modifier = Modifier.width(64.dp))
                    Text("${tx.customerName} (${tx.txCode})", style = MaterialTheme.typography.bodyMedium, color = NayrexTextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(
                        text = if (tx.isExpense) "-${formatRupiah(tx.amount)}" else "+${formatRupiah(tx.amount)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (tx.isExpense) NayrexCrimson else NayrexEmerald,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(120.dp)
                    )
                    Text(
                        text = formatRupiah(tx.runningBalance.takeIf { it > 0 } ?: state.balance),
                        style = MaterialTheme.typography.labelLarge,
                        color = NayrexTextMuted,
                        modifier = Modifier.width(120.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun KasSummaryBox(label: String, value: String, valueColor: Color, modifier: Modifier) {
    Surface(
        color = NayrexNavySurface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
fun UpgradeBoardModal(
    state: GameState,
    vm: GameViewModel,
    onClose: () -> Unit
) {
    val tabs = listOf(
        "Meja & Bengkel",
        "Display & Jaringan",
        "Hiasan Dinding",
        "Penerangan",
        "Dekorasi Ruang",
        "PC & Hardware",
        "Staf",
        "Area & OLT",
        "Ekspansi & Armada"
    )
    var selectedTab by remember { mutableIntStateOf(0) }
    val previewRenderer = remember { UpgradePreviewRenderer() }
    var previewGlView by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            previewGlView?.onPause()
        }
    }

    val defaultTarget = remember(state.officeLevel, state.pcTier) {
        UpgradePreviewTarget(
            id = "furn_pc",
            title = "Meja Komputer Nayrex OS (Tier ${state.pcTier})",
            subtitle = "Pusat kontrol admin, OLT, & AI",
            kind = PreviewKind.FURNITURE,
            furnitureType = FurnitureType.PC_DESK,
            statsSummary = "Tier ${state.pcTier} / 3",
            benefitsSummary = "Layar ganda & kecepatan manajemen",
            requirementSummary = "Kantor Lv.1",
            price = 2_500_000L,
            owned = state.pcTier >= 3
        )
    }
    var selectedPreview by remember { mutableStateOf(defaultTarget) }
    var compareOldNew by remember { mutableStateOf(false) }
    var previewZoom by remember { mutableFloatStateOf(1.0f) }

    LaunchedEffect(selectedPreview, compareOldNew, previewZoom, state.pcTier) {
        previewRenderer.target = selectedPreview
        previewRenderer.compareOldVsNew = compareOldNew
        previewRenderer.userZoom = previewZoom
        previewRenderer.pcTier = state.pcTier
    }

    PaperBoardModal(
        title = "UPGRADE NOC & PRATINJAU 3D",
        subtitle = "Ketuk item untuk memutar model 3D, bandingkan versi Lama vs Baru, lalu beli.",
        balanceText = formatRupiah(state.balance),
        onClose = onClose,
        closeTestTag = "close_upgrade_button",
        maxWidth = 860.dp
    ) {
        // Top Category Tabs + Wall/Layout Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
            ) {
                tabs.forEachIndexed { idx, label ->
                    val sel = selectedTab == idx
                    Surface(
                        color = if (sel) NayrexCyanBright else NayrexNavySurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .border(1.dp, if (sel) NayrexCyanBright else NayrexPanelBorder, RoundedCornerShape(8.dp))
                            .clickable { selectedTab = idx }
                            .testTag("upgrade_tab_$idx")
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sel) NayrexOnAccent else NayrexTextSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { vm.cycleWallTheme() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Cat Dinding", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { vm.openModal(ActiveModal.FURNITURE_EDITOR) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Tata Ruang", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Split Pane: Left Live 3D Turntable Preview | Right Item Catalog
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // LEFT PANEL: Live 3D Model Preview (Drag 360°, Zoom, Old vs New)
            Column(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF161E2E))
                    .border(1.5.dp, Color(0xFF33476A), RoundedCornerShape(12.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                previewRenderer.userYaw = (previewRenderer.userYaw + dragAmount.x * 0.45f) % 360f
                                previewRenderer.userPitch = (previewRenderer.userPitch + dragAmount.y * 0.25f).coerceIn(10f, 65f)
                            }
                        }
                ) {
                    AndroidView(
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                setZOrderMediaOverlay(true)
                                setRenderer(previewRenderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                previewGlView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top Preview Overlay Controls
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SmallPreviewChip(
                            label = if (compareOldNew) "Lama vs Baru ✓" else "Lama vs Baru",
                            active = compareOldNew,
                            onClick = { compareOldNew = !compareOldNew }
                        )
                        SmallPreviewChip(label = "+", active = false) {
                            previewZoom = (previewZoom + 0.2f).coerceAtMost(1.7f)
                        }
                        SmallPreviewChip(label = "-", active = false) {
                            previewZoom = (previewZoom - 0.2f).coerceAtLeast(0.65f)
                        }
                        SmallPreviewChip(label = "Reset", active = false) {
                            previewRenderer.userYaw = 28f
                            previewRenderer.userPitch = 24f
                            previewZoom = 1.0f
                        }
                    }

                    Text(
                        "Geser 360° • Zoom ${(previewZoom * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = NayrexCyanBright,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                    )
                }

                // Preview Details Footer
                Surface(color = Color(0xFF1E293E), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(selectedPreview.title, style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Text(selectedPreview.benefitsSummary.ifBlank { selectedPreview.subtitle }, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 2)
                        if (selectedPreview.statsSummary.isNotBlank() || selectedPreview.requirementSummary.isNotBlank()) {
                            Text(
                                "${selectedPreview.statsSummary}  •  ${selectedPreview.requirementSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // RIGHT PANEL: Category Items List
            Box(modifier = Modifier.weight(0.54f).fillMaxHeight()) {
                when (selectedTab) {
                    0, 1, 2, 3, 4 -> {
                        val cat = when (selectedTab) {
                            0 -> FurnitureCategory.WORKSHOP_FURNITURE
                            1 -> FurnitureCategory.NETWORK_DISPLAY
                            2 -> FurnitureCategory.WALL_DECOR
                            3 -> FurnitureCategory.LIGHTING
                            else -> FurnitureCategory.OFFICE_DECOR
                        }
                        val itemsList = FurnitureType.entries.filter { it.category == cat }
                        val allowRepeats = cat == FurnitureCategory.WALL_DECOR || cat == FurnitureCategory.OFFICE_DECOR || cat == FurnitureCategory.LIGHTING
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(itemsList) { furn ->
                                val owned = state.furniture.any { it.type == furn } && !allowRepeats && furn != FurnitureType.TECH_DESK && furn != FurnitureType.SUPPLY_RACK
                                val previewTarget = UpgradePreviewTarget(
                                    id = "furn_${furn.name}",
                                    title = furn.displayName,
                                    subtitle = furn.interactionHint,
                                    kind = PreviewKind.FURNITURE,
                                    furnitureType = furn,
                                    statsSummary = "Ukuran ${furn.width}m x ${furn.depth}m",
                                    benefitsSummary = furn.bonusDesc,
                                    requirementSummary = "Min Kantor Lv.${furn.minOfficeLevel}",
                                    price = furn.cost,
                                    owned = owned
                                )
                                UpgradePaperItemCard(
                                    title = furn.displayName,
                                    description = "${furn.bonusDesc} (Lv.${furn.minOfficeLevel})",
                                    icon = when (cat) {
                                        FurnitureCategory.WORKSHOP_FURNITURE -> Icons.Default.Computer
                                        FurnitureCategory.NETWORK_DISPLAY -> Icons.Default.Router
                                        FurnitureCategory.WALL_DECOR -> Icons.Default.Dashboard
                                        FurnitureCategory.LIGHTING -> Icons.Default.Lightbulb
                                        FurnitureCategory.OFFICE_DECOR -> Icons.Default.Weekend
                                    },
                                    selected = selectedPreview.id == previewTarget.id,
                                    owned = owned,
                                    priceText = formatRupiah(furn.cost),
                                    onSelect = { selectedPreview = previewTarget },
                                    onBuy = {
                                        selectedPreview = previewTarget
                                        vm.buyFurniture(furn)
                                    }
                                )
                            }
                        }
                    }
                    5 -> {
                        // PC Tier + Hardware Tool Previews
                        val hardwareEntries = listOf(
                            Triple("ROUTER", "Router Dual-Band Nayrex", "Percepat instalasi & kalibrasi WiFi pelanggan"),
                            Triple("ONT", "Modem Fiber ONT XPON", "Stabilitas sinyal optik untuk kawasan bisnis"),
                            Triple("SWITCH", "Core Switch 24-Port NOC", "Mengurangi latensi & mendukung kapasitas tinggi"),
                            Triple("LAPTOP", "Laptop Teknisi Lapangan", "Diagnosa jaringan lebih cepat saat survei"),
                            Triple("CABLE_TESTER", "Optical Fiber Meter", "Deteksi redaman fiber lebih akurat")
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            item {
                                val nextPc = (state.pcTier + 1).coerceAtMost(3)
                                val pcCost = if (state.pcTier == 1) 4_500_000L else 9_000_000L
                                val pcTarget = UpgradePreviewTarget(
                                    id = "pc_tier_upg",
                                    title = if (state.pcTier >= 3) "Komputer Nayrex OS Tier 3 (Maks)" else "Upgrade Komputer Tier $nextPc",
                                    subtitle = "Monitor ganda / ultrawide & sistem lebih cepat",
                                    kind = PreviewKind.FURNITURE,
                                    furnitureType = FurnitureType.PC_DESK,
                                    statsSummary = "Tier Saat Ini: ${state.pcTier}/3",
                                    benefitsSummary = "Setup monitor multi-layar profesional di kantor",
                                    requirementSummary = "Kantor Lv.1+",
                                    price = pcCost,
                                    owned = state.pcTier >= 3
                                )
                                UpgradePaperItemCard(
                                    title = pcTarget.title,
                                    description = pcTarget.benefitsSummary,
                                    icon = Icons.Default.Monitor,
                                    selected = selectedPreview.id == pcTarget.id,
                                    owned = state.pcTier >= 3,
                                    priceText = formatRupiah(pcCost),
                                    onSelect = { selectedPreview = pcTarget },
                                    onBuy = {
                                        selectedPreview = pcTarget
                                        vm.upgradePcTier()
                                    }
                                )
                            }
                            items(hardwareEntries) { (hwKey, hwName, hwDesc) ->
                                val hwTarget = UpgradePreviewTarget(
                                    id = "hw_$hwKey",
                                    title = hwName,
                                    subtitle = "Perangkat Keras Jaringan 3D",
                                    kind = PreviewKind.HARDWARE_DEVICE,
                                    hardwareName = hwKey,
                                    statsSummary = "Model 3D Tertekstur",
                                    benefitsSummary = hwDesc,
                                    requirementSummary = "Tersedia di Meja Servis",
                                    price = 0L,
                                    owned = true
                                )
                                UpgradePaperItemCard(
                                    title = hwName,
                                    description = hwDesc,
                                    icon = Icons.Default.Memory,
                                    selected = selectedPreview.id == hwTarget.id,
                                    owned = true,
                                    priceText = "Preview",
                                    onSelect = { selectedPreview = hwTarget },
                                    onBuy = { selectedPreview = hwTarget }
                                )
                            }
                        }
                    }
                    6 -> {
                        val candidates = listOf(
                            "Rizky Pratama" to EmployeeRole.INSTALL_TECH,
                            "Bima Sakti" to EmployeeRole.SERVICE_TECH,
                            "Nadia Putri" to EmployeeRole.CUSTOMER_SERVICE,
                            "Dewi Anggraini" to EmployeeRole.CASHIER,
                            "Fajar Nugroho" to EmployeeRole.ADMIN,
                            "Hendra Kusuma" to EmployeeRole.OPS_MANAGER
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(candidates) { (name, role) ->
                                val hired = state.employees.any { it.name == name }
                                UpgradePaperItemCard(
                                    title = "$name (${role.title})",
                                    description = "Gaji ${formatRupiah(role.baseWeeklySalary)}/mgg • Slot ${state.employees.size}/${state.officeLevel.maxEmployees}",
                                    icon = Icons.Default.PersonAdd,
                                    selected = false,
                                    owned = hired,
                                    priceText = "Rp 500.000",
                                    onSelect = {},
                                    onBuy = { vm.hireEmployee(name, role) }
                                )
                            }
                        }
                    }
                    7 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(ServiceZone.entries) { z ->
                                val unlocked = z in state.unlockedZones
                                UpgradePaperItemCard(
                                    title = "Area ${z.displayName}",
                                    description = "Rata-rata nilai kontrak: ${formatRupiah(z.avgHouseIncome)}",
                                    icon = Icons.Default.LocationOn,
                                    selected = false,
                                    owned = unlocked,
                                    priceText = formatRupiah(z.unlockCost),
                                    onSelect = {},
                                    onBuy = { vm.unlockZone(z) }
                                )
                            }
                            item {
                                UpgradePaperItemCard(
                                    title = "Ekspansi OLT +250 Mbps",
                                    description = "Kapasitas saat ini ${state.bandwidthCapacityMbps} Mbps.",
                                    icon = Icons.Default.Speed,
                                    selected = false,
                                    owned = false,
                                    priceText = "Rp 6.000.000",
                                    onSelect = {},
                                    onBuy = { vm.expandBandwidth() }
                                )
                            }
                        }
                    }
                    else -> {
                        val nextLv = OfficeLevel.entries.firstOrNull { it.level == state.officeLevel.level + 1 }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            item {
                                val offTarget = UpgradePreviewTarget(
                                    id = "office_next",
                                    title = nextLv?.let { "Upgrade Kantor: ${it.title}" } ?: "Kantor Level Maksimal",
                                    subtitle = nextLv?.subtitle ?: "Markas Pusat ISP Nayrex",
                                    kind = PreviewKind.OFFICE_LEVEL,
                                    officeLevel = nextLv ?: state.officeLevel,
                                    statsSummary = "Maks ${nextLv?.maxEmployees ?: state.officeLevel.maxEmployees} Pegawai",
                                    benefitsSummary = nextLv?.let { "Ruang lebih luas (${it.halfWidth * 2}m)" } ?: "Level Maksimal tercapai",
                                    requirementSummary = "Kantor Saat Ini: Lv.${state.officeLevel.level}",
                                    price = nextLv?.upgradeCost ?: 0L,
                                    owned = nextLv == null
                                )
                                UpgradePaperItemCard(
                                    title = offTarget.title,
                                    description = offTarget.benefitsSummary,
                                    icon = Icons.Default.DomainAdd,
                                    selected = selectedPreview.id == offTarget.id,
                                    owned = nextLv == null,
                                    priceText = nextLv?.let { formatRupiah(it.upgradeCost) } ?: "MAKS",
                                    onSelect = { selectedPreview = offTarget },
                                    onBuy = {
                                        selectedPreview = offTarget
                                        vm.buyOfficeUpgrade()
                                    }
                                )
                            }
                            item {
                                UpgradePaperItemCard(
                                    title = "Buka Kantor Cabang Baru",
                                    description = "Cabang aktif saat ini: ${state.branchCount} lokasi (+8 Reputasi).",
                                    icon = Icons.Default.Store,
                                    selected = false,
                                    owned = false,
                                    priceText = "Rp 40.000.000",
                                    onSelect = {},
                                    onBuy = { vm.openBranchOffice() }
                                )
                            }
                            items(VehicleType.entries.filter { it != VehicleType.FOOT }) { v ->
                                val owned = state.ownedVehicle.ordinal >= v.ordinal
                                val vehTarget = UpgradePreviewTarget(
                                    id = "veh_${v.name}",
                                    title = v.displayName,
                                    subtitle = "Armada Lapangan 3D",
                                    kind = PreviewKind.VEHICLE,
                                    vehicleType = v,
                                    statsSummary = "Kecepatan ${v.travelSpeedBoost}x",
                                    benefitsSummary = "Mempercepat perjalanan teknisi ke lokasi pelanggan",
                                    requirementSummary = "Kantor Lv.1+",
                                    price = v.cost,
                                    owned = owned
                                )
                                UpgradePaperItemCard(
                                    title = v.displayName,
                                    description = "Kecepatan perjalanan lapangan ${v.travelSpeedBoost}x lebih cepat.",
                                    icon = Icons.Default.DirectionsCar,
                                    selected = selectedPreview.id == vehTarget.id,
                                    owned = owned,
                                    priceText = formatRupiah(v.cost),
                                    onSelect = { selectedPreview = vehTarget },
                                    onBuy = {
                                        selectedPreview = vehTarget
                                        vm.buyVehicle(v)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallPreviewChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (active) NayrexCyanBright else Color(0xCC1E293E),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .border(1.dp, if (active) NayrexCyanBright else Color(0xFF475569), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) NayrexOnAccent else Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun UpgradePaperItemCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    owned: Boolean,
    priceText: String,
    onSelect: () -> Unit,
    onBuy: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF1C3052) else NayrexNavySurface)
            .border(1.5.dp, if (selected) NayrexCyanBright else NayrexPanelBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(NayrexNavyElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = NayrexTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(description, style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, maxLines = 2)
        }
        if (owned) {
            Surface(color = NayrexEmerald, shape = RoundedCornerShape(6.dp)) {
                Text(
                    "✓ DIMILIKI",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        } else {
            Button(
                onClick = onBuy,
                colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(priceText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun InventoryRackModal(
    state: GameState,
    onOpenComputerOs: () -> Unit,
    onClose: () -> Unit
) {
    PaperBoardModal(
        title = "RAK PERLENGKAPAN & STOK",
        subtitle = "Cek stok router, kabel fiber, konektor & pengiriman dalam perjalanan",
        balanceText = formatRupiah(state.balance),
        onClose = onClose,
        maxWidth = 660.dp
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KasSummaryBox("Router WiFi", "${state.inventory.routers} unit", if (state.inventory.routers <= 1) NayrexCrimson else NayrexTextPrimary, Modifier.weight(1f))
            KasSummaryBox("Kabel Fiber", "${state.inventory.fiberCables} rol", if (state.inventory.fiberCables <= 1) NayrexCrimson else NayrexTextPrimary, Modifier.weight(1f))
            KasSummaryBox("Konektor SC", "${state.inventory.connectors} pcs", if (state.inventory.connectors <= 2) NayrexCrimson else NayrexTextPrimary, Modifier.weight(1f))
            KasSummaryBox("Modem ONT", "${state.inventory.modems} unit", NayrexTextPrimary, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Text("Pengiriman Supplier Dalam Perjalanan (${state.pendingShipments.size}):", style = MaterialTheme.typography.titleMedium, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            if (state.pendingShipments.isEmpty()) {
                item {
                    Text("Tidak ada kiriman pending. Pesan stok kapan saja di Nayrex OS.", color = NayrexTextMuted)
                }
            }
            itemsIndexed(state.pendingShipments, key = { idx, s -> "${idx}_${s.id}" }) { _, s ->
                Surface(
                    color = NayrexNavySurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, NayrexPanelBorder, RoundedCornerShape(8.dp))
                ) {
                    Text(
                        "${s.supplierName}: +${s.routers} Router, +${s.cables} Kabel, +${s.connectors} Konektor — Tiba Hari ke-${s.arrivalDay}",
                        color = NayrexTextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
        Button(
            onClick = onOpenComputerOs,
            colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Pesan Stok di Nayrex OS", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CashierOverlay(
    state: GameState,
    onPayOffline: (String, PaymentMethod) -> Unit,
    onVerifyTransfer: (String) -> Unit,
    onOpenReceipt: (TransactionRecord) -> Unit,
    onClose: () -> Unit
) {
    val unpaidCustomers = remember(state.customers) {
        state.customers.filter { it.hasUnpaidBill || it.status == CustomerStatus.DUE_SOON }
    }
    val pendingTransfers = remember(state.transactions) {
        state.transactions.filter { !it.isVerified && it.method == PaymentMethod.TRANSFER }
    }

    var selectedMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var cashGivenInput by remember { mutableStateOf("") }

    PaperBoardModal(
        title = "KONTER KASIR & PEMBAYARAN",
        subtitle = "Terima tunai / QRIS Nayrex atau verifikasi transfer masuk",
        balanceText = formatRupiah(state.balance),
        onClose = onClose,
        closeTestTag = "close_cashier_button",
        dismissOnOutsideClick = false
    ) {
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Pembayaran Langsung (Cash / QRIS)", style = MaterialTheme.typography.titleMedium, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { selectedMethod = PaymentMethod.CASH },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedMethod == PaymentMethod.CASH) NayrexCyanBright else NayrexNavySurface,
                            contentColor = if (selectedMethod == PaymentMethod.CASH) NayrexOnAccent else NayrexTextSecondary
                        )
                    ) { Text("Tunai (Cash)", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { selectedMethod = PaymentMethod.QRIS },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedMethod == PaymentMethod.QRIS) NayrexCyanBright else NayrexNavySurface,
                            contentColor = if (selectedMethod == PaymentMethod.QRIS) NayrexOnAccent else NayrexTextSecondary
                        )
                    ) { Text("QRIS Nayrex", fontWeight = FontWeight.Bold) }
                }
                if (selectedMethod == PaymentMethod.CASH) {
                    OutlinedTextField(
                        value = cashGivenInput,
                        onValueChange = { cashGivenInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Uang Diterima (hitung kembalian)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    )
                } else {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).border(1.dp, NayrexCyan, RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = "QRIS", tint = NayrexOsInk, modifier = Modifier.size(40.dp))
                            Column {
                                Text("QRIS NAYREX NETWORK", color = NayrexOsInk, fontWeight = FontWeight.Bold)
                                Text("Scan oleh pelanggan lalu tekan Terima & Cetak Struk.", color = NayrexOsInkMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    if (unpaidCustomers.isEmpty()) {
                        item {
                            Text("Semua tagihan pelanggan di kasir sudah lunas!", color = NayrexEmerald, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                    itemsIndexed(unpaidCustomers, key = { idx, cust -> "${idx}_${cust.id}" }) { _, cust ->
                        val cashNum = cashGivenInput.toLongOrNull() ?: cust.monthlyFee
                        val change = (cashNum - cust.monthlyFee).coerceAtLeast(0L)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NayrexNavySurface)
                                .border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cust.name, fontWeight = FontWeight.Bold, color = NayrexTextPrimary)
                                Text("Tagihan: ${formatRupiah(cust.monthlyFee)}", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                if (selectedMethod == PaymentMethod.CASH && cashGivenInput.isNotBlank()) {
                                    Text("Kembalian: ${formatRupiah(change)}", color = NayrexEmerald, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Button(
                                onClick = { onPayOffline(cust.id, selectedMethod) },
                                colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald, contentColor = Color.White)
                            ) {
                                Text("Terima & Struk")
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text("Verifikasi Transfer & Struk", style = MaterialTheme.typography.titleMedium, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    itemsIndexed(pendingTransfers, key = { idx, tx -> "${idx}_pend_${tx.id}" }) { _, tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF192E4D))
                                .border(1.dp, NayrexCyanBright.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${tx.customerName} (${tx.txCode})", fontWeight = FontWeight.Bold, color = NayrexTextPrimary)
                                Text("${formatRupiah(tx.amount)} • ${tx.packageName}", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { onVerifyTransfer(tx.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent)
                            ) {
                                Text("Verifikasi", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    itemsIndexed(state.transactions.filter { it.isVerified }.take(8), key = { idx, tx -> "${idx}_ver_${tx.id}" }) { _, tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NayrexNavySurface)
                                .border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                                .clickable { onOpenReceipt(tx) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${tx.txCode} — ${tx.customerName}", color = NayrexTextPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("${formatRupiah(tx.amount)} • ${tx.method.label}", color = if (tx.isExpense) NayrexCrimson else NayrexEmerald, style = MaterialTheme.typography.labelSmall)
                            }
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "Lihat Struk", tint = NayrexCyanBright)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptModal(
    tx: TransactionRecord,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NayrexSlateChrome,
        titleContentColor = NayrexTextPrimary,
        textContentColor = NayrexTextSecondary,
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(id = R.drawable.nayrex_logo_transparent),
                    contentDescription = "Logo Struk Nayrex",
                    modifier = Modifier.height(44.dp),
                    contentScale = ContentScale.Fit
                )
                Text("STRUK PEMBAYARAN RESMI", fontWeight = FontWeight.Bold, color = NayrexCyanBright, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider(color = NayrexPanelBorder)
                ReceiptRow("ID Transaksi", tx.txCode)
                ReceiptRow("ID Pelanggan", tx.customerId)
                ReceiptRow("Nama Pelanggan", tx.customerName)
                ReceiptRow("Layanan / Paket", tx.packageName)
                ReceiptRow("Waktu", "${tx.dateLabel} • ${tx.timeLabel}")
                ReceiptRow("Metode", tx.method.label)
                HorizontalDivider(color = NayrexPanelBorder)
                ReceiptRow("Nominal", formatRupiah(tx.amount), bold = true)
                ReceiptRow("Status", tx.status, bold = true)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent)
            ) { Text("Selesai", fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun ReceiptRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = NayrexTextMuted, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            color = if (bold) NayrexCyanBright else NayrexTextPrimary,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun CrashRecoveryModal(
    report: CrashReport,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDA080C14))
            .clickable(enabled = false) {}
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        StickyPaperCard(
            tapeAtTopCenter = true,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(min = 420.dp, max = 620.dp)
                .testTag("crash_recovery_dialog")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(NayrexCrimson.copy(alpha = 0.2f))
                            .border(1.5.dp, NayrexCrimson, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.ReportProblem, contentDescription = null, tint = NayrexCrimson, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "GAME TERTUTUP SENDIRI",
                        style = MaterialTheme.typography.headlineSmall,
                        color = NayrexTextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Text(
                    text = "Terakhir kali game ini tertutup sendiri saat kamu bermain. Maaf, ya. Progresmu tersimpan sampai simpanan otomatis terakhir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NayrexTextSecondary
                )
                Text(
                    text = "Supaya bisa kami perbaiki, tolong kirim tangkapan layar ini ke pengembang:",
                    style = MaterialTheme.typography.labelLarge,
                    color = NayrexCyanBright,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    color = Color(0xFF0E1626),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = "${report.breadcrumbs} • main ${report.uptimeSec} dtk • ${report.reason} • RAM sisa ${report.freeRamMb} dari ${report.totalRamMb} MB • ${report.deviceInfo} • Nayrex Network Sim",
                        style = MaterialTheme.typography.labelSmall,
                        color = NayrexTextMuted,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                    contentPadding = PaddingValues(horizontal = 26.dp, vertical = 10.dp),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("crash_recovery_ok_button")
                ) {
                    Text("Mengerti", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun EndOfDayReportModal(
    state: GameState,
    onOpenBukuKas: () -> Unit,
    onOvertime: () -> Unit,
    onEndDay: () -> Unit
) {
    val summary = state.lastClosingSummary ?: DailyFinanceSummary(day = state.day)
    val netProfit = summary.revenue - summary.expenses
    val isProfit = netProfit >= 0L
    val staffLine = if (state.employees.isEmpty()) {
        "Belum ada teknisi tambahan — Derrex menangani seluruh tiket."
    } else {
        "${state.employees.size} staf aktif (${summary.staffJobsToday} tiket selesai oleh tim)."
    }
    val xpPerLevel = 500
    val xpInRank = state.companyXp % xpPerLevel
    val xpFrac = (xpInRank.toFloat() / xpPerLevel).coerceIn(0.08f, 1f)
    val litStars = (summary.avgSatisfaction / 20f).toInt().coerceIn(1, 5)
    val ratingText = "%.1f / 5,0".format((summary.avgSatisfaction / 20f).coerceIn(1f, 5f))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD6080D16))
            .clickable(enabled = false) {}
            .safeDrawingPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        StickyPaperCard(
            tapeAtTopCenter = true,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(min = 560.dp, max = 880.dp)
                .fillMaxHeight(0.92f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // LEFT RECEIPT COLUMN: Financial Breakdown + UNTUNG/RUGI Stamp + Barcode
                Surface(
                    color = NayrexNavySurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .border(1.2.dp, NayrexPanelBorder, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = state.companyName.uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = NayrexCyanBright,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                            Text(
                                text = "LAPORAN HARI ${summary.day} • ${state.dayOfWeekLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = NayrexTextPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                            DashedReceiptDivider()

                            ReceiptFinanceRow("Pendapatan Servis & Pasang", formatRupiah(summary.serviceRevenue), NayrexEmerald)
                            ReceiptFinanceRow("Tagihan Langganan & Kasir", formatRupiah(summary.subscriptionRevenue), NayrexEmerald)
                            Spacer(Modifier.height(2.dp))
                            ReceiptFinanceRow("Belanja Stok Hardware", "-${formatRupiah(summary.stockExpense)}", NayrexCrimson)
                            ReceiptFinanceRow("Rekrut & Gaji Staf", "-${formatRupiah(summary.staffAndPayrollExpense)}", NayrexCrimson)
                            ReceiptFinanceRow("Tagihan & Pajak Operasional", "-${formatRupiah(summary.billsAndTaxExpense)}", NayrexCrimson)
                            if (summary.overtimeCost > 0L) {
                                ReceiptFinanceRow("Upah Lembur (s.d 22:00)", "-${formatRupiah(summary.overtimeCost)}", NayrexCrimson)
                            }
                            if (summary.promoAndUpgradeExpense > 0L) {
                                ReceiptFinanceRow("Upgrade, Promo & Lainnya", "-${formatRupiah(summary.promoAndUpgradeExpense)}", NayrexCrimson)
                            }

                            DashedReceiptDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (isProfit) "LABA BERSIH" else "RUGI BERSIH",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = NayrexTextPrimary,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = if (isProfit) "+${formatRupiah(netProfit)}" else "-${formatRupiah(kotlin.math.abs(netProfit))}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (isProfit) NayrexEmerald else NayrexCrimson,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                // Angled Stamp Badge (UNTUNG / RUGI)
                                val stampColor = if (isProfit) NayrexEmerald else NayrexCrimson
                                Box(
                                    modifier = Modifier
                                        .rotate(-7f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(stampColor.copy(alpha = 0.14f))
                                        .border(2.dp, stampColor, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isProfit) "UNTUNG" else "RUGI",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = stampColor,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        // Vector Barcode & Footer
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ReceiptBarcode(seed = summary.day * 37 + summary.jobsCompleted * 13)
                            Text(
                                text = "No. 00${summary.day} • Terima kasih sudah bekerja keras hari ini!",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                // RIGHT COLUMN: Operational KPIs, Stars, XP, Staff, Loan & CTAs
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "KANTOR TUTUP",
                            style = MaterialTheme.typography.headlineSmall,
                            color = NayrexTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )

                        // 3 KPI Tiles
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            EodKpiTile("Dilayani", "${summary.jobsCompleted}", NayrexCyanBright, Modifier.weight(1f))
                            EodKpiTile("Tertunda", "${summary.jobsPending}", if (summary.jobsPending > 0) NayrexAmber else NayrexTextPrimary, Modifier.weight(1f))
                            EodKpiTile("Nilai S", "${summary.perfectJobsToday}", NayrexEmerald, Modifier.weight(1f))
                        }

                        // Stars & Reputation Row
                        Surface(
                            color = NayrexNavySurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Rata-rata bintang", style = MaterialTheme.typography.labelLarge, color = NayrexTextSecondary)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        for (s in 1..5) {
                                            Icon(
                                                Icons.Default.Star,
                                                contentDescription = null,
                                                tint = if (s <= litStars) NayrexStarAmber else Color(0xFF334155),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Text(ratingText, style = MaterialTheme.typography.labelLarge, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Reputasi Perusahaan", style = MaterialTheme.typography.labelLarge, color = NayrexTextSecondary)
                                    Text("${state.reputationTierLabel} (${state.reputation}%)", style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Company Level & XP Bar
                        Surface(
                            color = NayrexNavySurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Lv.${state.companyLevelRank} • ${state.officeLevel.title}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NayrexCyanBright,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        "+${summary.xpGainedToday} XP",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NayrexEmerald,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { xpFrac },
                                    color = NayrexCyanBright,
                                    trackColor = Color(0xFF23324D),
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }

                        // Staff Report + Optional Loan Card
                        Surface(
                            color = NayrexNavySurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Laporan Tim & Jaringan", style = MaterialTheme.typography.labelLarge, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                                Text(staffLine, style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                                Text(
                                    "Pelanggan aktif: ${state.activeCustomersCount} • Bandwidth ${state.usedBandwidthMbps}/${state.bandwidthCapacityMbps} Mbps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NayrexCyanBright
                                )
                                if (state.loan.active) {
                                    Text(
                                        "Cicilan berikutnya: ${formatRupiah(state.loan.dailyInstallment)} (${state.loan.daysRemaining} hari lagi)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NayrexAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Kas + Buku Kas + Lembur + Hari Berikutnya
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = Color(0xFF101929),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Kas toko sekarang", style = MaterialTheme.typography.labelLarge, color = NayrexTextSecondary)
                                Text(formatRupiah(state.balance), style = MaterialTheme.typography.titleMedium, color = NayrexEmerald, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = onOpenBukuKas,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("eod_bukukas_button")
                                ) {
                                    Text("Buku Kas", color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                                }
                                if (!state.overtimeActive && state.minuteOfDay < 21 * 60) {
                                    OutlinedButton(
                                        onClick = onOvertime,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("overtime_button")
                                    ) {
                                        Text("Lembur", color = NayrexAmber, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Button(
                                onClick = onEndDay,
                                colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("end_day_button")
                            ) {
                                Text("Selanjutnya", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptFinanceRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary, maxLines = 1, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DashedReceiptDivider() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .height(2.dp)
    ) {
        drawLine(
            color = Color(0xFF33476A),
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
        )
    }
}

@Composable
private fun ReceiptBarcode(seed: Int) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.76f)
            .height(24.dp)
    ) {
        val bars = 38
        val step = size.width / bars
        for (i in 0 until bars) {
            val hHash = ((i * 73 + seed) % 11)
            val wFrac = if (hHash % 3 == 0) 0.72f else if (hHash % 2 == 0) 0.48f else 0.28f
            drawRect(
                color = Color(0xFF94A3B8),
                topLeft = Offset(i * step, 0f),
                size = Size(step * wFrac, size.height)
            )
        }
    }
}

@Composable
private fun EodKpiTile(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(
        color = NayrexNavySurface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted)
        }
    }
}
