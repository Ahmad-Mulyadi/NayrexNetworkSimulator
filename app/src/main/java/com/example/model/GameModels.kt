package com.example.model

import androidx.annotation.Keep

enum class GameSceneMode {
    MAIN_MENU,
    OFFICE_25D,
    FIELD_3D,
    REPAIR_3D
}

enum class OfficeLevel(
    val level: Int,
    val title: String,
    val subtitle: String,
    val upgradeCost: Long,
    val halfWidth: Float,
    val halfDepth: Float,
    val maxEmployees: Int
) {
    LEVEL_1(1, "Ruangan Kecil", "Kantor Rintisan Awal", 0L, 4.2f, 3.6f, 1),
    LEVEL_2(2, "Kantor Sederhana", "Ruang Kerja & Konter", 12_000_000L, 5.2f, 4.3f, 3),
    LEVEL_3(3, "Kantor Menengah", "Bengkel Servis & Rak Luas", 28_000_000L, 6.4f, 5.1f, 5),
    LEVEL_4(4, "Kantor Profesional", "Divisi Teknisi & Server", 55_000_000L, 7.6f, 5.9f, 8),
    LEVEL_5(5, "Perusahaan ISP Besar", "Markas Pusat & NOC", 95_000_000L, 9.0f, 6.8f, 12);

    companion object {
        fun fromInt(v: Int): OfficeLevel = entries.firstOrNull { it.level == v } ?: LEVEL_1
    }
}

enum class FurnitureCategory(val label: String) {
    WALL_DECOR("Hiasan Dinding"),
    WORKSHOP_FURNITURE("Perabot Bengkel"),
    LIGHTING("Pencahayaan"),
    OFFICE_DECOR("Dekorasi Ruang"),
    NETWORK_DISPLAY("Display Jaringan")
}

enum class FurnitureType(
    val displayName: String,
    val cost: Long,
    val minOfficeLevel: Int,
    val width: Float,
    val depth: Float,
    val interactionHint: String,
    val category: FurnitureCategory,
    val bonusDesc: String
) {
    PC_DESK("Meja Komputer Nayrex OS", 2_500_000L, 1, 1.45f, 0.85f, "Buka Komputer Nayrex OS", FurnitureCategory.WORKSHOP_FURNITURE, "Akses penuh sistem administrasi & tagihan."),
    REPAIR_BENCH("Meja Servis Perangkat", 2_200_000L, 1, 1.75f, 0.90f, "Mulai Servis / Perakitan 3D", FurnitureCategory.WORKSHOP_FURNITURE, "Meja ESD dengan papan perkakas & alat uji router."),
    SUPPLY_RACK("Rak Perlengkapan & Stok", 1_200_000L, 1, 1.35f, 0.60f, "Kelola Stok Perangkat", FurnitureCategory.NETWORK_DISPLAY, "Menyimpan router, kabel fiber, dan konektor."),
    CASHIER_COUNTER("Konter Display & Kasir", 3_000_000L, 1, 2.0f, 0.78f, "Buka Konter Kasir & QRIS", FurnitureCategory.WORKSHOP_FURNITURE, "Layani pembayaran tunai, QRIS, & verifikasi."),
    WAITING_CHAIRS("Kursi Tunggu Tambahan", 950_000L, 1, 1.8f, 0.65f, "Area Tunggu Pelanggan", FurnitureCategory.OFFICE_DECOR, "Pelanggan lebih sabar menunggu antrean."),
    LED_WORK_LAMP("Lampu Kerja LED Meja", 1_100_000L, 1, 0.45f, 0.45f, "Pencahayaan Meja Kerja", FurnitureCategory.LIGHTING, "Servis & kalibrasi 3D lebih cepat & akurat."),
    WALL_PLANT("Tanaman Hias Kantor", 650_000L, 1, 0.55f, 0.55f, "Dekorasi Ruangan Asri", FurnitureCategory.OFFICE_DECOR, "Ruang tunggu lebih segar, kepuasan +5%."),
    PROMO_BOARD("Papan Jadwal & Promo", 1_400_000L, 1, 1.2f, 0.25f, "Cek Jadwal & Orderan", FurnitureCategory.WALL_DECOR, "Menarik +10% peluang pelanggan baru."),
    STANDING_FAN("Kipas Angin & Pendingin", 850_000L, 1, 0.55f, 0.55f, "Sirkulasi Udara Kantor", FurnitureCategory.OFFICE_DECOR, "Kenyamanan ruang kerja & kesabaran tamu +10%."),
    TECH_DESK("Meja Kerja Teknisi", 2_800_000L, 2, 1.35f, 0.78f, "Atur Tugas Teknisi", FurnitureCategory.WORKSHOP_FURNITURE, "Slot meja tambahan untuk pegawai teknis."),
    SERVER_RACK("Rak Server & OLT Core", 8_500_000L, 2, 0.95f, 0.95f, "Pantau Server & Bandwidth", FurnitureCategory.NETWORK_DISPLAY, "Menambah keandalan jaringan & kapasitas OLT."),
    CUSTOMER_SOFA("Sofa Tamu VIP", 2_400_000L, 2, 1.85f, 0.85f, "Sambut Pelanggan VIP", FurnitureCategory.OFFICE_DECOR, "Meningkatkan reputasi & nilai kesepakatan bisnis."),
    MEETING_TABLE("Meja Rapat & Briefing", 5_500_000L, 3, 2.3f, 1.25f, "Evaluasi Kinerja Tim", FurnitureCategory.WORKSHOP_FURNITURE, "Produktivitas pegawai meningkat saat briefing."),
    MANAGER_DESK("Meja Manajer Operasional", 6_500_000L, 3, 1.6f, 0.9f, "Buka Strategi Manajemen", FurnitureCategory.WORKSHOP_FURNITURE, "Mendukung manajer operasional & admin."),
    CCTV_CAMERA("Kamera CCTV Kantor", 1_800_000L, 2, 0.4f, 0.4f, "Pantau Sudut CCTV", FurnitureCategory.NETWORK_DISPLAY, "Aktifkan pantauan keamanan kamera CCTV."),
    WALL_LOGO("Neon Sign Nayrex Network", 2_100_000L, 2, 2.2f, 0.2f, "Branding Kantor Resmi", FurnitureCategory.LIGHTING, "Logo Nayrex bercahaya di dinding kantor."),
    WALL_CLOCK("Jam Dinding Bengkel", 480_000L, 1, 0.50f, 0.18f, "Cek Waktu Kerja", FurnitureCategory.WALL_DECOR, "Jam dinding presisi membantu disiplin shift."),
    ISP_CALENDAR("Kalender & Jadwal Teknisi", 390_000L, 1, 0.70f, 0.18f, "Cek Kalender Promo", FurnitureCategory.WALL_DECOR, "Memantau jadwal perawatan rutin jaringan."),
    TECH_CERTIFICATE("Sertifikat Teknisi Fiber", 1_250_000L, 1, 0.75f, 0.18f, "Lisensi Resmi Teknisi", FurnitureCategory.WALL_DECOR, "Sertifikat FOA resmi menaikkan kepercayaan +6%."),
    COMPONENT_DRAWER("Laci Komponen SMD", 1_550_000L, 1, 0.95f, 0.52f, "Cek Sparepart PCB", FurnitureCategory.WORKSHOP_FURNITURE, "Menyimpan kapasitor, resistor & IC cadangan."),
    TOOL_CABINET("Lemari Perkakas Teknisi", 2_350_000L, 2, 1.15f, 0.55f, "Peralatan Bengkel Lengkap", FurnitureCategory.WORKSHOP_FURNITURE, "Obeng presisi, solder uap & alat ukur tersimpan rapi."),
    WORKSHOP_RUG("Karpet ESD Ruang Tamu", 780_000L, 1, 1.95f, 1.35f, "Alas Ruang Tunggu", FurnitureCategory.OFFICE_DECOR, "Mempercantik ruang servis dan meredam listrik statis."),
    PENDANT_LIGHT("Lampu Gantung Bengkel LED", 1_650_000L, 2, 1.10f, 0.45f, "Penerangan Ruang Servis", FurnitureCategory.LIGHTING, "Pencahayaan merata saat pemeriksaan komponen kecil."),
    ROUTER_SHOWCASE("Etalase Router & Modem", 2_900_000L, 2, 1.45f, 0.58f, "Showcase Paket WiFi", FurnitureCategory.NETWORK_DISPLAY, "Display unit router WiFi 6 dan ONT bagi pelanggan.")
}

@Keep
data class PlacedFurniture(
    val id: String = "",
    val type: FurnitureType = FurnitureType.PC_DESK,
    val gridX: Float = 0f,
    val gridZ: Float = 0f,
    val rotationDeg: Int = 0
)

enum class ServiceZone(
    val displayName: String,
    val unlockCost: Long,
    val baseDemand: Int,
    val avgHouseIncome: Long
) {
    PERKAMPUNGAN("Perkampungan", 0L, 3, 180_000L),
    PERUMAHAN("Perumahan", 8_000_000L, 5, 280_000L),
    PERTOKOAN("Pertokoan", 20_000_000L, 6, 520_000L),
    KAWASAN_BISNIS("Kawasan Bisnis & VIP", 45_000_000L, 8, 1_150_000L);

    companion object {
        fun fromName(raw: String): ServiceZone = entries.firstOrNull { it.name == raw } ?: PERKAMPUNGAN
    }
}

@Keep
data class InternetPackage(
    val id: String = "",
    val name: String = "",
    val speedMbps: Int = 20,
    val monthlyPrice: Long = 185_000L,
    val installFee: Long = 250_000L,
    val bandwidthCost: Int = 20,
    val promoDiscountPct: Int = 0,
    val isAdvertised: Boolean = false
)

enum class CustomerStatus {
    ACTIVE,
    DUE_SOON,
    SUSPENDED,
    OUTAGE;

    companion object {
        fun fromName(raw: String): CustomerStatus = entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
data class Customer(
    val id: String = "",
    val name: String = "",
    val zone: ServiceZone = ServiceZone.PERKAMPUNGAN,
    val houseIndex: Int = 0,
    val packageId: String = "pkg_basic",
    val installDay: Int = 1,
    val dueDayOfMonth: Int = 10,
    val monthlyFee: Long = 185_000L,
    val status: CustomerStatus = CustomerStatus.ACTIVE,
    val satisfaction: Int = 85,
    val isVip: Boolean = false,
    val businessType: String = "Rumah Tangga",
    val signalQuality: Int = 92,
    val lastPaidDay: Int = 1,
    val hasUnpaidBill: Boolean = false
)

enum class JobType(val label: String) {
    NEW_INSTALL("Pemasangan WiFi"),
    SERVICE_REPAIR("Servis WiFi"),
    UPGRADE("Upgrade Paket")
}

enum class DeviceCondition(val label: String, val repairNote: String) {
    NORMAL("Normal", "Perangkat siap dikonfigurasi & diuji."),
    DIRTY("Kotor Berdebu", "Banyak debu menumpuk di ventilasi dan mainboard."),
    LOOSE_CABLE("Kabel Longgar", "Konektor fiber/LAN kendor dan redaman tinggi."),
    DAMAGED_CASING("Casing Rusak", "Casing retak & baut pengunci kendor."),
    BROKEN_CONNECTOR("Konektor Rusak", "Pin RJ45 atau ujung SC-APC perlu dicrimp ulang."),
    FAULTY_COMPONENT("Komponen Rusak", "Kapasitor/IC PCB terbakar atau solderan retak."),
    REPAIRED("Sudah Diperbaiki", "Perangkat bersih, rapi, dan lulus uji kualitas.")
}

enum class FieldLocationType(val label: String, val wallTintRgb: Triple<Float, Float, Float>, val roofTintRgb: Triple<Float, Float, Float>) {
    SIMPLE_HOUSE("Rumah Sederhana", Triple(0.88f, 0.85f, 0.78f), Triple(0.68f, 0.28f, 0.22f)),
    MODERN_HOUSE("Rumah Modern", Triple(0.92f, 0.94f, 0.96f), Triple(0.24f, 0.30f, 0.38f)),
    WARUNG_SHOP("Warung / Toko", Triple(0.86f, 0.78f, 0.56f), Triple(0.18f, 0.52f, 0.36f)),
    CAFE_MINIMARKET("Kafe / Minimarket", Triple(0.26f, 0.34f, 0.48f), Triple(0.14f, 0.54f, 0.88f)),
    SMALL_OFFICE("Kantor Usaha", Triple(0.76f, 0.80f, 0.86f), Triple(0.18f, 0.32f, 0.58f))
}

enum class NpcState {
    ARRIVING,
    ENTERING,
    WAITING,
    INTERACTING,
    TRANSACTION,
    LEAVING
}

enum class CameraFocusMode {
    DEFAULT,
    DOOR,
    CASHIER,
    WORKBENCH
}

enum class WorkbenchTool(val label: String) {
    OBENG("Obeng"),
    CRIMPING("Crimping"),
    SOLDER("Solder"),
    MULTIMETER("Multimeter"),
    CLEAVER("Fiber Cleaver"),
    BRUSH("Kuas/Pembersih")
}

enum class NpcOutfitStyle {
    CASUAL,
    WORK_SHIRT,
    BATIK_ID,
    SENIOR_JACKET,
    HIJAB_CASUAL
}

enum class NpcAgeGroup(val heightScale: Float) {
    YOUNG(0.96f),
    ADULT(1.01f),
    SENIOR(0.95f)
}

enum class NanayRelationshipStage(val label: String) {
    STRANGER("Pelanggan Baru"),
    ACQUAINTANCE("Kenalan"),
    FRIEND("Teman"),
    CLOSE("Akrab"),
    CRUSH("Saling Tertarik"),
    DATING("Pasangan"),
    MARRIED("Suami Istri")
}

enum class NanayActivityMode {
    NONE,
    VISITING_COUNTER,
    WAITING_SEATED,
    CHATTING,
    HELPING_OFFICE_ADMIN,
    CHECKING_STOCK,
    HELPING_CUSTOMERS,
    RESTING_IN_OFFICE,
    WEDDING_CEREMONY
}

@Keep
data class NanayQuestState(
    val scheduleSeed: Long = 0L,
    val chapter1ScheduledDay: Int = 18,
    val nextVisitScheduledDay: Int = 18,
    val highestCompletedChapter: Int = 0,
    val relationshipStage: NanayRelationshipStage = NanayRelationshipStage.STRANGER,
    val affection: Int = 0,
    val meetingsCount: Int = 0,
    val isSecretDiscovered: Boolean = false,
    val isNanayInOffice: Boolean = false,
    val activeChapterTrigger: Int = 0,
    val dialogChoices: Map<String, String> = emptyMap(),
    val isMarried: Boolean = false,
    val marriedDay: Int = 0,
    val lastAssistDay: Int = 0,
    val assistAdminDoneToday: Boolean = false,
    val assistStockDoneToday: Boolean = false,
    val assistCustomerDoneToday: Boolean = false,
    val weddingPrepStage: Int = 0,
    val weddingDateDay: Int = 0,
    val weddingVenue: String = "",
    val weddingBudgetPaid: Boolean = false,
    val weddingInvitesSent: List<String> = emptyList(),
    val weddingPhotoUnlocked: Boolean = false,
    val lastSpokenContextKey: String = "",
    val anniversaryDayLastCelebrated: Int = 0
)

@Keep
data class NpcCustomerAgent(
    val id: String = "",
    val name: String = "Pelanggan",
    val isFemale: Boolean = false,
    val shirtIndex: Int = 0,
    val hairIndex: Int = 0,
    val state: NpcState = NpcState.ARRIVING,
    val x: Float = -5.6f,
    val z: Float = 0.2f,
    val yaw: Float = 90f,
    val walkPhase: Float = 0f,
    val carryingRouter: Boolean = true,
    val paymentMethod: PaymentMethod = PaymentMethod.QRIS,
    val amountDue: Long = 250_000L,
    val intentRepair: Boolean = false,
    val waitTicks: Int = 0,
    val outfitStyle: NpcOutfitStyle = NpcOutfitStyle.CASUAL,
    val ageGroup: NpcAgeGroup = NpcAgeGroup.ADULT,
    val heightFactor: Float = 1.0f,
    val isSpeaking: Boolean = false,
    val isNanaySpecial: Boolean = false,
    val nanayActivity: NanayActivityMode = NanayActivityMode.NONE,
    val nanayOutfitVariant: String = "casual",
    val queueSlot: Int = -1,
    val linkedJobId: String = "",
    val pickupMode: ServicePickupMode = ServicePickupMode.DITUNGGU,
    val patience: Int = 100,
    val maxPatienceTicks: Int = 180,
    val bubbleText: String = "",
    val bubbleTimerTicks: Int = 0,
    val angryLeaving: Boolean = false,
    val isCourier: Boolean = false
)

enum class ServicePickupMode(val label: String, val badge: String) {
    DITUNGGU("Ditunggu Langsung", "DITUNGGU"),
    DITINGGAL("Ditinggal (Ambil Besok/Nanti)", "DITINGGAL")
}

enum class BargainStatus {
    NEGOTIATING,
    AGREED,
    WALKED_AWAY
}

@Keep
data class ServiceNegotiationState(
    val npcId: String = "",
    val jobId: String = "",
    val customerName: String = "",
    val deviceSummary: String = "Servis Router WiFi",
    val basePrice: Long = 280_000L,
    val customerOffer: Long = 235_000L,
    val playerCounterPrice: Long = 280_000L,
    val patience: Int = 100,
    val rounds: Int = 0,
    val chosenPickupMode: ServicePickupMode = ServicePickupMode.DITUNGGU,
    val pickupDaysAhead: Int = 1,
    val includeWarranty: Boolean = false,
    val customerMessage: String = "Mas Derrex, bisa kurang dikit nggak biaya servisnya?",
    val status: BargainStatus = BargainStatus.NEGOTIATING
)

enum class RouterVariant(val label: String, val antennaCount: Int) {
    DUAL_ANTENNA("Router Home Dual-Antena", 2),
    QUAD_ANTENNA("Router WiFi 6 Quad-Antena", 4),
    MESH_SIX_ANTENNA("Router Mesh Bisnis 6-Antena", 6)
}

enum class ScrewHeadType(val label: String) {
    PHILLIPS("Baut Plus (+)"),
    FLAT("Baut Minus (-)")
}

@Keep
data class ScrewBoltState(
    val id: String = "s0",
    val headType: ScrewHeadType = ScrewHeadType.PHILLIPS,
    val localX: Float = -0.54f,
    val localZ: Float = -0.32f,
    val removed: Boolean = false,
    val turnProgress: Float = 0f
)

enum class ComponentKind(val label: String, val spareCost: Long, val healthyReading: String, val damagedReading: String) {
    CAPACITOR_470UF("Kapasitor 470µF 16V", 18_000L, "4.98 V DC", "0.02 Ω (SHORT)"),
    RESISTOR_220("Resistor 220 Ω (Merah-Merah-Cokelat)", 5_000L, "220 Ω", "OL (Putus)"),
    RESISTOR_2K2("Resistor 2.2 kΩ (Merah-Merah-Merah)", 6_000L, "2.20 kΩ", "9.85 MΩ (Rusak)"),
    IC_WIFI_SOC("IC Regulator & WiFi SoC", 65_000L, "12.0 V DC", "0.14 V (Drop)"),
    CONNECTOR_DC_LAN("Konektor Jack DC / WAN", 22_000L, "12.0 V DC", "0.00 V (Lepas)")
}

enum class PcbComponentState {
    NORMAL,
    DAMAGED,
    REMOVED,
    REPLACED
}

@Keep
data class PcbComponentItem(
    val id: String = "cmp_1",
    val kind: ComponentKind = ComponentKind.CAPACITOR_470UF,
    val code: String = "C12",
    val localX: Float = 0.28f,
    val localZ: Float = 0.14f,
    val state: PcbComponentState = PcbComponentState.NORMAL
) {
    val label: String
        get() = "$code • ${kind.label.substringBefore(" (")}"
}

enum class MultimeterMode(val label: String, val dialDeg: Float, val unitLabel: String) {
    OFF("OFF", 0f, ""),
    DC_VOLTS("DC V (Volt)", 52f, "V"),
    RESISTANCE("Ω (Ohm)", -52f, "Ω"),
    CONTINUITY("Buzzer (•)))", -104f, "Ω")
}

fun defaultRouterScrews(): List<ScrewBoltState> = listOf(
    ScrewBoltState("s1", ScrewHeadType.PHILLIPS, -0.54f, -0.32f, false, 0f),
    ScrewBoltState("s2", ScrewHeadType.PHILLIPS, 0.54f, -0.32f, false, 0f),
    ScrewBoltState("s3", ScrewHeadType.FLAT, -0.54f, 0.32f, false, 0f),
    ScrewBoltState("s4", ScrewHeadType.PHILLIPS, 0.54f, 0.32f, false, 0f)
)

fun defaultPcbComponents(damagedId: String = "cmp_cap"): List<PcbComponentItem> = listOf(
    PcbComponentItem("cmp_cap", ComponentKind.CAPACITOR_470UF, "C12", 0.30f, 0.15f, if (damagedId == "cmp_cap") PcbComponentState.DAMAGED else PcbComponentState.NORMAL),
    PcbComponentItem("cmp_r220", ComponentKind.RESISTOR_220, "R04", 0.12f, -0.18f, if (damagedId == "cmp_r220") PcbComponentState.DAMAGED else PcbComponentState.NORMAL),
    PcbComponentItem("cmp_r2k2", ComponentKind.RESISTOR_2K2, "R11", -0.05f, 0.22f, if (damagedId == "cmp_r2k2") PcbComponentState.DAMAGED else PcbComponentState.NORMAL),
    PcbComponentItem("cmp_ic", ComponentKind.IC_WIFI_SOC, "U1", -0.24f, -0.02f, if (damagedId == "cmp_ic") PcbComponentState.DAMAGED else PcbComponentState.NORMAL)
)

@Keep
data class RepairWorkState(
    val activeTool: WorkbenchTool = WorkbenchTool.OBENG,
    val screwsRemoved: Int = 0,
    val lidRemoved: Boolean = false,
    val dustCleaned: Boolean = false,
    val pcbInspected: Boolean = false,
    val componentReplaced: Boolean = false,
    val soldered: Boolean = false,
    val cableCrimped: Boolean = false,
    val cableTested: Boolean = false,
    val fiberCleaned: Boolean = false,
    val reassembled: Boolean = false,
    val solderTempC: Int = 340,
    val routerVariant: RouterVariant = RouterVariant.QUAD_ANTENNA,
    val screws: List<ScrewBoltState> = defaultRouterScrews(),
    val selectedScrewIndex: Int = 0,
    val screwAnimPhase: Float = 0f,
    val components: List<PcbComponentItem> = defaultPcbComponents(),
    val selectedComponentId: String? = null,
    val multimeterMode: MultimeterMode = MultimeterMode.DC_VOLTS,
    val measuredTargetId: String? = null,
    val lcdDisplayText: String = "0.00 V",
    val measuringActive: Boolean = false,
    val sparePartsCostAccumulated: Long = 0L,
    val workbenchYaw: Float = 0f,
    val workbenchPitch: Float = 0f,
    val fieldStage: Int = 0,
    val fieldConnections: Set<String> = emptySet(),
    val ladderElevation: Float = 0f,
    val minigameSeed: Int = 0,
    val rj45Standard: String = "T568B",
    val faultComponentId: String = "cmp_cap",
    val difficultyTier: String = "Normal",
    val cableOrderSeed: List<Int> = listOf(0, 1, 2, 3)
)

enum class MinigameType(
    val title: String,
    val subtitle: String,
    val tutorialSteps: List<String>,
    val proTip: String
) {
    ROUTER_ASSEMBLY(
        "Perakitan & Hardware",
        "Pasang komponen modul, PCB, heatsink & antena berurutan",
        listOf(
            "1. Pasang PCB Mainboard terlebih dahulu sebagai dasar rangkaian.",
            "2. Tambahkan Heatsink Chipset dan Modul WiFi Dual-Band secara berurutan.",
            "3. Kunci Casing & 4 Antena untuk menyelesaikan perakitan tanpa kesalahan urutan."
        ),
        "Urutan tepat memberi skor 100 dan mengurangi risiko overheat!"
    ),
    CABLE_CONNECTION(
        "Penyambungan Kabel",
        "Cocokkan kabel fiber SC-APC, WAN & LAN ke port yang tepat",
        listOf(
            "1. Pilih jenis kabel di kolom kiri (Fiber Hijau, Cat6 Biru, Patch Kuning, Adaptor).",
            "2. Ketuk port tujuan di kolom kanan sesuai warna dan fungsi masing-masing.",
            "3. Hindari salah colok agar port optik tidak rusak."
        ),
        "Kabel Fiber Hijau selalu masuk ke Port PON Optik."
    ),
    ROUTER_TROUBLESHOOTING(
        "Pembongkaran & Repair 3D",
        "Lepas baut casing, buka tutup 3D, inspeksi & rakit kembali",
        listOf(
            "1. Lepas sekrup casing dengan obeng dan pisahkan penutup atas ke samping.",
            "2. Periksa jalur optik & komponen PCB sebelum mereset perangkat.",
            "3. Pasang kembali penutup casing hingga indikator hijau menyala stabil."
        ),
        "Casing wajib ditutup rapi sebelum diserahkan ke pelanggan."
    ),
    DEVICE_DIAGNOSIS(
        "Router Diagnostic",
        "Analisis metrik RX optik, suhu, & packet loss",
        listOf(
            "1. Baca angka telemetry RX Optical (dBm), suhu chipset, dan packet loss.",
            "2. Nilai RX di bawah -27 dBm menandakan redaman kabel fiber tinggi.",
            "3. Pilih diagnosis akar masalah yang tepat agar tidak perlu servis ulang."
        ),
        "Redaman optik ekstrem tidak bisa selesai hanya dengan restart."
    ),
    NETWORK_CONFIG(
        "Network Configuration",
        "Atur VLAN ID, PPPoE, DNS, & WiFi SSID pelanggan",
        listOf(
            "1. Pastikan WiFi SSID dan Username PPPoE pelanggan terisi benar.",
            "2. Masukkan VLAN ID standar Nayrex Network yaitu 100.",
            "3. Gunakan DNS cepat seperti 1.1.1.1 atau 8.8.8.8 lalu terapkan konfigurasi."
        ),
        "VLAN ID 100 wajib agar pelanggan terhubung ke server OLT Nayrex."
    ),
    SIGNAL_CALIBRATION(
        "Signal Optimization",
        "Putar sudut antena 3D hingga SNR & sinyal optimal",
        listOf(
            "1. Geser slider Sudut Antena 3D dan perhatikan model 3D di atas meja ikut bergerak.",
            "2. Atur Channel WiFi agar tidak bentrok dengan jaringan sekitar.",
            "3. Raih kualitas sinyal di atas 88% lalu kunci kalibrasi optimal."
        ),
        "Zona hijau kalibrasi memberi bonus tip kepuasan dari pelanggan."
    ),
    INTERNET_TESTING(
        "Internet Test & SLA",
        "Jalankan speedtest & validasi SLA kecepatan akhir",
        listOf(
            "1. Tekan tombol Mulai SpeedTest untuk menguji kecepatan Download, Upload & Ping.",
            "2. Tunggu pengujian selesai hingga angka SLA stabil.",
            "3. Tekan Selesaikan & Tagih Pelanggan untuk memproses pembayaran."
        ),
        "Ping di bawah 15 ms menandakan instalasi fiber optik sempurna!"
    ),
    CUSTOMER_COMPLAINT(
        "Customer Complaint",
        "Analisis keluhan pelanggan & pilih solusi paling tepat",
        listOf(
            "1. Dengarkan dan baca keluhan pelanggan dengan teliti.",
            "2. Pilih tindakan teknis yang benar-benar menyelesaikan akar masalah.",
            "3. Solusi profesional meningkatkan Reputasi & Kepuasan pelanggan."
        ),
        "Pelanggan yang puas sering memberi tip tambahan dan ulasan bintang 5."
    ),
    CLEANING_DUST(
        "Pembersihan Debu & Kotoran",
        "Bersihkan bercak debu di mainboard & ventilasi pendingin",
        listOf(
            "1. Pilih kuas pembersih lalu ketuk setiap bercak debu di perangkat 3D.",
            "2. Pastikan ventilasi chipset dan heatsink bebas debu agar suhu stabil.",
            "3. Selesaikan seluruh titik pembersihan sebelum melanjutkan ke PCB."
        ),
        "Debu tebal sering memicu overheat dan throttling WiFi."
    ),
    PCB_DIAGNOSTIC(
        "Diagnostik PCB Internal",
        "Cek jalur solder, kapasitor & IC dengan multimeter digital",
        listOf(
            "1. Gunakan Multimeter untuk memeriksa tegangan VCC, Kapasitor C12 & IC WiFi.",
            "2. Perhatikan komponen yang menggelembung atau jalur yang putus.",
            "3. Tandai komponen bermasalah agar bisa langsung disolder ulang."
        ),
        "Kapasitor bocor biasanya menunjukkan nilai resistansi 0 Ohm (short)."
    ),
    COMPONENT_REPLACE(
        "Penggantian Komponen",
        "Lepas komponen rusak dari slot PCB & pasang part baru",
        listOf(
            "1. Lepas kapasitor / IC regulasi yang rusak dari papan PCB 3D.",
            "2. Ambil komponen pengganti dari Laci Part dan pasang sesuai polaritas.",
            "3. Pastikan kaki komponen masuk tepat di lubang jalur PCB."
        ),
        "Perhatikan garis putih negatif (-) pada kapasitor elektrolit!"
    ),
    SOLDERING(
        "Penyolderan Presisi",
        "Solder kaki komponen baru ke jalur PCB tanpa short-circuit",
        listOf(
            "1. Panaskan ujung solder ke suhu kerja ideal (340-360°C).",
            "2. Ketuk tiap titik solder PCB hingga timah mengilap sempurna.",
            "3. Hindari menahan terlalu lama agar jalur tembaga tidak terkelupas."
        ),
        "Timah solder yang baik berbentuk kerucut mengilap dan rapi."
    ),
    CONNECTOR_CRIMP(
        "Perakitan Kabel & RJ45 / SC",
        "Susun urutan warna kabel T568B, masukkan ke konektor & crimp",
        listOf(
            "1. Periksa tampilan zoom kabel 3D: jaket luar, twisted pair & urat tembaga.",
            "2. Susun urutan standar T568B atau kupas core fiber sebelum masuk konektor.",
            "3. Gunakan Tang Crimping 3D untuk mengunci pin dengan rapat."
        ),
        "Urutan T568B: Putih-Oranye, Oranye, Putih-Hijau, Biru, Putih-Biru, Hijau, Putih-Cokelat, Cokelat."
    ),
    CABLE_TEST(
        "Pengujian Kabel LAN & Power",
        "Uji urutan pin 1-8 pada LAN Tester dan tegangan adaptor",
        listOf(
            "1. Nyalakan LAN Cable Tester dan periksa lampu indikator pin 1 hingga 8.",
            "2. Pastikan semua pin menyala berurutan tanpa ada lampu yang terlewat.",
            "3. Konfirmasi kabel lulus uji sebelum dipasang ke router."
        ),
        "Lampu yang melompat menandakan kabel cross atau crimping kurang dalam."
    ),
    FIBER_MAINTENANCE(
        "Maintenance Fiber Optik",
        "Potong core dengan Fiber Cleaver & ukur redaman di OPM",
        listOf(
            "1. Bersihkan ujung core biru fiber dan potong rata memakai Fiber Cleaver.",
            "2. Masukkan ke port Optical Power Meter (OPM) untuk membaca redaman dBm.",
            "3. Target redaman sehat untuk pelanggan rumahan adalah -15 s.d -22 dBm."
        ),
        "Semakin kecil selisih redaman dari -16 dBm, semakin stabil internet pelanggan."
    ),
    MULTIMETER_QUIZ(
        "Uji Baca Multimeter",
        "Ukur resistor, kapasitor & tegangan lalu tebak nilai satuannya",
        listOf(
            "1. Ω = Ohm (satuan dasar), kΩ = Kilo-Ohm (×1.000 Ω), MΩ = Mega-Ohm (×1.000.000 Ω), V = Volt.",
            "2. Putar selektor Multimeter ke Ω untuk Resistor atau DC V untuk Tegangan Power.",
            "3. Sentuhkan probe merah & hitam ke titik uji lalu pilih nilai pembacaan yang tepat."
        ),
        "Gelang warna Merah-Merah-Merah artinya 2.2 kΩ (2.200 Ohm)!"
    )
}

enum class JobStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED
}

@Keep
data class JobOrder(
    val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val zone: ServiceZone = ServiceZone.PERKAMPUNGAN,
    val houseIndex: Int = 0,
    val type: JobType = JobType.NEW_INSTALL,
    val packageId: String = "pkg_home",
    val issueSummary: String = "",
    val minigameSequence: List<MinigameType> = listOf(MinigameType.CABLE_CONNECTION, MinigameType.INTERNET_TESTING),
    val requiredRouters: Int = 1,
    val requiredCables: Int = 1,
    val requiredConnectors: Int = 2,
    val rewardFee: Long = 350_000L,
    val difficulty: Int = 1,
    val assignedEmployeeId: String? = null,
    val status: JobStatus = JobStatus.PENDING,
    val deadlineDay: Int = 3,
    val progress: Float = 0f,
    val customInstallFee: Long = 250_000L,
    val customMonthlyFee: Long = 185_000L,
    val deviceCondition: DeviceCondition = DeviceCondition.NORMAL,
    val locationType: FieldLocationType = FieldLocationType.SIMPLE_HOUSE,
    val isEmergencyOutage: Boolean = false,
    val pickupMode: ServicePickupMode = ServicePickupMode.DITUNGGU,
    val pickupScheduledDay: Int = 1,
    val readyForPickup: Boolean = false,
    val initialOfferFee: Long = 0L,
    val agreedPrice: Long = 0L,
    val bargainCompleted: Boolean = false,
    val bargainWarrantyIncluded: Boolean = false
) {
    val effectiveFee: Long get() = if (agreedPrice > 0L) agreedPrice else rewardFee
}

enum class EmployeeRole(val title: String, val baseWeeklySalary: Long) {
    INSTALL_TECH("Teknisi Lapangan", 1_100_000L),
    SERVICE_TECH("Teknisi Jaringan", 1_200_000L),
    CUSTOMER_SERVICE("Customer Service", 950_000L),
    CASHIER("Admin Kasir", 900_000L),
    ADMIN("Admin Keuangan", 1_050_000L),
    OPS_MANAGER("Manajer Operasional", 1_850_000L);

    companion object {
        fun fromName(raw: String): EmployeeRole = entries.firstOrNull { it.name == raw } ?: INSTALL_TECH
    }
}

@Keep
data class Employee(
    val id: String = "",
    val name: String = "",
    val role: EmployeeRole = EmployeeRole.INSTALL_TECH,
    val weeklySalary: Long = 1_100_000L,
    val skill: Int = 72,
    val speed: Int = 70,
    val experience: Int = 1,
    val productivity: Int = 80,
    val discipline: Int = 85,
    val morale: Int = 85,
    val assignedJobId: String? = null,
    val deskX: Float = 0f,
    val deskZ: Float = 0f
)

@Keep
data class InventoryState(
    val routers: Int = 4,
    val fiberCables: Int = 6,
    val connectors: Int = 12,
    val modems: Int = 3,
    val toolkits: Int = 1
)

@Keep
data class StockShipment(
    val id: String = "",
    val supplierName: String = "",
    val routers: Int = 0,
    val cables: Int = 0,
    val connectors: Int = 0,
    val modems: Int = 0,
    val arrivalDay: Int = 2,
    val totalCost: Long = 0L
)

@Keep
data class Supplier(
    val id: String = "",
    val name: String = "",
    val tagline: String = "",
    val priceMultiplier: Double = 1.0,
    val reliability: Int = 95
)

enum class EventImpactType {
    ROUTER_PRICE_UP,
    FIBER_SHORTAGE,
    CONNECTOR_DROP,
    SUPPLIER_DISCOUNT,
    DEMAND_SURGE,
    COMPETITOR_PROMO,
    REGIONAL_OUTAGE,
    TECH_FESTIVAL
}

@Keep
data class MarketEvent(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val impactType: EventImpactType = EventImpactType.SUPPLIER_DISCOUNT,
    val startDay: Int = 2,
    val endDay: Int = 4,
    val priceDeltaPct: Int = 0,
    val demandDeltaPct: Int = 0
)

enum class DynamicEventKind(val title: String, val tagLabel: String) {
    COMPETITOR_PRICE_WAR("Perang Harga Pesaing!", "PERANG HARGA"),
    RAIN_DELIVERY_SERVICE("Hujan: Jasa Antar-Jemput Router", "ANTAR-JEMPUT HUJAN"),
    SUPPLIER_FLASH_SALE("Flash Sale Stok Supplier (-30%)", "FLASH SALE"),
    VIRAL_LOCAL_REVIEW("Review Viral Warga Sekitar", "VIRAL LOKAL"),
    FIBER_BACKBONE_SURGE("Lonjakan Trafik OLT Pusat", "JARINGAN"),
    COMPETITOR_OUTAGE_OPP("Pesaing Alami Gangguan Massal", "PELUANG PASAR"),
    POWER_OUTAGE_GENSET("Pemadaman Listrik Wilayah!", "PEMADAMAN LISTRIK"),
    CORPORATE_CONTRACT("Tawaran Kontrak WiFi Korporat", "KONTRAK BISNIS")
}

@Keep
data class EventChoiceOption(
    val id: String = "",
    val title: String = "",
    val effectSummary: String = "",
    val costRupiah: Long = 0L
)

@Keep
data class PendingBusinessEvent(
    val id: String = "",
    val kind: DynamicEventKind = DynamicEventKind.COMPETITOR_PRICE_WAR,
    val title: String = "",
    val description: String = "",
    val triggeredDay: Int = 1,
    val choices: List<EventChoiceOption> = emptyList()
)

@Keep
data class EventPolicyState(
    val priceWarEndDay: Int = 0,
    val priceWarResponse: String = "", // "", "LOWER_PRICE", "BANNER_FIXED", "FREE_CONNECTOR"
    val priceMultiplier: Float = 1.0f,
    val bannerInstalled: Boolean = false,
    val bannerText: String = "",
    val rainDeliveryActive: Boolean = false,
    val rainDeliveryCutPct: Int = 15,
    val flashSaleUsedDay: Int = 0,
    val lastDynamicEventDay: Int = 0,
    val lastRainEventDay: Int = 0,
    val pendingEvent: PendingBusinessEvent? = null,
    val activeEventBadge: String = ""
)

@Keep
data class CompetitorIsp(
    val id: String = "",
    val name: String = "",
    val avgPrice: Long = 220_000L,
    val speedMbps: Int = 35,
    val qualityRating: Int = 74,
    val customers: Int = 45,
    val activePromo: String = "Gratis Biaya Pasang",
    val isOutage: Boolean = false
)

enum class PaymentMethod(val label: String) {
    TRANSFER("Transfer Bank Virtual"),
    CASH("Tunai Kasir"),
    QRIS("QRIS Nayrex")
}

@Keep
data class TransactionRecord(
    val id: String = "",
    val txCode: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val packageName: String = "",
    val amount: Long = 0L,
    val method: PaymentMethod = PaymentMethod.TRANSFER,
    val day: Int = 1,
    val timeLabel: String = "08:30",
    val dateLabel: String = "",
    val status: String = "Menunggu Verifikasi",
    val isVerified: Boolean = false,
    val isExpense: Boolean = false,
    val runningBalance: Long = 0L
)

@Keep
data class CompanyBill(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val amount: Long = 0L,
    val dueDay: Int = 5,
    val isPaid: Boolean = false,
    val lateFee: Long = 0L
)

@Keep
data class LoanAccount(
    val active: Boolean = false,
    val principalRemaining: Long = 0L,
    val dailyInstallment: Long = 0L,
    val daysRemaining: Int = 0
)

enum class AiTier(
    val displayName: String,
    val dailySubscriptionCost: Long,
    val unlockCost: Long,
    val capabilities: String
) {
    NONE("Belum Berlangganan", 0L, 0L, "Operasional manual penuh oleh Derrex."),
    BASIC("Basic AI", 45_000L, 1_000_000L, "Cek tagihan jatuh tempo & kirim pengingat pembayaran otomatis."),
    ADVANCED("Advanced AI", 95_000L, 3_500_000L, "Otomatis suspend akun menunggak & aktifkan kembali pembayaran terverifikasi."),
    PROFESSIONAL("Professional AI", 175_000L, 8_000_000L, "Jadwalkan teknisi otomatis, sortir keluhan & saran pengadaan stok."),
    ENTERPRISE("Enterprise AI", 320_000L, 18_000_000L, "Otomasi penuh laporan keuangan, prediktif pasar & optimasi jaringan.")
}

enum class WeatherType(
    val label: String,
    val movementMultiplier: Float,
    val efficiencyMultiplier: Float,
    val rainIntensity: Float,
    val outageChancePerTick: Float
) {
    SUNNY("Cerah", 1.0f, 1.0f, 0f, 0.002f),
    CLOUDY("Mendung", 0.96f, 0.95f, 0f, 0.006f),
    RAINY("Hujan Deras", 0.78f, 0.80f, 0.65f, 0.022f),
    STORM("Badai Petir", 0.62f, 0.65f, 1.0f, 0.055f)
}

@Keep
data class VehicleLogisticsState(
    val engineUpgradeLevel: Int = 1,
    val cargoUpgradeLevel: Int = 1,
    val fuelTankLevel: Int = 1,
    val fuelPercent: Float = 100f,
    val loadedRouters: Int = 1,
    val loadedCables: Int = 2
)

enum class VehicleType(
    val displayName: String,
    val cost: Long,
    val travelSpeedBoost: Float,
    val baseRouterCapacity: Int,
    val baseCableCapacity: Int,
    val baseFuelTankLiters: Int
) {
    FOOT("Jalan Kaki", 0L, 1.0f, 2, 3, 0),
    MOTORBIKE("Motor Operasional", 7_500_000L, 1.6f, 4, 8, 12),
    TECH_VAN("Mobil Teknisi Nayrex", 26_000_000L, 2.2f, 10, 20, 48)
}

enum class TechnicianRank(val title: String, val minXp: Int) {
    BEGINNER("Beginner Technician", 0),
    JUNIOR("Junior Technician", 200),
    INTERMEDIATE("Intermediate Technician", 500),
    SENIOR("Senior Technician", 1000),
    PRO("Professional Technician", 1800),
    EXPERT("Expert Technician", 3000);

    companion object {
        fun fromXp(xp: Int): TechnicianRank = entries.lastOrNull { xp >= it.minXp } ?: BEGINNER
        fun nextRank(current: TechnicianRank): TechnicianRank? = entries.getOrNull(current.ordinal + 1)
    }
}

@Keep
data class TechnicianStats(
    val totalServices: Int = 0,
    val totalInstalls: Int = 0,
    val perfectCount: Int = 0,
    val completedCount: Int = 0,
    val ratingSum: Int = 0,
    val customersServed: Int = 0
) {
    val averageScore: Int get() = if (completedCount == 0) 0 else ratingSum / completedCount
}

@Keep
data class StepScoreBreakdown(
    val stepName: String = "",
    val score: Int = 85,
    val statusLabel: String = "BAGUS!"
)

@Keep
data class JobGradeResult(
    val jobTitle: String,
    val customerName: String,
    val averageScore: Int,
    val grade: String,        // S, A, B, C, D
    val gradeLabel: String,   // Sempurna, Sangat Baik, Cukup, Kurang, Buruk
    val baseFee: Long,
    val tipBonus: Long,
    val totalPay: Long,
    val xpGained: Int,
    val repDelta: Int,
    val satisfactionDelta: Int,
    val reServiceRisk: Boolean,
    val customerFeedback: String,
    val isLearnMode: Boolean = false,
    val ticketCode: String = "#001",
    val deviceOrPackage: String = "Router WiFi 6 • Fiber Home",
    val issueSummary: String = "",
    val stepBreakdowns: List<StepScoreBreakdown> = emptyList(),
    val usedRouters: Int = 1,
    val usedCables: Int = 1,
    val usedConnectors: Int = 2
)

@Keep
data class CustomerRatingSummary(
    val customerName: String = "Pelanggan",
    val ticketCode: String = "#001",
    val serviceTitle: String = "Servis Router WiFi",
    val comment: String = "Wah, mantap! Internet langsung ngebut. Makasih banyak ya, Mas!",
    val stars: Int = 5,
    val sentimentLabel: String = "Puas banget!",
    val payoutAmount: Long = 0L,
    val reputationDelta: Int = 2,
    val xpDelta: Int = 35,
    val portraitSeed: Int = 0,
    val isFemale: Boolean = false,
    val isPickupHandover: Boolean = false
)

enum class TutorialStep(
    val stepNumber: Int,
    val title: String,
    val targetHint: String,
    val derrexSpeech: String
) {
    STEP_1_OFFICE(
        1,
        "Mengenal Kantor",
        "Ketuk objek di kantor (Komputer, Meja Servis, Kasir, Rak Stok, atau HP Rexme)!",
        "Selamat datang di kantor pertama Nayrex Network! Di sini pusat seluruh operasional kita. Ketuk Komputer, Meja Servis, Konter Kasir, Rak Stok, dan HP Rexme untuk mengenal fungsinya."
    ),
    STEP_2_REXME(
        2,
        "Menggunakan Rexme",
        "Buka Smartphone Rexme di kanan bawah untuk melihat aplikasi teknisi.",
        "Ini smartphone Rexme milikku! Dari sini kita bisa menerima panggilan pelanggan, cek pesan, lihat jadwal orderan, memantau pegawai, hingga memeriksa kas perusahaan."
    ),
    STEP_3_NAYREX_OS(
        3,
        "Menggunakan Komputer Nayrex OS",
        "Ketuk Meja Komputer atau ikon Nayrex OS untuk membuka sistem manajemen.",
        "Ini Nayrex OS, sistem utama pengelolaan ISP kita! Di desktop ini kita mengatur Network Control OLT, database pelanggan, tagihan, rekrutmen pegawai, dan pesan stok perangkat."
    ),
    STEP_4_FIRST_CALL(
        4,
        "Orderan Pelanggan Pertama",
        "Tekan Lanjutkan atau buka Orderan pertama untuk menangani permintaan pelanggan.",
        "Ada pelanggan pertama yang butuh pemasangan & servis WiFi! Terima panggilannya agar kita bisa langsung turun bekerja dan memperoleh pemasukan pertama."
    ),
    STEP_5_FIRST_SERVICE(
        5,
        "Servis / Pemasangan 3D Pertama",
        "Selesaikan minigame di Meja Servis 3D (gunakan Mode Belajar jika ingin latihan).",
        "Di meja servis 3D ini kita merakit router, menyambung kabel fiber, dan menguji kecepatan. Perhatikan indikator LED hijau agar kualitas servis mendapat nilai S!"
    ),
    STEP_6_PAYMENT(
        6,
        "Pembayaran & Struk Kasir",
        "Periksa Konter Kasir atau Struk resmi pembayaran pelanggan.",
        "Mantap! Setelah pekerjaan selesai, pelanggan membayar lewat Kasir (Tunai/QRIS) atau Transfer Bank yang bisa kita verifikasi langsung dan cetak struk resminya."
    ),
    STEP_7_END_DAY(
        7,
        "Penutupan Hari & Laporan",
        "Jam 17:00 kantor tutup otomatis menampilkan ringkasan untung-rugi harian.",
        "Setiap pukul 17:00 sore, kantor menampilkan Laporan Penutupan Harian. Kamu bisa memilih pulang istirahat keesokan hari atau lembur jika masih ada orderan mendesak."
    ),
    STEP_8_UPGRADE(
        8,
        "Upgrade Bisnis & Perangkat 3D",
        "Buka menu Upgrade NOC untuk melihat pratinjau 3D alat, dekorasi & perluasan kantor.",
        "Terakhir, gunakan profit perusahaan untuk upgrade alat servis, meja kerja, staf, armada kendaraan, dan memperluas kantor Nayrex Network! Ini modal bonus awal untukmu."
    ),
    COMPLETED(9, "Selesai", "", "")
}

enum class PreviewKind {
    FURNITURE,
    OFFICE_LEVEL,
    VEHICLE,
    HARDWARE_DEVICE
}

data class UpgradePreviewTarget(
    val id: String,
    val title: String,
    val subtitle: String,
    val kind: PreviewKind,
    val furnitureType: FurnitureType? = null,
    val officeLevel: OfficeLevel? = null,
    val vehicleType: VehicleType? = null,
    val hardwareName: String = "ROUTER",
    val tierFrom: Int = 1,
    val tierTo: Int = 2,
    val statsSummary: String = "",
    val benefitsSummary: String = "",
    val requirementSummary: String = "",
    val price: Long = 0L,
    val owned: Boolean = false
)

@Keep
data class CustomerComplaint(
    val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val message: String = "",
    val day: Int = 1,
    val isResolved: Boolean = false
)

@Keep
data class DailyFinanceSummary(
    val day: Int = 1,
    val revenue: Long = 0L,
    val expenses: Long = 0L,
    val overtimeCost: Long = 0L,
    val jobsCompleted: Int = 0,
    val jobsPending: Int = 0,
    val newComplaints: Int = 0,
    val avgSatisfaction: Int = 85,
    val serviceRevenue: Long = 0L,
    val subscriptionRevenue: Long = 0L,
    val stockExpense: Long = 0L,
    val staffAndPayrollExpense: Long = 0L,
    val billsAndTaxExpense: Long = 0L,
    val promoAndUpgradeExpense: Long = 0L,
    val perfectJobsToday: Int = 0,
    val staffJobsToday: Int = 0,
    val xpGainedToday: Int = 0
)

@Keep
data class DialogueChoice(
    val id: String = "",
    val label: String = "",
    val affectionDelta: Int = 0,
    val nextLine: String = "",
    val nextEmotion: String = "Tersenyum",
    val choiceTag: String = ""
)

@Keep
data class DialogueEntry(
    val speakerName: String = "",
    val speakerRole: String = "",
    val emotion: String = "Ramah",
    val text: String = "",
    val isPhoneCall: Boolean = false,
    val voiceType: String = "derrex", // derrex, customer_male, customer_female, tech
    val choices: List<DialogueChoice> = emptyList(),
    val portraitKey: String = "",
    val storyTag: String = ""
)

@Keep
data class HudButtonLayout(
    val id: String = "",
    val label: String = "",
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1.0f,
    val alpha: Float = 0.88f
)

@Keep
data class FieldSession(
    val jobId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val zone: ServiceZone = ServiceZone.PERKAMPUNGAN,
    val houseIndex: Int = 0,
    val stepIndex: Int = 0,
    val chosenSpot: String = "Ruang Tamu",
    val minigameIndex: Int = 0,
    val minigameScores: List<Int> = emptyList(),
    val stepScoresDetail: List<StepScoreBreakdown> = emptyList(),
    val greetedCustomer: Boolean = false,
    val isOfficeBenchRepair: Boolean = false,
    val isLearnMode: Boolean = false,
    val startTimeMs: Long = System.currentTimeMillis()
)

@Keep
data class GameState(
    val companyName: String = "Nayrex Network",
    val day: Int = 1,
    val dayOfMonth: Int = 1,
    val month: Int = 1,
    val year: Int = 2026,
    val minuteOfDay: Int = 8 * 60,
    val balance: Long = 10_000_000L,
    val openingBalanceToday: Long = 10_000_000L,
    val reputation: Int = 55,
    val companyXp: Int = 120,
    val technicianXp: Int = 0,
    val technicianStats: TechnicianStats = TechnicianStats(),
    val fatigue: Int = 10,
    val overtimeActive: Boolean = false,
    val showEndOfDayReport: Boolean = false,
    val tutorialCompleted: Boolean = false,
    val pcTier: Int = 1,
    val activeSlotId: String = "slot_1",
    val difficultyLabel: String = "Normal",
    val bandwidthCapacityMbps: Int = 250,
    val officeLevel: OfficeLevel = OfficeLevel.LEVEL_1,
    val wallAccentIndex: Int = 0,
    val branchCount: Int = 1,
    val unlockedZones: List<ServiceZone> = listOf(ServiceZone.PERKAMPUNGAN),
    val ownedVehicle: VehicleType = VehicleType.FOOT,
    val vehicleLogistics: VehicleLogisticsState = VehicleLogisticsState(),
    val weather: WeatherType = WeatherType.SUNNY,
    val activeOutageZone: ServiceZone? = null,
    val aiTier: AiTier = AiTier.NONE,
    val inventory: InventoryState = InventoryState(),
    val pendingShipments: List<StockShipment> = emptyList(),
    val arrivingShipments: List<StockShipment> = emptyList(),
    val furniture: List<PlacedFurniture> = defaultLevel1Furniture(),
    val packages: List<InternetPackage> = defaultPackages(),
    val customers: List<Customer> = defaultInitialCustomers(),
    val jobs: List<JobOrder> = defaultInitialJobs(),
    val employees: List<Employee> = emptyList(),
    val events: List<MarketEvent> = defaultInitialEvents(),
    val competitors: List<CompetitorIsp> = defaultCompetitors(),
    val transactions: List<TransactionRecord> = emptyList(),
    val bills: List<CompanyBill> = defaultInitialBills(),
    val complaints: List<CustomerComplaint> = emptyList(),
    val loan: LoanAccount = LoanAccount(),
    val todayRevenue: Long = 0L,
    val todayExpenses: Long = 0L,
    val todayJobsCompleted: Int = 0,
    val monthlyRevenue: Long = 0L,
    val monthlyExpenses: Long = 0L,
    val lastClosingSummary: DailyFinanceSummary? = null,
    val notifications: List<String> = listOf("Selamat datang di Nayrex Network! Tap Komputer, Meja Servis, atau Konter Kasir untuk mulai bekerja."),
    val phoneMessages: List<String> = listOf("Pak Budi (Perkampungan): Mas Derrex, rumah saya butuh pasang WiFi baru hari ini ya!"),
    val dailyChallengeTitle: String = "Selesaikan 2 Tiket Pelanggan Hari Ini",
    val dailyChallengeProgress: Int = 0,
    val dailyChallengeTarget: Int = 2,
    val dailyChallengeClaimed: Boolean = false,
    val weeklyJobsCompleted: Int = 0,
    val weeklyJobsTarget: Int = 8,
    val loyalCustomersCount: Int = 0,
    val unlockedAchievementIds: List<String> = emptyList(),
    val nanayQuest: NanayQuestState = NanayQuestState(),
    val eventPolicy: EventPolicyState = EventPolicyState(),
    val warrantyClaimsCount: Int = 0,
    val angryWalkOutsCount: Int = 0,
    val pickupDeliveryFee: Long = 25_000L,
    val gensetRentedDay: Int = 0,
    val waitingSeatLevel: Int = 1,
    val cameraZoomPref: Float = 1.0f,
    val cameraYawPref: Float = 0f,
    val cameraPanXPref: Float = 0f,
    val cameraPanZPref: Float = 0f,
    val isShopOpen: Boolean = true
) {
    val activeCustomersCount: Int get() = customers.count { it.status == CustomerStatus.ACTIVE || it.status == CustomerStatus.DUE_SOON }
    val usedBandwidthMbps: Int get() = customers.filter { it.status == CustomerStatus.ACTIVE || it.status == CustomerStatus.DUE_SOON }
        .sumOf { cust -> packages.firstOrNull { it.id == cust.packageId }?.bandwidthCost ?: 20 }
    val timeFormatted: String get() {
        val h = (minuteOfDay / 60).coerceIn(0, 23)
        val m = (minuteOfDay % 60).coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }
    val dayOfWeekLabel: String get() {
        val names = listOf("SENIN", "SELASA", "RABU", "KAMIS", "JUMAT", "SABTU", "MINGGU")
        return names[(day - 1).mod(7)]
    }
    val reputationTierLabel: String get() = when {
        reputation >= 90 -> "Legendaris"
        reputation >= 75 -> "Tepercaya"
        reputation >= 55 -> "Berkembang"
        else -> "Rintisan"
    }
    val companyLevelRank: Int get() = (officeLevel.level + (companyXp / 500)).coerceIn(1, 10)
    val technicianRank: TechnicianRank get() = TechnicianRank.fromXp(technicianXp)
    val dateFormatted: String get() {
        val months = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
        val mName = months.getOrElse((month - 1).coerceIn(0, 11)) { "Jan" }
        return "Hari $day • $dayOfMonth $mName $year"
    }
    val maxVehicleRouterCapacity: Int get() =
        ownedVehicle.baseRouterCapacity + (vehicleLogistics.cargoUpgradeLevel - 1) * (if (ownedVehicle == VehicleType.TECH_VAN) 4 else 2)
    val maxVehicleCableCapacity: Int get() =
        ownedVehicle.baseCableCapacity + (vehicleLogistics.cargoUpgradeLevel - 1) * (if (ownedVehicle == VehicleType.TECH_VAN) 6 else 3)
    val effectiveVehicleSpeedBoost: Float get() = when {
        ownedVehicle == VehicleType.FOOT -> 1.0f
        vehicleLogistics.fuelPercent <= 1f -> 0.85f
        else -> ownedVehicle.travelSpeedBoost + (vehicleLogistics.engineUpgradeLevel - 1) * 0.28f
    }
    val fuelBurnPerTripPct: Float get() = when (ownedVehicle) {
        VehicleType.FOOT -> 0f
        VehicleType.MOTORBIKE -> (16f - (vehicleLogistics.fuelTankLevel - 1) * 3f).coerceAtLeast(7f)
        VehicleType.TECH_VAN -> (22f - (vehicleLogistics.fuelTankLevel - 1) * 4f).coerceAtLeast(10f)
    }
    val estimatedFieldTravelMinutes: Int get() =
        (28f / (effectiveVehicleSpeedBoost * weather.movementMultiplier)).toInt().coerceIn(6, 55)
}

fun defaultLevel1Furniture(): List<PlacedFurniture> = listOf(
    PlacedFurniture("furn_pc_1", FurnitureType.PC_DESK, -1.9f, -1.9f, 0),
    PlacedFurniture("furn_bench_1", FurnitureType.REPAIR_BENCH, 2.2f, -1.8f, 0),
    PlacedFurniture("furn_rack_1", FurnitureType.SUPPLY_RACK, 0.2f, -2.5f, 0),
    PlacedFurniture("furn_cashier_1", FurnitureType.CASHIER_COUNTER, -1.35f, 1.35f, 90),
    PlacedFurniture("furn_wait_1", FurnitureType.WAITING_CHAIRS, -3.72f, 2.25f, 90),
    PlacedFurniture("furn_plant_1", FurnitureType.WALL_PLANT, 3.2f, -2.6f, 0)
)

fun defaultPackages(): List<InternetPackage> = listOf(
    InternetPackage("pkg_basic", "Nayrex Home 20M", 20, 185_000L, 250_000L, 20),
    InternetPackage("pkg_family", "Nayrex Family 50M", 50, 295_000L, 300_000L, 45),
    InternetPackage("pkg_pro", "Nayrex Biz 100M", 100, 520_000L, 450_000L, 85),
    InternetPackage("pkg_vip", "Nayrex Dedicated 300M", 300, 1_250_000L, 850_000L, 220)
)

fun defaultInitialCustomers(): List<Customer> = listOf(
    Customer(
        id = "cust_1",
        name = "Ibu Sari Wijaya",
        zone = ServiceZone.PERKAMPUNGAN,
        houseIndex = 0,
        packageId = "pkg_basic",
        installDay = 1,
        dueDayOfMonth = 3,
        monthlyFee = 185_000L,
        status = CustomerStatus.ACTIVE,
        satisfaction = 88,
        businessType = "Rumah Tangga",
        signalQuality = 91,
        lastPaidDay = 1,
        hasUnpaidBill = false
    ),
    Customer(
        id = "cust_2",
        name = "Warung Kopi Mas Rian",
        zone = ServiceZone.PERKAMPUNGAN,
        houseIndex = 1,
        packageId = "pkg_family",
        installDay = 1,
        dueDayOfMonth = 2,
        monthlyFee = 295_000L,
        status = CustomerStatus.DUE_SOON,
        satisfaction = 82,
        businessType = "Kedai Kopi",
        signalQuality = 86,
        lastPaidDay = 0,
        hasUnpaidBill = true
    )
)

fun defaultInitialJobs(): List<JobOrder> = listOf(
    JobOrder(
        id = "job_1",
        customerId = "cust_new_3",
        customerName = "Pak Budi Santoso",
        zone = ServiceZone.PERKAMPUNGAN,
        houseIndex = 2,
        type = JobType.NEW_INSTALL,
        packageId = "pkg_basic",
        issueSummary = "Pasang WiFi baru paket Nayrex Home 20M di ruang tamu.",
        minigameSequence = listOf(
            MinigameType.ROUTER_ASSEMBLY,
            MinigameType.CONNECTOR_CRIMP,
            MinigameType.CABLE_CONNECTION,
            MinigameType.NETWORK_CONFIG,
            MinigameType.INTERNET_TESTING
        ),
        requiredRouters = 1,
        requiredCables = 1,
        requiredConnectors = 2,
        rewardFee = 435_000L,
        difficulty = 1,
        deadlineDay = 2,
        customInstallFee = 250_000L,
        customMonthlyFee = 185_000L,
        deviceCondition = DeviceCondition.NORMAL,
        locationType = FieldLocationType.SIMPLE_HOUSE
    ),
    JobOrder(
        id = "job_2",
        customerId = "cust_2",
        customerName = "Warung Kopi Mas Rian",
        zone = ServiceZone.PERKAMPUNGAN,
        houseIndex = 1,
        type = JobType.SERVICE_REPAIR,
        packageId = "pkg_family",
        issueSummary = "Router kotor berdebu, kapasitor drop & kabel fiber putus terkena hujan.",
        minigameSequence = listOf(
            MinigameType.CUSTOMER_COMPLAINT,
            MinigameType.ROUTER_TROUBLESHOOTING,
            MinigameType.CLEANING_DUST,
            MinigameType.PCB_DIAGNOSTIC,
            MinigameType.MULTIMETER_QUIZ,
            MinigameType.COMPONENT_REPLACE,
            MinigameType.SOLDERING,
            MinigameType.FIBER_MAINTENANCE,
            MinigameType.INTERNET_TESTING
        ),
        requiredRouters = 0,
        requiredCables = 1,
        requiredConnectors = 1,
        rewardFee = 295_000L,
        difficulty = 1,
        deadlineDay = 2,
        deviceCondition = DeviceCondition.FAULTY_COMPONENT,
        locationType = FieldLocationType.WARUNG_SHOP
    )
)

fun defaultInitialEvents(): List<MarketEvent> = listOf(
    MarketEvent(
        id = "evt_1",
        title = "Harga Router Naik 25%",
        description = "Kenaikan bea komponen membuat harga router supplier naik 25%.",
        impactType = EventImpactType.ROUTER_PRICE_UP,
        startDay = 3,
        endDay = 5,
        priceDeltaPct = 25,
        demandDeltaPct = 0
    ),
    MarketEvent(
        id = "evt_2",
        title = "Promo Besar Pemasangan",
        description = "Permintaan pasang WiFi baru meningkat 35% di seluruh area.",
        impactType = EventImpactType.DEMAND_SURGE,
        startDay = 6,
        endDay = 8,
        priceDeltaPct = 0,
        demandDeltaPct = 35
    )
)

fun defaultCompetitors(): List<CompetitorIsp> = listOf(
    CompetitorIsp("comp_1", "MegaNet Fiber", 210_000L, 30, 76, 52, "Diskon 15% Bulan Pertama", false),
    CompetitorIsp("comp_2", "KilatWiFi", 175_000L, 20, 65, 38, "Gratis Kabel 30m", false),
    CompetitorIsp("comp_3", "BintangLink", 340_000L, 75, 84, 29, "Free Dual-Band Mesh", false)
)

fun defaultInitialBills(): List<CompanyBill> = listOf(
    CompanyBill("bill_upstream", "Bandwidth Upstream Tier-1", "Jaringan", 850_000L, dueDay = 4),
    CompanyBill("bill_electric", "Tagihan Listrik Kantor", "Utilitas", 320_000L, dueDay = 5),
    CompanyBill("bill_rent", "Sewa Kantor Nayrex", "Properti", 1_500_000L, dueDay = 7)
)

fun formatRupiah(amount: Long): String {
    val absVal = kotlin.math.abs(amount)
    val s = absVal.toString().reversed().chunked(3).joinToString(".").reversed()
    return if (amount < 0) "-Rp $s" else "Rp $s"
}
