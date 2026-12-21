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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.graphics.Brush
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
    onSelectChoice: (DialogueChoice) -> Unit = {},
    onDismiss: () -> Unit
) {
    val isNanay = dialogue.portraitKey == "nanay" || dialogue.speakerName.contains("Nanay", ignoreCase = true)
    val isKasir = dialogue.portraitKey == "kasir"
    val borderAccent = when {
        isNanay -> Color(0xFFF472B6)
        isKasir -> NayrexEmerald
        else -> NayrexCyanBright
    }
    val hasChoices = dialogue.choices.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 18.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        StickyPaperCard(
            tapeAtTopLeft = true,
            modifier = Modifier
                .fillMaxWidth(0.80f)
                .widthIn(max = 780.dp)
                .then(if (!hasChoices) Modifier.clickable { onDismiss() } else Modifier)
                .testTag("dialogue_box")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(if (isNanay) Color(0xFF3A1D32) else NayrexNavyElevated)
                            .border(2.dp, borderAccent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                dialogue.isPhoneCall -> Icons.Default.PhoneInTalk
                                isNanay -> Icons.Default.Face3
                                isKasir -> Icons.Default.SupportAgent
                                else -> Icons.Default.RecordVoiceOver
                            },
                            contentDescription = dialogue.speakerName,
                            tint = borderAccent,
                            modifier = Modifier.size(28.dp)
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
                                    color = borderAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(dialogue.text, style = MaterialTheme.typography.bodyLarge, color = NayrexTextSecondary)
                    }

                    if (!hasChoices) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = borderAccent, contentColor = NayrexOnAccent),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dialogue_next_button")
                        ) {
                            Text("Lanjut", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (hasChoices) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dialogue.choices.forEach { choice ->
                            OutlinedButton(
                                onClick = { onSelectChoice(choice) },
                                border = androidx.compose.foundation.BorderStroke(1.2.dp, borderAccent.copy(alpha = 0.75f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("dialogue_choice_${choice.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = borderAccent, modifier = Modifier.size(16.dp))
                                    Text(
                                        choice.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = NayrexTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeddingCutsceneModal(
    state: GameState,
    onComplete: () -> Unit
) {
    val q = state.nanayQuest
    val venue = q.weddingVenue.ifBlank { "Taman Kota Nayrex" }
    val invites = if (q.weddingInvitesSent.isNotEmpty()) q.weddingInvitesSent else listOf("Keluarga", "Tim Nayrex")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD4100C18))
            .safeDrawingPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        StickyPaperCard(
            tapeAtTopCenter = true,
            modifier = Modifier
                .widthIn(min = 380.dp, max = 660.dp)
                .testTag("wedding_cutscene_modal")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Favorite, contentDescription = "Pernikahan", tint = Color(0xFFF472B6), modifier = Modifier.size(34.dp))
                Text(
                    "PERNIKAHAN DERREX & NANAY",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color(0xFFFDE68A),
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "$venue • Hari ke-${state.day}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFF9A8D4),
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF15315A))
                                .border(2.5.dp, NayrexCyanBright, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, contentDescription = "Derrex", tint = NayrexCyanBright, modifier = Modifier.size(34.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Derrex", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Mempelai Pria", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright)
                    }
                    Icon(Icons.Default.VolunteerActivism, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(28.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4A1D3D))
                                .border(2.5.dp, Color(0xFFF9A8D4), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Face3, contentDescription = "Nanay", tint = Color(0xFFF9A8D4), modifier = Modifier.size(34.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Nanay", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Mempelai Wanita", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF9A8D4))
                    }
                }

                Surface(
                    color = NayrexNavySurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF6B3C5C), RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "\"Dari pelanggan yang datang membawa router, kini kita melangkah bersama membangun masa depan dan Nayrex Network.\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NayrexTextPrimary
                        )
                        Text(
                            "Tamu Hadir: ${invites.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A)
                        )
                        if (state.employees.isNotEmpty()) {
                            Text(
                                "Ucapan Tim: \"Selamat menempuh hidup baru Bos Derrex & Kak Nanay!\" — ${state.employees.joinToString { it.name.substringBefore(" ") }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexEmerald
                            )
                        }
                    }
                }

                Button(
                    onClick = onComplete,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899), contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("wedding_complete_button")
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Simpan Foto Kenangan & Lanjutkan", fontWeight = FontWeight.ExtraBold)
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
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C))))
                            .border(2.dp, Color(0xFFFFD4D4), CircleShape)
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
    val endCash = state.openingBalanceToday + cashIn - cashOut

    NayrexGlossyModal(
        title = "Buku Kas",
        subtitle = "Catatan pemasukan dan pengeluaran perusahaan",
        headerIcon = Icons.AutoMirrored.Filled.ReceiptLong,
        balanceText = formatRupiah(state.balance),
        onClose = onClose,
        closeTestTag = "close_bukukas_button",
        maxWidth = 880.dp,
        maxHeightFraction = 0.92f
    ) {
        // Summary cards + Day selector pills (gold active) matching Buku Kas mockup
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BukuKasStatCard(Icons.Default.MonetizationOn, Color(0xFFFBBF24), "Kas Awal Hari", formatRupiah(state.openingBalanceToday), Color.White, Modifier.weight(1f))
            BukuKasStatCard(Icons.Default.ArrowUpward, Color(0xFF4ADE80), "Uang Masuk", formatRupiah(cashIn), Color(0xFF4ADE80), Modifier.weight(1f))
            BukuKasStatCard(Icons.Default.ArrowDownward, Color(0xFFF87171), "Uang Keluar", "-${formatRupiah(cashOut)}", Color(0xFFF87171), Modifier.weight(1f))
            BukuKasStatCard(Icons.Default.AccountBalanceWallet, NayrexCyanBright, "Kas Akhir Hari", formatRupiah(endCash), Color.White, Modifier.weight(1f))

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                availableDays.forEach { d ->
                    val sel = d == selectedDay
                    Surface(
                        color = if (sel) NayrexCtaGoldMid else Color(0xFF142B52),
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = if (sel) 4.dp else 1.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(
                                1.5.dp,
                                if (sel) Color(0xFFFFF3B0) else Color(0xFF3B82F6).copy(alpha = 0.65f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedDay = d }
                            .testTag("bukukas_day_$d")
                    ) {
                        Text(
                            "Hari $d",
                            fontSize = 11.sp,
                            color = if (sel) NayrexCtaGoldInk else Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Striped dark navy ledger table with glossy blue header
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0C1E3B))
                .border(1.5.dp, Color(0xFF3B82F6).copy(alpha = 0.65f), RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(NayrexHeaderBlueEnd, NayrexDeepNavy)))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Jam", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(56.dp))
                Text("Keterangan", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Text("Jenis", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(104.dp))
                Text("Jumlah", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(120.dp))
                Text("Saldo", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(116.dp))
            }

            LazyColumn(modifier = Modifier.weight(1f)) {
                if (dayTx.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text("Belum ada catatan transaksi untuk Hari $selectedDay.", color = Color(0xFF9EC3F2), fontSize = 12.sp)
                        }
                    }
                }
                itemsIndexed(dayTx, key = { idx, tx -> "${idx}_${tx.id}" }) { idx, tx ->
                    val rowBg = if (idx % 2 == 0) Color(0xFF0E2242) else Color(0xFF132C54)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .clickable { onOpenReceipt(tx) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tx.timeLabel, fontSize = 11.sp, color = Color(0xFF9EC3F2), fontWeight = FontWeight.SemiBold, modifier = Modifier.width(56.dp))
                        Text(
                            "${tx.customerName} (${tx.txCode})",
                            fontSize = 11.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Box(modifier = Modifier.width(104.dp)) {
                            Surface(
                                color = if (tx.isExpense) Color(0xFFDC2626) else Color(0xFF16A34A),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    if (tx.isExpense) "Pengeluaran" else "Pemasukan",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (tx.isExpense) "-${formatRupiah(tx.amount)}" else "+${formatRupiah(tx.amount)}",
                            fontSize = 11.sp,
                            color = if (tx.isExpense) Color(0xFFF87171) else Color(0xFF4ADE80),
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.width(120.dp)
                        )
                        Text(
                            text = formatRupiah(tx.runningBalance.takeIf { it > 0 } ?: state.balance),
                            fontSize = 11.sp,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(116.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF142D57))
                .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.Info, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(14.dp))
            Text(
                "Catatan kas di atas merupakan transaksi hari ke-$selectedDay. Ketuk baris untuk melihat struk.",
                fontSize = 10.sp,
                color = Color(0xFFD6E6FA),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun BukuKasStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier
) {
    Surface(
        color = Color(0xFF132A52),
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 2.dp,
        modifier = modifier.border(1.2.dp, Color(0xFF3B82F6).copy(alpha = 0.65f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Column {
                Text(label, fontSize = 9.sp, color = Color(0xFF9EC3F2), maxLines = 1)
                Text(value, fontSize = 11.sp, color = valueColor, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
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
    var processingItemId by remember { mutableStateOf<String?>(null) }
    val previewRenderer = remember { UpgradePreviewRenderer() }
    var previewGlView by remember { mutableStateOf<GLSurfaceView?>(null) }

    LaunchedEffect(processingItemId) {
        if (processingItemId != null) {
            kotlinx.coroutines.delay(260L)
            processingItemId = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            previewGlView?.onPause()
            previewGlView = null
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
            OutlinedButton(
                onClick = { vm.cycleWallTheme() },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("Cat Dinding", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
                                isFocusable = false
                                isFocusableInTouchMode = false
                                isClickable = false
                                setRenderer(previewRenderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                previewGlView = this
                            }
                        },
                        update = { view ->
                            if (previewGlView !== view) previewGlView = view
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
                            items(itemsList, key = { it.name }) { furn ->
                                val itemId = "furn_${furn.name}"
                                val owned = state.furniture.any { it.type == furn } && !allowRepeats && furn != FurnitureType.TECH_DESK && furn != FurnitureType.SUPPLY_RACK
                                val locked = state.officeLevel.level < furn.minOfficeLevel
                                val affordable = state.balance >= furn.cost
                                val previewTarget = UpgradePreviewTarget(
                                    id = itemId,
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
                                    lockedLabel = if (locked) "TERKUNCI Lv.${furn.minOfficeLevel}" else null,
                                    affordable = affordable,
                                    isProcessing = processingItemId == itemId,
                                    actionPrefix = "BELI",
                                    priceText = formatRupiah(furn.cost),
                                    testTag = "upgrade_buy_${furn.name.lowercase()}",
                                    onSelect = { selectedPreview = previewTarget },
                                    onBuy = {
                                        if (processingItemId != null) return@UpgradePaperItemCard
                                        processingItemId = itemId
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
                            item(key = "pc_tier_upg") {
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
                                    affordable = state.balance >= pcCost,
                                    isProcessing = processingItemId == "pc_tier_upg",
                                    actionPrefix = "UPGRADE",
                                    priceText = formatRupiah(pcCost),
                                    testTag = "upgrade_buy_pc_tier",
                                    onSelect = { selectedPreview = pcTarget },
                                    onBuy = {
                                        if (processingItemId != null) return@UpgradePaperItemCard
                                        processingItemId = "pc_tier_upg"
                                        selectedPreview = pcTarget
                                        vm.upgradePcTier()
                                    }
                                )
                            }
                            items(hardwareEntries, key = { it.first }) { (hwKey, hwName, hwDesc) ->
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
                                    testTag = "upgrade_preview_${hwKey.lowercase()}",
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
                            items(candidates, key = { it.first }) { (name, role) ->
                                val itemId = "hire_$name"
                                val hired = state.employees.any { it.name == name }
                                val slotFull = !hired && state.employees.size >= state.officeLevel.maxEmployees
                                UpgradePaperItemCard(
                                    title = "$name (${role.title})",
                                    description = "Gaji ${formatRupiah(role.baseWeeklySalary)}/mgg • Slot ${state.employees.size}/${state.officeLevel.maxEmployees}",
                                    icon = Icons.Default.PersonAdd,
                                    selected = false,
                                    owned = hired,
                                    lockedLabel = if (slotFull) "SLOT PENUH" else null,
                                    affordable = state.balance >= 500_000L,
                                    isProcessing = processingItemId == itemId,
                                    actionPrefix = "REKRUT",
                                    priceText = "Rp 500.000",
                                    testTag = "upgrade_hire_${role.name.lowercase()}",
                                    onSelect = {},
                                    onBuy = {
                                        if (processingItemId != null) return@UpgradePaperItemCard
                                        processingItemId = itemId
                                        vm.hireEmployee(name, role)
                                    }
                                )
                            }
                        }
                    }
                    7 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(ServiceZone.entries, key = { it.name }) { z ->
                                val itemId = "zone_${z.name}"
                                val unlocked = z in state.unlockedZones
                                UpgradePaperItemCard(
                                    title = "Area ${z.displayName}",
                                    description = "Rata-rata nilai kontrak: ${formatRupiah(z.avgHouseIncome)}",
                                    icon = Icons.Default.LocationOn,
                                    selected = false,
                                    owned = unlocked,
                                    affordable = state.balance >= z.unlockCost,
                                    isProcessing = processingItemId == itemId,
                                    actionPrefix = "BUKA",
                                    priceText = formatRupiah(z.unlockCost),
                                    testTag = "upgrade_zone_${z.name.lowercase()}",
                                    onSelect = {},
                                    onBuy = {
                                        if (processingItemId != null) return@UpgradePaperItemCard
                                        processingItemId = itemId
                                        vm.unlockZone(z)
                                    }
                                )
                            }
                            item(key = "olt_expand") {
                                UpgradePaperItemCard(
                                    title = "Ekspansi OLT +250 Mbps",
                                    description = "Kapasitas saat ini ${state.bandwidthCapacityMbps} Mbps.",
                                    icon = Icons.Default.Speed,
                                    selected = false,
                                    owned = false,
                                    affordable = state.balance >= 6_000_000L,
                                    isProcessing = processingItemId == "olt_expand",
                                    actionPrefix = "UPGRADE",
                                    priceText = "Rp 6.000.000",
                                    testTag = "upgrade_olt_expand",
                                    onSelect = {},
                                    onBuy = {
                                        if (processingItemId != null) return@UpgradePaperItemCard
                                        processingItemId = "olt_expand"
                                        vm.expandBandwidth()
                                    }
                                )
                            }
                        }
                    }
                    else -> {
                        val nextLv = OfficeLevel.entries.firstOrNull { it.level == state.officeLevel.level + 1 }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            item(key = "office_next") {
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
                                    affordable = nextLv == null || state.balance >= nextLv.upgradeCost,
                                    isProcessing = processingItemId == "office_next",
                                    actionPrefix = "UPGRADE",
                                    priceText = nextLv?.let { formatRupiah(it.upgradeCost) } ?: "MAKS",
                                    testTag = "upgrade_office_next",
                                    onSelect = { selectedPreview = offTarget },
                                    onBuy = {
                                        if (processingItemId != null) return@UpgradePaperItemCard
                                        processingItemId = "office_next"
                                        selectedPreview = offTarget
                                        vm.buyOfficeUpgrade()
                                    }
                                )
                            }
                            item(key = "branch_new") {
                                UpgradePaperItemCard(
                                    title = "Buka Kantor Cabang Baru",
                                    description = "Cabang aktif saat ini: ${state.branchCount} lokasi (+8 Reputasi).",
                                    icon = Icons.Default.Store,
                                    selected = false,
                                    owned = false,
                                    affordable = state.balance >= 40_000_000L,
                                    isProcessing = processingItemId == "branch_new",
                                    actionPrefix = "BELI",
                                    priceText = "Rp 40.000.000",
                                    testTag = "upgrade_open_branch",
                                    onSelect = {},
                                    onBuy = {
                                        if (processingItemId != null) return@UpgradePaperItemCard
                                        processingItemId = "branch_new"
                                        vm.openBranchOffice()
                                    }
                                )
                            }
                            items(VehicleType.entries.filter { it != VehicleType.FOOT }, key = { it.name }) { v ->
                                val itemId = "veh_${v.name}"
                                val owned = state.ownedVehicle.ordinal >= v.ordinal
                                val estMins = (28f / v.travelSpeedBoost).toInt()
                                val vehTarget = UpgradePreviewTarget(
                                    id = itemId,
                                    title = v.displayName,
                                    subtitle = "Armada Lapangan 3D",
                                    kind = PreviewKind.VEHICLE,
                                    vehicleType = v,
                                    statsSummary = "Kecepatan ${v.travelSpeedBoost}x • Kargo ${v.baseRouterCapacity}R/${v.baseCableCapacity}K",
                                    benefitsSummary = "Mempercepat perjalanan teknisi (~${estMins}m) & muat perangkat",
                                    requirementSummary = "Kantor Lv.1+",
                                    price = v.cost,
                                    owned = owned
                                )
                                UpgradePaperItemCard(
                                    title = v.displayName,
                                    description = "Kecepatan ${v.travelSpeedBoost}x (~${estMins}m) • Muat ${v.baseRouterCapacity} Router, ${v.baseCableCapacity} Kabel.",
                                    icon = Icons.Default.DirectionsCar,
                                    selected = selectedPreview.id == vehTarget.id,
                                    owned = owned,
                                    affordable = state.balance >= v.cost,
                                    isProcessing = processingItemId == itemId,
                                    actionPrefix = "BELI",
                                    priceText = formatRupiah(v.cost),
                                    testTag = "upgrade_buy_${v.name.lowercase()}",
                                    onSelect = { selectedPreview = vehTarget },
                                    onBuy = {
                                        if (processingItemId != null) return@UpgradePaperItemCard
                                        processingItemId = itemId
                                        selectedPreview = vehTarget
                                        vm.buyVehicle(v)
                                    }
                                )
                            }
                            if (state.ownedVehicle != VehicleType.FOOT) {
                                val vl = state.vehicleLogistics
                                item {
                                    Surface(
                                        color = Color(0xFF152238),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.5.dp, NayrexCyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "LOGISTIK & BBM ${state.ownedVehicle.displayName.uppercase()}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = NayrexCyanBright,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Text(
                                                    "Estimasi ${state.estimatedFieldTravelMinutes}m (${String.format("%.1f", state.effectiveVehicleSpeedBoost)}x)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NayrexEmerald,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "BBM: ${vl.fuelPercent.toInt()}% (Hemat ${state.fuelBurnPerTripPct.toInt()}%/tugas)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (vl.fuelPercent < 25f) NayrexAmber else NayrexTextPrimary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    LinearProgressIndicator(
                                                        progress = { (vl.fuelPercent / 100f).coerceIn(0f, 1f) },
                                                        color = if (vl.fuelPercent < 25f) NayrexAmber else NayrexEmerald,
                                                        trackColor = Color(0xFF23324D),
                                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                                    )
                                                }
                                                Button(
                                                    onClick = { vm.refuelVehicle() },
                                                    colors = ButtonDefaults.buttonColors(containerColor = NayrexAmber, contentColor = NayrexOnAccent),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.testTag("refuel_vehicle_button")
                                                ) {
                                                    Text("Isi BBM", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "Kargo Router: ${vl.loadedRouters}/${state.maxVehicleRouterCapacity} (Gudang ${state.inventory.routers})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = NayrexTextPrimary
                                                    )
                                                    Text(
                                                        "Kargo Kabel: ${vl.loadedCables}/${state.maxVehicleCableCapacity} (Gudang ${state.inventory.fiberCables})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = NayrexTextPrimary
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = { vm.loadVehicleCargo(-1, -1) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Text("-1", color = NayrexTextSecondary, style = MaterialTheme.typography.labelSmall)
                                                }
                                                OutlinedButton(
                                                    onClick = { vm.loadVehicleCargo(1, 1) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Text("+1", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall)
                                                }
                                                Button(
                                                    onClick = { vm.syncMaxVehicleCargo() },
                                                    colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.testTag("load_cargo_max_button")
                                                ) {
                                                    Text("Muat Penuh", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }

                                val vehicleSubsystems = listOf(
                                    Triple("engine", "Upgrade Mesin (${vl.engineUpgradeLevel}/4)", "Percepat perjalanan teknisi lapangan (+0.35x)"),
                                    Triple("cargo", "Upgrade Bagasi (${vl.cargoUpgradeLevel}/4)", "Tambah kapasitas +1 Router & +2 Kabel"),
                                    Triple("fuel", "Upgrade Tangki BBM (${vl.fuelTankLevel}/4)", "Hemat konsumsi BBM & isi penuh tangki")
                                )
                                items(vehicleSubsystems, key = { "sub_${it.first}" }) { (subKey, title, desc) ->
                                    val curLv = when (subKey) {
                                        "engine" -> vl.engineUpgradeLevel
                                        "cargo" -> vl.cargoUpgradeLevel
                                        else -> vl.fuelTankLevel
                                    }
                                    val cost = 1_800_000L + curLv * 1_200_000L
                                    val itemId = "sub_$subKey"
                                    UpgradePaperItemCard(
                                        title = title,
                                        description = desc,
                                        icon = when (subKey) {
                                            "engine" -> Icons.Default.Speed
                                            "cargo" -> Icons.Default.Inventory2
                                            else -> Icons.Default.LocalGasStation
                                        },
                                        selected = false,
                                        owned = curLv >= 4,
                                        affordable = state.balance >= cost,
                                        isProcessing = processingItemId == itemId,
                                        actionPrefix = "UPGRADE",
                                        priceText = if (curLv >= 4) "MAKS" else formatRupiah(cost),
                                        testTag = "upgrade_veh_sub_$subKey",
                                        onSelect = {},
                                        onBuy = {
                                            if (processingItemId != null) return@UpgradePaperItemCard
                                            processingItemId = itemId
                                            vm.upgradeVehicleSubsystem(subKey)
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
    lockedLabel: String? = null,
    affordable: Boolean = true,
    isProcessing: Boolean = false,
    actionPrefix: String = "BELI",
    testTag: String = "",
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
            Icon(icon, contentDescription = null, tint = if (lockedLabel != null) NayrexTextMuted else NayrexCyanBright, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = NayrexTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(description, style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, maxLines = 2)
        }
        when {
            owned -> {
                Surface(color = NayrexEmerald, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        "✓ DIMILIKI",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
            lockedLabel != null -> {
                Surface(
                    color = Color(0xFF334155),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.border(1.dp, Color(0xFF64748B), RoundedCornerShape(6.dp))
                ) {
                    Text(
                        lockedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE2E8F0),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
            isProcessing -> {
                Surface(
                    color = Color(0xFF1D4ED8),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        "DIPROSES...",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            else -> {
                Button(
                    onClick = onBuy,
                    enabled = affordable,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (actionPrefix == "UPGRADE") NayrexCtaGoldMid else NayrexCyanBright,
                        contentColor = if (actionPrefix == "UPGRADE") NayrexCtaGoldInk else NayrexOnAccent,
                        disabledContainerColor = Color(0xFF3B1F29),
                        disabledContentColor = Color(0xFFFCA5A5)
                    ),
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (!affordable) "SALDO KURANG" else actionPrefix,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(priceText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun KasSummaryBox(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        color = NayrexNavySurface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.ExtraBold)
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
    npcAgents: List<NpcCustomerAgent> = emptyList(),
    onServeCounterQueue: () -> Unit = {},
    onStartBargain: (String?) -> Unit = {},
    onHandoverPickup: (String) -> Unit = {},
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
    val readyPickups = remember(state.jobs) {
        state.jobs.filter { it.readyForPickup && it.status != JobStatus.COMPLETED }
    }
    val standingQueue = remember(npcAgents) {
        npcAgents.filter { !it.isNanaySpecial && !it.angryLeaving && (it.state == NpcState.INTERACTING || it.queueSlot in 0..1) }
            .sortedBy { if (it.queueSlot >= 0) it.queueSlot else 2 }
    }
    val seatedWaitingCount = remember(npcAgents) {
        npcAgents.count { !it.isNanaySpecial && it.state == NpcState.WAITING && it.queueSlot == -1 }
    }
    val counterWaiter = standingQueue.firstOrNull() ?: npcAgents.firstOrNull { !it.isNanaySpecial && it.state == NpcState.WAITING }

    var selectedMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var cashGivenInput by remember { mutableStateOf("") }

    NayrexGlossyModal(
        title = "Konter Kasir & Pembayaran",
        subtitle = "Antrian konter: ${standingQueue.size}/2 berdiri • $seatedWaitingCount duduk menunggu",
        headerIcon = Icons.Default.PointOfSale,
        balanceText = formatRupiah(state.balance),
        onClose = onClose,
        closeTestTag = "close_cashier_button",
        maxWidth = 880.dp,
        dismissOnOutsideClick = false
    ) {
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1.05f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                counterWaiter?.let { waiter ->
                    Surface(
                        color = Color(0xFF1D2D4E),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.8.dp, NayrexCtaGoldMid, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(NayrexCtaGoldMid.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = NayrexCtaGoldTop, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${waiter.name} (Antrian Slot ${if (waiter.queueSlot >= 0) waiter.queueSlot + 1 else 1})",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        "${if (waiter.intentRepair) "Servis Router" else "Bayar Tagihan"} • ${formatRupiah(waiter.amountDue)} • Sabar ${waiter.patience}%",
                                        color = NayrexCtaGoldTop,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                if (waiter.intentRepair) {
                                    NayrexGoldButton(
                                        text = "Tawar & Servis",
                                        leadingIcon = Icons.Default.Handshake,
                                        testTag = "cashier_bargain_button",
                                        modifier = Modifier.weight(1f).height(40.dp),
                                        onClick = { onStartBargain(waiter.id) }
                                    )
                                }
                                Button(
                                    onClick = onServeCounterQueue,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White),
                                    modifier = Modifier.weight(0.8f).minimumInteractiveComponentSize().testTag("serve_counter_npc_button")
                                ) {
                                    Text("Layani", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // Ready-for-pickup DITINGGAL routers
                if (readyPickups.isNotEmpty()) {
                    Text("Router Siap Diambil (${readyPickups.size})", fontSize = 12.sp, color = Color(0xFF4ADE80), fontWeight = FontWeight.ExtraBold)
                    readyPickups.take(2).forEach { job ->
                        Surface(
                            color = Color(0xFF0E3228),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, Color(0xFF22C55E), RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(job.customerName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("Siap diambil H-${job.pickupScheduledDay} • ${formatRupiah(job.effectiveFee)}", color = Color(0xFF86EFAC), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { onHandoverPickup(job.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("handover_pickup_${job.id}")
                                ) {
                                    Text("Serahkan & Terima Bayar", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }

                Text("Pembayaran Tagihan (Cash / QRIS)", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.CASH to "Tunai (Cash)", PaymentMethod.QRIS to "QRIS Nayrex").forEach { (m, label) ->
                        val active = selectedMethod == m
                        Surface(
                            color = if (active) NayrexBlue else Color(0xFF142B52),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(1.5.dp, if (active) NayrexCyanBright else Color(0xFF3B82F6).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable { selectedMethod = m }
                        ) {
                            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
                if (selectedMethod == PaymentMethod.CASH) {
                    OutlinedTextField(
                        value = cashGivenInput,
                        onValueChange = { cashGivenInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Uang Diterima", fontSize = 11.sp, color = Color(0xFF9EC3F2)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = NayrexCyanBright,
                            unfocusedBorderColor = Color(0xFF3B82F6).copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    if (unpaidCustomers.isEmpty()) {
                        item {
                            Text("Semua tagihan pelanggan sudah lunas!", color = Color(0xFF4ADE80), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    itemsIndexed(unpaidCustomers, key = { idx, cust -> "${idx}_${cust.id}" }) { _, cust ->
                        val cashNum = cashGivenInput.toLongOrNull() ?: cust.monthlyFee
                        val change = (cashNum - cust.monthlyFee).coerceAtLeast(0L)
                        Surface(
                            color = Color(0xFF132A52),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cust.name, fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 12.sp)
                                    Text("Tagihan: ${formatRupiah(cust.monthlyFee)}", color = NayrexCyanBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    if (selectedMethod == PaymentMethod.CASH && cashGivenInput.isNotBlank()) {
                                        Text("Kembalian: ${formatRupiah(change)}", color = Color(0xFF4ADE80), fontSize = 10.sp)
                                    }
                                }
                                Button(
                                    onClick = { onPayOffline(cust.id, selectedMethod) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White)
                                ) {
                                    Text("Terima", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(0.95f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Verifikasi Transfer & Struk", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    itemsIndexed(pendingTransfers, key = { idx, tx -> "${idx}_pend_${tx.id}" }) { _, tx ->
                        Surface(
                            color = Color(0xFF153466),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().border(1.5.dp, NayrexCyanBright, RoundedCornerShape(10.dp))
                        ) {
                            Row(modifier = Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tx.customerName} (${tx.txCode})", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 11.sp)
                                    Text("${formatRupiah(tx.amount)} • ${tx.packageName}", color = NayrexCyanBright, fontSize = 10.sp)
                                }
                                Button(
                                    onClick = { onVerifyTransfer(tx.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue, contentColor = Color.White)
                                ) {
                                    Text("Verifikasi", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    itemsIndexed(state.transactions.filter { it.isVerified }.take(8), key = { idx, tx -> "${idx}_ver_${tx.id}" }) { _, tx ->
                        Surface(
                            color = Color(0xFF12274B),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable { onOpenReceipt(tx) }
                        ) {
                            Row(modifier = Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tx.txCode} — ${tx.customerName}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("${formatRupiah(tx.amount)} • ${tx.method.label}", color = if (tx.isExpense) Color(0xFFF87171) else Color(0xFF4ADE80), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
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
    val todayTx = remember(state.transactions, summary.day) { state.transactions.filter { it.day == summary.day && !it.isExpense }.take(5) }
    val xpPerLevel = 500
    val xpFrac = ((state.companyXp % xpPerLevel).toFloat() / xpPerLevel).coerceIn(0.08f, 1f)
    val litStars = (summary.avgSatisfaction / 20f).toInt().coerceIn(1, 5)
    val ratingText = "%.1f / 5,0".format((summary.avgSatisfaction / 20f).coerceIn(1f, 5f))

    NayrexGlossyModal(
        title = "Laporan Akhir Hari",
        subtitle = "Ringkasan operasional & keuangan • Hari ke-${summary.day}",
        headerIcon = Icons.Default.Assessment,
        balanceText = formatRupiah(state.balance),
        ticketBadge = state.dayOfWeekLabel,
        onClose = onEndDay,
        closeTestTag = "end_day_close_x",
        maxWidth = 900.dp,
        maxHeightFraction = 0.92f,
        dismissOnOutsideClick = false
    ) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT COLUMN: List of services completed today
            Surface(
                color = Color(0xFF12274B),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.32f).fillMaxHeight().border(1.2.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Aktivitas Hari Ini", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    HorizontalDivider(color = Color(0xFF284775))
                    if (todayTx.isEmpty()) {
                        Text("Belum ada pemasukan hari ini.", fontSize = 11.sp, color = Color(0xFF9EC3F2))
                    } else {
                        todayTx.forEach { tx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF18335E))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tx.customerName, fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                                Text("+${formatRupiah(tx.amount)}", fontSize = 9.sp, color = Color(0xFF4ADE80), fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        color = Color(0xFF3F1D2B),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            "Pelanggan pergi marah: ${state.angryWalkOutsCount}",
                            fontSize = 10.sp,
                            color = Color(0xFFFCA5A5),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // CENTER COLUMN: Dark Slate Digital Receipt with Shimmering N Emblem + Red LUNAS Stamp + Barcode
            Surface(
                color = Color(0xFF0E1F3D),
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.weight(0.36f).fillMaxHeight().border(1.5.dp, NayrexCyanBright.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                        NayrexShimmerEmblem(size = 42.dp)
                        Text("NAYREX NETWORK", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Text("STRUK HARIAN • HARI ${summary.day}", fontSize = 9.sp, color = Color(0xFF9EC3F2), fontWeight = FontWeight.Bold)
                        HorizontalDivider(color = Color(0xFF284775))
                        EodReceiptLine("Pendapatan Servis", formatRupiah(summary.serviceRevenue), Color(0xFF4ADE80))
                        EodReceiptLine("Langganan & Kasir", formatRupiah(summary.subscriptionRevenue), Color(0xFF4ADE80))
                        EodReceiptLine("Belanja Stok", "-${formatRupiah(summary.stockExpense)}", Color(0xFFF87171))
                        EodReceiptLine("Gaji & Operasional", "-${formatRupiah(summary.staffAndPayrollExpense + summary.billsAndTaxExpense)}", Color(0xFFF87171))
                        if (summary.overtimeCost > 0L) {
                            EodReceiptLine("Upah Lembur", "-${formatRupiah(summary.overtimeCost)}", Color(0xFFF87171))
                        }
                        HorizontalDivider(color = Color(0xFF284775))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(if (isProfit) "LABA BERSIH" else "RUGI BERSIH", fontSize = 10.sp, color = Color(0xFF9EC3F2), fontWeight = FontWeight.ExtraBold)
                                Text(
                                    if (isProfit) "+${formatRupiah(netProfit)}" else "-${formatRupiah(kotlin.math.abs(netProfit))}",
                                    fontSize = 14.sp,
                                    color = if (isProfit) Color(0xFF4ADE80) else Color(0xFFF87171),
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .rotate(-9f)
                                    .border(2.dp, Color(0xFFEF4444), RoundedCornerShape(6.dp))
                                    .background(Color(0x28EF4444), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(if (isProfit) "LUNAS" else "DEFISIT", color = Color(0xFFF87171), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ReceiptBarcode(seed = summary.day * 37 + summary.jobsCompleted * 13)
                        Text("No. NRX-00${summary.day}", fontSize = 9.sp, color = Color(0xFF9EC3F2))
                    }
                }
            }

            // RIGHT COLUMN: Stats, Stars, Reputation, Level & CTAs
            Column(
                modifier = Modifier.weight(0.32f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        EodLightTile("Selesai", "${summary.jobsCompleted}", NayrexCyanBright, Modifier.weight(1f))
                        EodLightTile("Tunda", "${summary.jobsPending}", Color(0xFFFBBF24), Modifier.weight(1f))
                        EodLightTile("Nilai S", "${summary.perfectJobsToday}", Color(0xFF4ADE80), Modifier.weight(1f))
                    }

                    Surface(
                        color = Color(0xFF12274B),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Rating Pelanggan ($ratingText)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                for (s in 1..5) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = if (s <= litStars) NayrexStarAmber else Color(0xFF33476A), modifier = Modifier.size(16.dp))
                                }
                            }
                            Text("Reputasi: ${state.reputationTierLabel} (${state.reputation}%)", fontSize = 10.sp, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        color = Color(0xFF12274B),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Level ${state.companyLevelRank}", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                Text("+${summary.xpGainedToday} XP", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4ADE80))
                            }
                            LinearProgressIndicator(
                                progress = { xpFrac },
                                color = NayrexCtaGoldMid,
                                trackColor = Color(0xFF233C66),
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onOpenBukuKas,
                            modifier = Modifier.weight(1f).testTag("eod_bukukas_button"),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) { Text("Buku Kas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp) }

                        if (!state.overtimeActive && state.minuteOfDay < 21 * 60) {
                            OutlinedButton(
                                onClick = onOvertime,
                                modifier = Modifier.weight(1f).testTag("overtime_button"),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                            ) { Text("Lembur", color = NayrexCtaGoldTop, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        }
                    }
                    NayrexGoldButton(
                        text = "Lanjut Hari ${summary.day + 1}",
                        leadingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                        testTag = "end_day_button",
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        onClick = onEndDay
                    )
                }
            }
        }
    }
}

@Composable
private fun EodReceiptLine(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 10.sp, color = Color(0xFFCBD5E1))
        Text(value, fontSize = 10.sp, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EodLightTile(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(
        color = Color(0xFF12274B),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.2.dp, color.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 16.sp, color = color, fontWeight = FontWeight.ExtraBold)
            Text(label, fontSize = 9.sp, color = Color(0xFF9EC3F2), fontWeight = FontWeight.Bold)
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
