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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

private data class GuidePage(
    val title: String,
    val steps: List<String>,
    val tip: String,
    val visualKind: Int
)

@Composable
fun HowToPlayModal(
    isGuestLocalMode: Boolean,
    onClose: () -> Unit
) {
    val pages = remember(isGuestLocalMode) {
        listOf(
            GuidePage(
                title = "Kantor & Kontrol Tap-to-Walk",
                steps = listOf(
                    "Sentuh langsung Meja Komputer, Meja Servis, Konter Kasir, atau Rak Stok di dunia 2.5D.",
                    "Derrex berjalan otomatis menuju objek yang disentuh tanpa memerlukan tombol analog.",
                    "Gunakan tombol dok kanan bawah atau ubah kecepatan waktu (||, 1x, 2x, 3x) di kiri atas."
                ),
                tip = "Ketuk ikon kamera atau CCTV untuk memantau seluruh sudut ruangan kantor 2.5D.",
                visualKind = 0
            ),
            GuidePage(
                title = "Smartphone Rexme",
                steps = listOf(
                    "Buka HP Rexme milik Derrex di dok kanan bawah untuk mengakses 12 aplikasi teknisi.",
                    "Terima panggilan pelanggan masuk, baca pesan chat, dan cek antrean orderan lapangan.",
                    "Pantau kas perusahaan, performa teknisi, kalender event, serta ranking teknisi Derrex."
                ),
                tip = "Rexme tetap dapat dibuka kapan saja saat bekerja di kantor maupun di rumah pelanggan.",
                visualKind = 1
            ),
            GuidePage(
                title = "Minigame Servis 3D",
                steps = listOf(
                    "Setiap pekerjaan memiliki beberapa tahap: rakit router, pasang kabel fiber, hingga SpeedTest.",
                    "Aktifkan Mode Belajar di kartu pratinjau jika ingin berlatih tanpa risiko pengurangan reputasi.",
                    "Jaga jarum kalibrasi antena 3D di zona hijau agar kualitas layanan mendapat Grade S!"
                ),
                tip = "Hasil servis Grade S & A sering diberi bonus tip tunai oleh pelanggan.",
                visualKind = 2
            ),
            GuidePage(
                title = "Nayrex OS Desktop",
                steps = listOf(
                    "Komputer kantor menjalankan sistem Nayrex OS berjendela penuh seperti desktop modern.",
                    "Kelola kapasitas bandwidth OLT, suspend akun menunggak, dan balas komplain pelanggan.",
                    "Gunakan konsultan Nayrex AI untuk audit cepat keuangan, stok, serta strategi ekspansi."
                ),
                tip = "Kamu bisa meminimalkan atau memperbesar jendela aplikasi Nayrex OS lewat taskbar bawah.",
                visualKind = 3
            ),
            GuidePage(
                title = "Stok, Supplier & Kasir",
                steps = listOf(
                    "Pesan Router WiFi, Kabel Fiber, Konektor SC-APC, dan Modem ONT sebelum stok menipis.",
                    "Pilih pengiriman Kilat (langsung tiba) atau Reguler (lebih hemat 8%, tiba keesokan hari).",
                    "Terima pembayaran Tunai/QRIS dan verifikasi transfer bank di Konter Kasir untuk cetak struk."
                ),
                tip = "Selalu periksa Buku Kas untuk memantau arus uang masuk, keluar, dan cicilan harian.",
                visualKind = 4
            ),
            GuidePage(
                title = "Pegawai & Ekspansi NOC",
                steps = listOf(
                    "Rekrut Teknisi Lapangan, Admin Kasir, CS, hingga Manajer Operasional sesuai level kantor.",
                    "Kirim teknisi untuk menangani tiket lapangan secara otomatis sambil kamu mengelola bisnis.",
                    "Buka menu Upgrade NOC untuk melihat pratinjau 3D alat baru, motor/van dinas, & perluasan kantor."
                ),
                tip = "Geser dan putar model 3D di layar Upgrade NOC untuk membandingkan versi lama vs baru.",
                visualKind = 5
            ),
            GuidePage(
                title = "Reputasi, Rank & Penyimpanan",
                steps = listOf(
                    "Selesaikan orderan dengan skor tinggi untuk meningkatkan Reputasi & Technician Rank Derrex.",
                    "Di pukul 17:00 kantor menampilkan Laporan Harian: pilih Pulang Istirahat atau Lembur.",
                    if (isGuestLocalMode) {
                        "Mode Tanpa Login menyimpan progres di Local Storage perangkat (hilang bila game dihapus)."
                    } else {
                        "Progres tersimpan di Local Storage dan dapat disinkronkan ke Google Cloud Save."
                    }
                ),
                tip = "Kamu bisa login Google kapan saja di Menu Utama untuk mencadangkan save ke Cloud.",
                visualKind = 6
            )
        )
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    val page = pages[pageIndex]

    PaperBoardModal(
        title = "CARA BERMAIN",
        subtitle = "Halaman ${pageIndex + 1} / ${pages.size} • Panduan Operasional Nayrex Network",
        onClose = onClose,
        closeTestTag = "close_howto_button",
        maxWidth = 780.dp
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Illustrated Dark Card
            Box(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E1728))
                    .border(1.5.dp, NayrexPanelBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                GuideIllustrationPanel(kind = page.visualKind)
            }

            // Right Numbered Explanation & Pro Tip
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = NayrexTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(NayrexCyanBright)
                        )
                    }

                    page.steps.forEachIndexed { idx, text ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(NayrexCyanBright),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NayrexOnAccent,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NayrexTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Surface(
                    color = Color(0xFF162740),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NayrexCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = NayrexCyanBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = page.tip,
                            style = MaterialTheme.typography.labelSmall,
                            color = NayrexTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Bottom Navigation Row: Sebelumnya • 7 Indicator Dots • Berikutnya / Mengerti
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = { if (pageIndex > 0) pageIndex-- },
                enabled = pageIndex > 0,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = NayrexNavySurface,
                    contentColor = NayrexTextPrimary
                ),
                modifier = Modifier.testTag("howto_prev_button")
            ) {
                Text("Sebelumnya", fontWeight = FontWeight.Bold)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                pages.indices.forEach { idx ->
                    val active = idx == pageIndex
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (active) 22.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) NayrexCyanBright else NayrexPanelBorder)
                            .clickable { pageIndex = idx }
                    )
                }
            }

            Button(
                onClick = {
                    if (pageIndex < pages.lastIndex) pageIndex++ else onClose()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NayrexCyanBright,
                    contentColor = NayrexOnAccent
                ),
                modifier = Modifier.testTag("howto_next_button")
            ) {
                Text(
                    text = if (pageIndex < pages.lastIndex) "Berikutnya" else "Mengerti",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun GuideIllustrationPanel(kind: Int) {
    when (kind) {
        0 -> {
            // Isometric Office Tap-to-Walk Illustration
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IllustrationChip("1", "Komputer OS", Icons.Default.Computer, NayrexCyanBright)
                    IllustrationChip("2", "Meja Servis", Icons.Default.Build, NayrexGold)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF151E2E))
                        .border(1.dp, NayrexCyan.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        // Isometric diamond floor hint
                        val w = size.width
                        val h = size.height
                        val p = Path().apply {
                            moveTo(w * 0.5f, h * 0.08f)
                            lineTo(w * 0.90f, h * 0.5f)
                            lineTo(w * 0.5f, h * 0.92f)
                            lineTo(w * 0.10f, h * 0.5f)
                            close()
                        }
                        drawPath(p, color = Color(0xFF283952))
                        drawPath(p, color = Color(0xFF38BDF8), style = Stroke(2.5f))
                        // Walking path dashed line + Derrex dot
                        drawLine(Color(0xFF38BDF8), Offset(w * 0.34f, h * 0.55f), Offset(w * 0.64f, h * 0.38f), strokeWidth = 4f, cap = StrokeCap.Round)
                        drawCircle(Color(0xFF38BDF8), radius = 10f, center = Offset(w * 0.34f, h * 0.55f))
                        drawCircle(Color(0xFF10B981), radius = 12f, center = Offset(w * 0.64f, h * 0.38f))
                    }
                }
                Text("TAP OBJEK -> DERREX JALAN OTOMATIS", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
            }
        }
        1 -> {
            // Rexme Smartphone Illustration
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .height(175.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0E1626))
                        .border(2.dp, NayrexCyanBright, RoundedCornerShape(18.dp))
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("09:15", fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("REXME 5G", fontSize = 9.sp, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniAppTile(Icons.Default.Call, NayrexEmerald)
                            MiniAppTile(Icons.AutoMirrored.Filled.Chat, NayrexBlue)
                            MiniAppTile(Icons.Default.Work, NayrexCyanBright)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniAppTile(Icons.Default.Groups, NayrexViolet)
                            MiniAppTile(Icons.Default.BarChart, NayrexCyanBright)
                            MiniAppTile(Icons.Default.Receipt, NayrexEmerald)
                        }
                        Spacer(Modifier.weight(1f))
                        Box(modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF1F2D45)))
                    }
                }
                Text("12 APLIKASI TEKNISI REXME", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
            }
        }
        2 -> {
            // Minigame Calibration Bar + Keycaps
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IllustrationChip("1", "Rakit PCB", Icons.Default.Memory, NayrexCyanBright)
                    IllustrationChip("2", "Kabel Fiber", Icons.Default.Cable, NayrexBlue)
                    IllustrationChip("3", "Kalibrasi", Icons.Default.Wifi, NayrexEmerald)
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                    val segW = size.width / 5f
                    val colors = listOf(Color(0xFFDC2626), Color(0xFFF59E0B), Color(0xFF16A34A), Color(0xFFF59E0B), Color(0xFFDC2626))
                    colors.forEachIndexed { idx, c ->
                        drawRoundRect(c, topLeft = Offset(idx * segW + 2f, 4f), size = Size(segW - 4f, 14f), cornerRadius = CornerRadius(4f, 4f))
                    }
                    drawLine(Color.White, Offset(size.width * 0.56f, 0f), Offset(size.width * 0.56f, 24f), strokeWidth = 5f, cap = StrokeCap.Round)
                }
                Text("ZONA HIJAU = GRADE S!", style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright, fontWeight = FontWeight.ExtraBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradeKeyBadge("S", NayrexCyanBright)
                    GradeKeyBadge("A", NayrexEmerald)
                    GradeKeyBadge("B", NayrexBlue)
                    GradeKeyBadge("C", NayrexAmber)
                }
            }
        }
        3 -> {
            // Nayrex OS Desktop Windowed preview
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF172742))
                        .border(1.5.dp, Color(0xFF47699B), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .fillMaxHeight(0.76f)
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0E1D36))
                            .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(NayrexCrimson))
                                Box(Modifier.size(8.dp).clip(CircleShape).background(NayrexCyanBright))
                                Box(Modifier.size(8.dp).clip(CircleShape).background(NayrexEmerald))
                            }
                            Text("OLT Network Control", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            LinearProgressIndicator(progress = { 0.65f }, color = NayrexCyanBright, modifier = Modifier.fillMaxWidth().height(6.dp))
                        }
                    }
                    Row(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(20.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF0E1624)).padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("START", fontSize = 8.sp, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                        Text("NAYREX OS", fontSize = 8.sp, color = Color.White)
                    }
                }
                Text("SISTEM DESKTOP MULTI-JENDELA", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
            }
        }
        4 -> {
            // Inventory & Cashier Ledger preview
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IllustrationChip("R", "Router", Icons.Default.Router, NayrexCyanBright)
                    IllustrationChip("F", "Fiber", Icons.Default.Cable, NayrexEmerald)
                    IllustrationChip("Q", "QRIS", Icons.Default.QrCode2, NayrexBlue)
                }
                Surface(
                    color = Color(0xFF152033),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("BUKU KAS & STRUK RESMI", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.ExtraBold)
                        Text("+ Rp 435.000  (Pemasangan + Tip)", style = MaterialTheme.typography.labelSmall, color = NayrexEmerald, fontWeight = FontWeight.Bold)
                        Text("- Rp 180.000  (Restock Kabel Fiber)", style = MaterialTheme.typography.labelSmall, color = NayrexCrimson, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        5 -> {
            // Employees & 3D Upgrade Turntable preview
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IllustrationChip("1", "Teknisi", Icons.Default.Engineering, NayrexEmerald)
                    IllustrationChip("2", "Preview 3D", Icons.Default.ViewInAr, NayrexCyanBright)
                    IllustrationChip("3", "Armada", Icons.Default.DirectionsCar, NayrexBlue)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF151E2E))
                        .border(1.dp, NayrexCyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Rotate90DegreesCcw, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(28.dp))
                        Text("Putar 360° • Zoom • Lama vs Baru", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }
        else -> {
            // Rank & Save Storage preview
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IllustrationChip("XP", "Expert", Icons.Default.EmojiEvents, NayrexCyanBright)
                    IllustrationChip("DB", "Local Save", Icons.Default.Storage, NayrexEmerald)
                }
                Surface(color = Color(0xFF151E2E), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().border(1.dp, NayrexEmerald.copy(alpha = 0.5f), RoundedCornerShape(10.dp))) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Beginner -> Expert Technician", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(progress = { 0.78f }, color = NayrexEmerald, modifier = Modifier.fillMaxWidth().height(6.dp))
                        Text("Autosave Lokal + Opsional Google Cloud", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun IllustrationChip(badge: String, label: String, icon: ImageVector, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1E2D45))
                    .border(1.5.dp, accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            }
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(NayrexCyanBright),
                contentAlignment = Alignment.Center
            ) {
                Text(badge, fontSize = 9.sp, color = NayrexOnAccent, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun MiniAppTile(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun GradeKeyBadge(grade: String, color: Color) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(grade, style = MaterialTheme.typography.titleMedium, color = NayrexOnAccent, fontWeight = FontWeight.ExtraBold)
    }
}
