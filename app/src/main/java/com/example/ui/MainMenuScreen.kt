package com.example.ui

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.CloudSaveSlot
import com.example.data.LocalSaveSlot
import com.example.data.UserSettings
import com.example.firebase.GoogleSignInButton
import com.example.firebase.findActivity
import com.example.firebase.signOut
import com.example.model.formatRupiah
import com.example.ui.theme.*
import com.example.viewmodel.CloudUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun StartupLoadingScreen(
    progress: Float,
    message: String
) {
    val infinite = rememberInfiniteTransition(label = "loading_pulse")
    val ringAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "ring_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B111C))
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF152033))
                    .border(3.dp, NayrexCyanBright.copy(alpha = ringAlpha), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nayrex_logo_transparent),
                    contentDescription = "Logo Nayrex Network",
                    modifier = Modifier.size(86.dp),
                    contentScale = ContentScale.Fit
                )
            }

            Text(
                text = "NAYREX NETWORK",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.8.sp
            )

            Box(
                modifier = Modifier
                    .width(280.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF1E2B42))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0.05f, 1f))
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(NayrexCyanBright, NayrexBlue, NayrexEmerald)))
                )
            }

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = NayrexTextSecondary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Sebentar ya. Saat pertama dibuka sedang menyiapkan aset & ruang 3D.",
                style = MaterialTheme.typography.labelSmall,
                color = NayrexTextMuted
            )
        }

        Text(
            text = "${Build.MODEL} • Android ${Build.VERSION.RELEASE} • OpenGL ES 2.0",
            style = MaterialTheme.typography.labelSmall,
            color = NayrexTextMuted.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

@Composable
fun MainMenuScreen(
    isGuestLocalMode: Boolean,
    hasLocalSave: Boolean,
    localSaves: List<LocalSaveSlot>,
    cloudSaves: CloudUiState,
    settings: UserSettings,
    onNewGame: (slotId: String, difficultyLabel: String, startTutorial: Boolean) -> Unit,
    onContinueLocal: () -> Unit,
    onReplayTutorial: () -> Unit,
    onLoadLocalSlot: (LocalSaveSlot) -> Unit,
    onDeleteLocalSlot: (String) -> Unit,
    onLoadCloud: (CloudSaveSlot) -> Unit,
    onDeleteCloud: (String) -> Unit,
    onUpdateSettings: (UserSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showNewGameSlots by remember { mutableStateOf(false) }
    var showSavesDialog by remember { mutableStateOf(false) }
    var showHowToPlay by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    var showLocalWarningDialog by remember { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }

    val latestLocal = remember(localSaves) { localSaves.firstOrNull() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xE4141A24),
                        Color(0x88141A24),
                        Color(0x18141A24)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        // LEFT COLUMN: Emblem, Ribbon & Menu Buttons
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .widthIn(min = 250.dp, max = 340.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Image(
                    painter = painterResource(id = R.drawable.nayrex_logo_transparent),
                    contentDescription = "Logo Nayrex Network Simulator",
                    modifier = Modifier
                        .height(74.dp)
                        .fillMaxWidth(0.92f),
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = NayrexCyanBright,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "ISP & NETWORK SIMULATOR",
                        style = MaterialTheme.typography.labelLarge,
                        color = NayrexOnAccent,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasLocalSave) {
                    val sub = latestLocal?.let {
                        "Hari ${it.day} • ${formatRupiah(it.balance)} • ${it.activeCustomers} Plg"
                    } ?: "Lanjutkan progres terakhir"
                    IspMenuButton(
                        title = "Lanjutkan Operasi",
                        subtitle = sub,
                        icon = Icons.Default.PlayArrow,
                        highlighted = true,
                        testTag = "menu_continue_button",
                        onClick = onContinueLocal
                    )
                }
                IspMenuButton(
                    title = "Perusahaan Baru",
                    icon = Icons.Default.AddBusiness,
                    highlighted = !hasLocalSave,
                    testTag = "menu_new_game_button",
                    onClick = { showNewGameSlots = true }
                )
                IspMenuButton(
                    title = "Muat Permainan",
                    icon = Icons.Default.Save,
                    testTag = "menu_cloud_button",
                    onClick = { showSavesDialog = true }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IspMenuButton(
                        title = "Tutorial",
                        icon = Icons.Default.School,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_tutorial_button",
                        onClick = onReplayTutorial
                    )
                    IspMenuButton(
                        title = "Cara Main",
                        icon = Icons.Default.HelpOutline,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_howto_button",
                        onClick = { showHowToPlay = true }
                    )
                }
                IspMenuButton(
                    title = "Pengaturan",
                    icon = Icons.Default.Settings,
                    testTag = "menu_settings_button",
                    onClick = { showSettings = true }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IspMenuButton(
                        title = "Kredit",
                        icon = Icons.Default.Badge,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_credits_button",
                        onClick = { showCredits = true }
                    )
                    IspMenuButton(
                        title = "Keluar",
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_exit_button",
                        onClick = { context.findActivity()?.finish() }
                    )
                }
            }
        }

        // TOP-RIGHT STACK: Developer + Local Storage & Google Backup
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .widthIn(min = 240.dp, max = 310.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            SlateBadgeCard(
                icon = Icons.Default.Hub,
                iconTint = NayrexCyanBright,
                overline = "DEVELOPER • PERUSAHAAN",
                title = "DerreX • Nayrex Network"
            )

            if (isGuestLocalMode) {
                SlateBadgeCard(
                    icon = Icons.Default.Storage,
                    iconTint = NayrexAmber,
                    overline = "TANPA LOGIN • LOCAL STORAGE",
                    title = "Data hilang bila game dihapus",
                    onClick = { showLocalWarningDialog = true }
                )
                GoogleSignInButton(
                    onAuthSuccess = { signInError = null },
                    onAuthError = { msg -> signInError = msg },
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                )
                signInError?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelSmall, color = NayrexCrimson)
                }
            } else {
                val email = Firebase.auth.currentUser?.email ?: "Akun Google"
                SlateBadgeCard(
                    icon = Icons.Default.CloudDone,
                    iconTint = NayrexEmerald,
                    overline = "TERSIMPAN CLOUD GOOGLE",
                    title = email,
                    trailingAction = {
                        TextButton(
                            onClick = { signOut(credentialManager, scope) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Text("Keluar", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                )
            }
        }

        // BOTTOM-RIGHT: ISP Network Tips Card + Version Footer
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .widthIn(min = 250.dp, max = 330.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xEB141D2E))
                    .border(1.dp, NayrexCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = NayrexCyanBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "TIPS JARINGAN ISP",
                        style = MaterialTheme.typography.labelLarge,
                        color = NayrexCyanBright,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isGuestLocalMode) {
                        "Pemain baru disarankan ikut Tutorial 8 langkah! Save otomatis ke Local Storage — hapus game akan menghapus save."
                    } else {
                        "Tap objek kantor 2.5D agar Derrex berjalan otomatis, lalu gunakan Upgrade NOC untuk pratinjau 3D."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = NayrexTextPrimary
                )
            }

            Text(
                text = "Nayrex Network Simulator • v2.0 • Developer: DerreX",
                style = MaterialTheme.typography.labelSmall,
                color = NayrexTextMuted
            )
        }
    }

    if (showNewGameSlots) {
        NewGameSlotPickerDialog(
            localSaves = localSaves,
            onStartSlot = { slotId, diff, tut ->
                showNewGameSlots = false
                onNewGame(slotId, diff, tut)
            },
            onDismiss = { showNewGameSlots = false }
        )
    }

    if (showSavesDialog) {
        SaveSlotsDialog(
            isGuestLocalMode = isGuestLocalMode,
            localSaves = localSaves,
            cloudSaves = cloudSaves,
            onLoadLocal = {
                showSavesDialog = false
                onLoadLocalSlot(it)
            },
            onDeleteLocal = onDeleteLocalSlot,
            onLoadCloud = {
                showSavesDialog = false
                onLoadCloud(it)
            },
            onDeleteCloud = onDeleteCloud,
            onDismiss = { showSavesDialog = false }
        )
    }

    if (showHowToPlay) {
        HowToPlayModal(
            isGuestLocalMode = isGuestLocalMode,
            onClose = { showHowToPlay = false }
        )
    }

    if (showSettings) {
        SettingsDialog(
            isGuestLocalMode = isGuestLocalMode,
            settings = settings,
            onSave = { updated ->
                onUpdateSettings(updated)
                showSettings = false
            },
            onDismiss = { showSettings = false }
        )
    }

    if (showLocalWarningDialog) {
        PaperBoardModal(
            title = "INFO PENYIMPANAN LOKAL",
            subtitle = "Mode Tanpa Login (Local Storage)",
            onClose = { showLocalWarningDialog = false },
            maxWidth = 560.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Anda bermain di Mode Tanpa Login. Seluruh progres perusahaan Nayrex Network disimpan langsung di memori lokal perangkat (Local Storage).",
                    style = MaterialTheme.typography.bodyLarge,
                    color = NayrexTextPrimary
                )
                Surface(
                    color = Color(0xFF2D151B),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, NayrexCrimson.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        "PERINGATAN: Bila game dihapus (uninstall) atau data aplikasi dibersihkan, seluruh save lokal akan hilang permanen. Login Google opsional kapan saja di Menu Utama untuk mencadangkan save ke Cloud.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFCA5A5),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Button(
                    onClick = { showLocalWarningDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Mengerti", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showCredits) {
        PaperBoardModal(
            title = "KREDIT DEVELOPER",
            subtitle = "Nayrex Network Simulator",
            onClose = { showCredits = false },
            maxWidth = 540.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = NayrexNavySurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Developer: DerreX", style = MaterialTheme.typography.titleMedium, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                        Text("Perusahaan Simulasi: Nayrex Network (ISP & WiFi)", color = NayrexTextPrimary)
                        Text("Karakter Utama: Derrex (Founder & Lead Technician)", color = NayrexTextSecondary)
                        Text("Perangkat Virtual: Smartphone Rexme & Desktop Nayrex OS", color = NayrexTextSecondary)
                        Text("Engine Grafis: OpenGL ES 2.0 Textured 2.5D & 3D Turntable", color = NayrexTextSecondary)
                        Text("Bahasa & Platform: Indonesia • Android Landscape", color = NayrexTextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun NewGameSlotPickerDialog(
    localSaves: List<LocalSaveSlot>,
    onStartSlot: (slotId: String, difficultyLabel: String, startTutorial: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val slotIds = listOf("slot_1" to "Slot 1", "slot_2" to "Slot 2", "slot_3" to "Slot 3")
    var selectedDifficulty by remember { mutableStateOf("Normal") }
    var startTutorial by remember { mutableStateOf(true) }
    var confirmOverwriteSlot by remember { mutableStateOf<Pair<String, LocalSaveSlot>?>(null) }

    PaperBoardModal(
        title = "MULAI DI SLOT MANA?",
        subtitle = "Pilih slot penyimpanan perusahaan baru (Data lama tidak tercampur)",
        onClose = onDismiss,
        maxWidth = 680.dp
    ) {
        // Difficulty & Tutorial Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Kesulitan:", style = MaterialTheme.typography.labelLarge, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                listOf("Santai", "Normal", "Sulit").forEach { diff ->
                    val active = selectedDifficulty == diff
                    Surface(
                        color = if (active) NayrexCyanBright else NayrexNavySurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .border(1.dp, if (active) NayrexCyanBright else NayrexPanelBorder, RoundedCornerShape(8.dp))
                            .clickable { selectedDifficulty = diff }
                    ) {
                        Text(
                            diff,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) NayrexOnAccent else NayrexTextSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tutorial Awal", style = MaterialTheme.typography.labelLarge, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                Switch(checked = startTutorial, onCheckedChange = { startTutorial = it })
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            slotIds.forEach { (id, title) ->
                val existing = localSaves.firstOrNull { it.id == id }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NayrexNavySurface)
                        .border(1.5.dp, if (existing != null) NayrexCyan.copy(alpha = 0.65f) else NayrexPanelBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            if (existing != null) {
                                confirmOverwriteSlot = id to existing
                            } else {
                                onStartSlot(id, selectedDifficulty, startTutorial)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("new_game_$id"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (existing != null) NayrexCyanBright.copy(alpha = 0.2f) else NayrexEmerald.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (existing != null) Icons.Default.SaveAs else Icons.Default.AddCircleOutline,
                            contentDescription = title,
                            tint = if (existing != null) NayrexCyanBright else NayrexEmerald
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = NayrexTextPrimary, fontWeight = FontWeight.ExtraBold)
                        if (existing != null) {
                            Text(
                                "Terisi • Hari ${existing.day} • ${formatRupiah(existing.balance)} • ${existing.difficultyLabel} • Lv.${existing.officeLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexCyanBright,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                "Kosong — Mulai baru dengan modal ${if (selectedDifficulty == "Santai") "Rp 15 Jt" else if (selectedDifficulty == "Sulit") "Rp 6,5 Jt" else "Rp 10 Jt"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexTextMuted
                            )
                        }
                    }
                    Surface(
                        color = if (existing != null) NayrexCrimson else NayrexEmerald,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (existing != null) "Timpa Slot" else "Pilih Slot",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (confirmOverwriteSlot != null) {
            val (slotId, prev) = confirmOverwriteSlot!!
            AlertDialog(
                onDismissRequest = { confirmOverwriteSlot = null },
                containerColor = NayrexSlateChrome,
                title = { Text("Timpa Data Lama?", color = NayrexTextPrimary, fontWeight = FontWeight.ExtraBold) },
                text = {
                    Text(
                        "Slot ini sudah berisi progres Hari ${prev.day} (${formatRupiah(prev.balance)}). Yakin hapus dan mulai perusahaan baru?",
                        color = NayrexTextSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            confirmOverwriteSlot = null
                            onStartSlot(slotId, selectedDifficulty, startTutorial)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NayrexCrimson, contentColor = Color.White)
                    ) { Text("Ya, Timpa Slot") }
                },
                dismissButton = {
                    OutlinedButton(onClick = { confirmOverwriteSlot = null }) { Text("Batal", color = NayrexTextSecondary) }
                }
            )
        }
    }
}

@Composable
private fun IspMenuButton(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    highlighted: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = if (highlighted) {
        Brush.horizontalGradient(listOf(NayrexCyan, NayrexBlue))
    } else {
        Brush.horizontalGradient(listOf(Color(0xEB151E30), Color(0xD81D2940)))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(
                1.dp,
                if (highlighted) NayrexCyanBright else Color(0xFF33476A),
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(if (subtitle != null) 52.dp else 42.dp)
                .background(if (highlighted) NayrexCyanBright else NayrexBlue)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = if (subtitle != null) 7.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (highlighted) Color.White else NayrexTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (highlighted) Color(0xFFE0F2FE) else NayrexTextMuted,
                        maxLines = 1
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (highlighted) Color.White.copy(alpha = 0.2f) else NayrexCyan.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (highlighted) Color.White else NayrexCyanBright,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun SlateBadgeCard(
    icon: ImageVector,
    iconTint: Color,
    overline: String? = null,
    title: String,
    onClick: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(NayrexSlateChrome.copy(alpha = 0.92f))
            .border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (!overline.isNullOrBlank()) {
                Text(overline, style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted)
            }
            Text(title, style = MaterialTheme.typography.bodyMedium, color = NayrexTextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        trailingAction?.invoke()
    }
}

@Composable
private fun SaveSlotsDialog(
    isGuestLocalMode: Boolean,
    localSaves: List<LocalSaveSlot>,
    cloudSaves: CloudUiState,
    onLoadLocal: (LocalSaveSlot) -> Unit,
    onDeleteLocal: (String) -> Unit,
    onLoadCloud: (CloudSaveSlot) -> Unit,
    onDeleteCloud: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    PaperBoardModal(
        title = "MUAT & KELOLA SLOT DATA",
        subtitle = "Pilih progres dari Local Storage atau Cloud Google",
        onClose = onDismiss,
        maxWidth = 700.dp
    ) {
        Surface(
            color = Color(0xFF162740),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, NayrexCyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
        ) {
            Text(
                text = "Info Local Storage: Data lokal tersimpan di perangkat ini. Bila game dihapus (uninstall), semua save lokal ikut terhapus.",
                style = MaterialTheme.typography.labelSmall,
                color = NayrexCyanBright,
                modifier = Modifier.padding(10.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { selectedTab = 0 },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedTab == 0) NayrexCyanBright else NayrexNavySurface,
                    contentColor = if (selectedTab == 0) NayrexOnAccent else NayrexTextSecondary
                )
            ) { Text("Local Storage (${localSaves.size})", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { selectedTab = 1 },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedTab == 1) NayrexCyanBright else NayrexNavySurface,
                    contentColor = if (selectedTab == 1) NayrexOnAccent else NayrexTextSecondary
                )
            ) { Text("Cloud (Google)", fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (selectedTab == 0) {
                if (localSaves.isEmpty()) {
                    Text(
                        "Belum ada save lokal. Pilih Perusahaan Baru atau tekan Simpan di dalam game.",
                        color = NayrexTextMuted,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(localSaves, key = { it.id }) { slot ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NayrexNavySurface)
                                    .border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                                    .clickable { onLoadLocal(slot) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${slot.slotName} • ${slot.difficultyLabel}", color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Hari ${slot.day} • ${formatRupiah(slot.balance)} • ${slot.activeCustomers} Plg • Kantor Lv.${slot.officeLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NayrexCyanBright
                                    )
                                }
                                IconButton(onClick = { onDeleteLocal(slot.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus Save Lokal", tint = NayrexCrimson)
                                }
                            }
                        }
                    }
                }
            } else {
                if (isGuestLocalMode) {
                    Column(
                        modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.85f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Mode Tanpa Login aktif. Masuk dengan Google bila ingin mencadangkan save ke Cloud.",
                            color = NayrexTextPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        GoogleSignInButton(
                            onAuthSuccess = {},
                            onAuthError = {},
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    when (cloudSaves) {
                        is CloudUiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = NayrexBlue)
                        is CloudUiState.Error -> Text(cloudSaves.message, color = NayrexCrimson)
                        is CloudUiState.Success -> {
                            if (cloudSaves.slots.isEmpty()) {
                                Text("Belum ada save di Cloud.", color = NayrexInkMuted, modifier = Modifier.align(Alignment.Center))
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(cloudSaves.slots, key = { it.id }) { slot ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(NayrexCreamCard)
                                                .border(1.dp, NayrexCreamBorder, RoundedCornerShape(10.dp))
                                                .clickable { onLoadCloud(slot) }
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(slot.slotName, color = NayrexInkDark, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "Hari ${slot.day} • ${formatRupiah(slot.balance)} • ${slot.activeCustomers} Pelanggan",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NayrexBlue
                                                )
                                            }
                                            IconButton(onClick = { onDeleteCloud(slot.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = NayrexCrimson)
                                            }
                                        }
                                    }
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
fun SettingsDialog(
    isGuestLocalMode: Boolean = false,
    settings: UserSettings,
    onSave: (UserSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var voiceVol by remember(settings) { mutableFloatStateOf(settings.voiceVolume) }
    var sfxVol by remember(settings) { mutableFloatStateOf(settings.sfxVolume) }
    var musicVol by remember(settings) { mutableFloatStateOf(settings.musicVolume) }
    var ambienceVol by remember(settings) { mutableFloatStateOf(settings.ambienceVolume) }
    var graphics by remember(settings) { mutableIntStateOf(settings.graphicsQuality) }
    var targetFps by remember(settings) { mutableIntStateOf(settings.targetFps) }
    var haptics by remember(settings) { mutableStateOf(settings.hapticsEnabled) }
    var showHints by remember(settings) { mutableStateOf(settings.showTutorialHints) }
    var language by remember(settings) { mutableStateOf(settings.language) }

    PaperBoardModal(
        title = "PENGATURAN",
        subtitle = "Audio, Kualitas Grafis 3D, FPS, Bahasa & Preferensi Tutorial",
        onClose = onDismiss,
        maxWidth = 740.dp
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Column 1: Audio Sliders
            Surface(
                color = NayrexNavySurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Volume Musik Latar (${(musicVol * 100).toInt()}%)", color = NayrexTextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Slider(value = musicVol, onValueChange = { musicVol = it })

                    Text("Volume Voice Acting (${(voiceVol * 100).toInt()}%)", color = NayrexTextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Slider(value = voiceVol, onValueChange = { voiceVol = it })

                    Text("Volume Efek Suara (${(sfxVol * 100).toInt()}%)", color = NayrexTextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Slider(value = sfxVol, onValueChange = { sfxVol = it })

                    Text("Volume Ambience & Hujan (${(ambienceVol * 100).toInt()}%)", color = NayrexTextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Slider(value = ambienceVol, onValueChange = { ambienceVol = it })

                    if (isGuestLocalMode) {
                        Text(
                            "Local Storage aktif (Progres hilang bila game dihapus).",
                            style = MaterialTheme.typography.labelSmall,
                            color = NayrexCrimson
                        )
                    }
                }
            }

            // Column 2: Graphics, FPS, Language, Toggles
            Surface(
                color = NayrexNavySurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kualitas Grafis 3D", color = NayrexTextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Low", "Med", "High", "Ultra").forEachIndexed { idx, label ->
                            Button(
                                onClick = { graphics = idx },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (graphics == idx) NayrexCyanBright else NayrexNavyElevated,
                                    contentColor = if (graphics == idx) NayrexOnAccent else NayrexTextSecondary
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) { Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Target FPS", color = NayrexTextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(60, 30).forEach { fps ->
                                    Button(
                                        onClick = { targetFps = fps },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (targetFps == fps) NayrexCyanBright else NayrexNavyElevated,
                                            contentColor = if (targetFps == fps) NayrexOnAccent else NayrexTextSecondary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("$fps FPS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bahasa", color = NayrexTextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("id" to "ID", "en" to "EN").forEach { (code, lbl) ->
                                    Button(
                                        onClick = { language = code },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (language == code) NayrexCyanBright else NayrexNavyElevated,
                                            contentColor = if (language == code) NayrexOnAccent else NayrexTextSecondary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text(lbl, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Getar Haptik & Feedback", color = NayrexTextPrimary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Switch(checked = haptics, onCheckedChange = { haptics = it })
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Petunjuk Tutorial Pemula", color = NayrexTextPrimary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Switch(checked = showHints, onCheckedChange = { showHints = it })
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = {
                    val def = UserSettings()
                    voiceVol = def.voiceVolume
                    sfxVol = def.sfxVolume
                    musicVol = def.musicVolume
                    ambienceVol = def.ambienceVolume
                    graphics = def.graphicsQuality
                    targetFps = def.targetFps
                    haptics = def.hapticsEnabled
                    showHints = def.showTutorialHints
                    language = def.language
                }
            ) {
                Text("Reset Default", color = NayrexCrimson, fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss) { Text("Batal", color = NayrexTextSecondary) }
                Button(
                    onClick = {
                        onSave(
                            settings.copy(
                                voiceVolume = voiceVol,
                                sfxVolume = sfxVol,
                                musicVolume = musicVol,
                                ambienceVolume = ambienceVol,
                                graphicsQuality = graphics,
                                targetFps = targetFps,
                                hapticsEnabled = haptics,
                                showTutorialHints = showHints,
                                language = language
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent)
                ) { Text("Simpan Pengaturan", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
