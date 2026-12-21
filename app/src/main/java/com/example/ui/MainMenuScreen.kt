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
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "glow_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF102A56), Color(0xFF07142B), Color(0xFF030A18))
                )
            )
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NayrexShimmerEmblem(size = 128.dp, showGlowRing = true)

            Box(
                modifier = Modifier
                    .width(300.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF102341))
                    .border(1.dp, NayrexCyanBright.copy(alpha = glowAlpha * 0.7f), RoundedCornerShape(6.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0.06f, 1f))
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.horizontalGradient(listOf(NayrexBlue, NayrexCyanBright, Color(0xFFE0F2FE))))
                )
            }

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Menyiapkan kantor 3D, aset, dan simulasi jaringan...",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF93C5FD)
            )
        }

        Text(
            text = "${Build.MODEL} • Android ${Build.VERSION.RELEASE} • OpenGL ES 2.0",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF64748B),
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
    currentDay: Int = 1,
    currentBalance: Long = 10_000_000L,
    currentReputation: Int = 55,
    currentLevel: Int = 1,
    upcomingEventTitle: String = "Promo Paket Internet",
    upcomingEventSubtitle: String = "Hari ke-2 s/d 4",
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
    val releasePrefs = remember(context) { context.getSharedPreferences(PREF_UPDATE_LOG, android.content.Context.MODE_PRIVATE) }
    var showUpdateLog by remember {
        mutableStateOf(releasePrefs.getString(KEY_LAST_SEEN_VERSION, "") != NAYREX_APP_VERSION)
    }
    var signInError by remember { mutableStateOf<String?>(null) }

    val latestLocal = remember(localSaves) { localSaves.firstOrNull() }
    val displayDay = latestLocal?.day ?: currentDay
    val displayBal = latestLocal?.balance ?: currentBalance
    val displayLevel = latestLocal?.officeLevel ?: currentLevel

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xDD061329),
                        Color(0x960A1E3D),
                        Color(0x280B1D3A)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
        // LEFT COLUMN: Official Shimmering Title Lockup + Gold Lanjutkan + White Pill Menu Stack
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .widthIn(min = 250.dp, max = 328.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            NayrexPremiumTitleLockup(modifier = Modifier.padding(top = 2.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                if (hasLocalSave) {
                    val sub = "Hari $displayDay • ${formatRupiah(displayBal)} • Level $displayLevel"
                    NayrexGoldButton(
                        text = "Lanjutkan",
                        subtitle = sub,
                        leadingIcon = Icons.Default.PlayArrow,
                        testTag = "menu_continue_button",
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        onClick = onContinueLocal
                    )
                } else {
                    NayrexGoldButton(
                        text = "Mulai Baru",
                        subtitle = "Bangun bisnis Nayrex Network",
                        leadingIcon = Icons.Default.PlayArrow,
                        testTag = "menu_new_game_button",
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        onClick = { showNewGameSlots = true }
                    )
                }

                if (hasLocalSave) {
                    WhitePillMenuButton(
                        title = "Mulai Baru",
                        icon = Icons.Default.Storefront,
                        trailingIcon = Icons.Default.Star,
                        testTag = "menu_new_game_button",
                        onClick = { showNewGameSlots = true }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    WhitePillMenuButton(
                        title = "Muat",
                        icon = Icons.Default.Save,
                        testTag = "menu_cloud_button",
                        modifier = Modifier.weight(1f),
                        onClick = { showSavesDialog = true }
                    )
                    WhitePillMenuButton(
                        title = "Tutorial",
                        icon = Icons.Default.School,
                        testTag = "menu_tutorial_button",
                        modifier = Modifier.weight(1f),
                        onClick = onReplayTutorial
                    )
                }

                WhitePillMenuButton(
                    title = "Cara Bermain",
                    icon = Icons.Default.EmojiEvents,
                    trailingIcon = Icons.Default.Info,
                    testTag = "menu_howto_button",
                    onClick = { showHowToPlay = true }
                )
                WhitePillMenuButton(
                    title = "Pengaturan",
                    icon = Icons.Default.Settings,
                    trailingIcon = Icons.Default.Tune,
                    testTag = "menu_settings_button",
                    onClick = { showSettings = true }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    WhitePillMenuButton(
                        title = "Kredit",
                        icon = Icons.Default.CreditCard,
                        trailingIcon = Icons.Default.Favorite,
                        testTag = "menu_credits_button",
                        modifier = Modifier.weight(1f),
                        onClick = { showCredits = true }
                    )
                    WhitePillMenuButton(
                        title = "Keluar",
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        testTag = "menu_exit_button",
                        modifier = Modifier.weight(1f),
                        onClick = { context.findActivity()?.finish() }
                    )
                }
            }

            Text(
                text = "v$NAYREX_APP_VERSION",
                color = Color(0xFF93C5FD),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // TOP-RIGHT STACK: Translucent Navy Stat Chips matching mockup + Account Pill
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .widthIn(min = 185.dp, max = 235.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.End
        ) {
            MenuStatChip(Icons.Default.CalendarToday, NayrexCyanBright, "Hari Ini", "$displayDay")
            MenuStatChip(Icons.Default.MonetizationOn, NayrexStarAmber, "Saldo", formatRupiah(displayBal))
            MenuStatChip(Icons.Default.Star, NayrexStarAmber, "Reputasi", "$currentReputation%")
            MenuStatChip(Icons.Default.BarChart, Color.White, "Level", "$displayLevel")

            if (isGuestLocalMode) {
                Surface(
                    color = Color(0xD80A1931),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NayrexAmber.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .clickable { showLocalWarningDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = NayrexAmber, modifier = Modifier.size(14.dp))
                        Text("Mode Lokal (Info)", color = Color(0xFFFDE68A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                GoogleSignInButton(
                    onAuthSuccess = { signInError = null },
                    onAuthError = { msg -> signInError = msg },
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                )
                signInError?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelSmall, color = NayrexCrimson)
                }
            } else {
                val email = Firebase.auth.currentUser?.email ?: "Akun Google"
                Surface(
                    color = Color(0xD80A1931),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NayrexEmerald.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = NayrexEmerald, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(email, color = Color.White, fontSize = 10.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = { signOut(credentialManager, scope) },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Text("Keluar", color = NayrexCyanBright, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        // BOTTOM-RIGHT: Frosty "Event Mendatang!" Card + Brand Tagline Footer
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .widthIn(min = 240.dp, max = 300.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Surface(
                color = Color(0xEBF2F7FF),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, Brush.horizontalGradient(listOf(NayrexCtaGoldMid, NayrexCyanBright)), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = NayrexCtaGoldMid, modifier = Modifier.size(16.dp))
                            Text("Event Mendatang!", color = NayrexDeepNavy, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Text(upcomingEventTitle, color = NayrexOsInk, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(upcomingEventSubtitle, color = NayrexOsInkMuted, fontSize = 10.sp, maxLines = 1)
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.verticalGradient(listOf(NayrexHeaderBlueStart, NayrexBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }

            Surface(
                color = Color(0xE80C1F3E),
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .border(1.5.dp, Brush.horizontalGradient(listOf(NayrexCtaGoldMid, NayrexCyanBright)), RoundedCornerShape(12.dp))
                    .clickable { showUpdateLog = true }
                    .testTag("menu_update_log_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = "Update Log", tint = NayrexCtaGoldTop, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Update Log", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Catatan Rilis v$NAYREX_APP_VERSION", color = Color(0xFF93C5FD), fontSize = 10.sp)
                    }
                    Surface(color = NayrexCtaGoldMid, shape = RoundedCornerShape(6.dp)) {
                        Text("BARU", color = NayrexCtaGoldInk, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }

            Text(
                text = "Nayrex Network — Maju Bersama, Terhubung Selamanya",
                color = Color(0xFFDBEAFE),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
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

    if (showUpdateLog) {
        UpdateLogModal(
            onDismiss = {
                releasePrefs.edit().putString(KEY_LAST_SEEN_VERSION, NAYREX_APP_VERSION).apply()
                showUpdateLog = false
            }
        )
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
private fun WhitePillMenuButton(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xEE142D57), Color(0xF50B1C38))))
            .border(1.5.dp, NayrexCyanBright.copy(alpha = 0.65f), shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(19.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (trailingIcon != null) {
            Icon(trailingIcon, contentDescription = null, tint = Color(0xFF9EC3F2), modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun MenuStatChip(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xD80A1D3B))
            .border(1.dp, Color(0x664DA3FF), RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        Column {
            Text(label, color = Color(0xFFBFDBFE), fontSize = 9.sp, fontWeight = FontWeight.Medium)
            Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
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
