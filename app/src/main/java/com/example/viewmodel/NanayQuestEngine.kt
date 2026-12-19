package com.example.viewmodel

import com.example.model.*
import kotlin.random.Random

object NanayQuestEngine {

    const val NANAY_NPC_ID = "npc_nanay"
    const val NANAY_NAME = "Nanay"
    const val MIN_FIRST_CHAPTER_DAY = 15
    const val MAX_FIRST_CHAPTER_DAY = 38
    const val WEDDING_BUDGET_COST = 3_500_000L

    val weddingVenueOptions = listOf(
        "Taman Kota Nayrex",
        "Aula Serbaguna Nusantara",
        "Halaman Kantor Nayrex Network"
    )

    val weddingInviteTargets = listOf(
        "Keluarga & Orang Tua",
        "Tim Teknisi & Pegawai Nayrex",
        "Pelanggan Setia Sekitar"
    )

    fun initNanayScheduleForNewSave(seed: Long): NanayQuestState {
        val safeSeed = if (seed == 0L) 73915241L else seed
        val rng = Random(safeSeed)
        val firstDay = rng.nextInt(MIN_FIRST_CHAPTER_DAY, MAX_FIRST_CHAPTER_DAY + 1)
        return NanayQuestState(
            scheduleSeed = safeSeed,
            chapter1ScheduledDay = firstDay,
            nextVisitScheduledDay = firstDay,
            highestCompletedChapter = 0,
            relationshipStage = NanayRelationshipStage.STRANGER,
            affection = 0,
            meetingsCount = 0,
            isSecretDiscovered = false
        )
    }

    fun ensureScheduleInitialized(st: GameState, fallbackSeed: Long): NanayQuestState {
        val q = st.nanayQuest
        if (q.scheduleSeed != 0L && q.chapter1ScheduledDay >= MIN_FIRST_CHAPTER_DAY) return q
        val safeSeed = if (fallbackSeed == 0L) (st.day * 9973L + st.balance + 424242L) else fallbackSeed
        val rng = Random(safeSeed)
        val firstDay = maxOf(MIN_FIRST_CHAPTER_DAY, st.day + rng.nextInt(10, 22))
            .coerceAtMost(maxOf(MAX_FIRST_CHAPTER_DAY, st.day + 22))
        return q.copy(
            scheduleSeed = safeSeed,
            chapter1ScheduledDay = firstDay,
            nextVisitScheduledDay = if (q.nextVisitScheduledDay <= 0) firstDay else q.nextVisitScheduledDay
        )
    }

    fun scheduleNextChapterDay(currentDay: Int, seed: Long, nextChapter: Int): Int {
        val rng = Random(seed xor (nextChapter * 7919L + currentDay * 131L))
        val gap = when (nextChapter) {
            2 -> rng.nextInt(4, 8)
            3 -> rng.nextInt(5, 10)
            4 -> rng.nextInt(5, 9)
            5 -> rng.nextInt(4, 8)
            6 -> rng.nextInt(5, 9)
            else -> rng.nextInt(2, 5)
        }
        return currentDay + gap
    }

    fun canStartChapter(st: GameState, chapter: Int): Boolean {
        val q = st.nanayQuest
        return when (chapter) {
            1 -> q.highestCompletedChapter == 0
            2 -> q.highestCompletedChapter >= 1 && q.meetingsCount >= 1
            3 -> q.highestCompletedChapter >= 2 && q.meetingsCount >= 2 && q.affection >= 22
            4 -> q.highestCompletedChapter >= 3 && q.meetingsCount >= 4 && q.affection >= 48
            5 -> q.highestCompletedChapter >= 4 &&
                q.relationshipStage.ordinal >= NanayRelationshipStage.CRUSH.ordinal &&
                q.affection >= 62
            6 -> q.highestCompletedChapter >= 5 &&
                q.relationshipStage == NanayRelationshipStage.DATING &&
                q.affection >= 80 &&
                (st.officeLevel.level >= 2 || st.customers.size >= 4 || st.reputation >= 65)
            else -> false
        }
    }

    fun nextEligibleChapter(st: GameState): Int {
        val next = st.nanayQuest.highestCompletedChapter + 1
        return if (next in 1..6 && canStartChapter(st, next)) next else 0
    }

    fun outfitVariantForState(q: NanayQuestState, activity: NanayActivityMode): String = when {
        activity == NanayActivityMode.WEDDING_CEREMONY -> "wedding"
        q.highestCompletedChapter >= 5 || q.isMarried -> "partner"
        else -> "casual"
    }

    fun createNanayAgent(
        hw: Float,
        doorZ: Float,
        carryingRouter: Boolean,
        outfitVariant: String,
        activity: NanayActivityMode
    ): NpcCustomerAgent = NpcCustomerAgent(
        id = NANAY_NPC_ID,
        name = NANAY_NAME,
        isFemale = true,
        shirtIndex = 4,
        hairIndex = 2,
        state = NpcState.ARRIVING,
        x = -hw - 1.55f,
        z = doorZ,
        yaw = 90f,
        carryingRouter = carryingRouter,
        paymentMethod = PaymentMethod.QRIS,
        amountDue = 225_000L,
        intentRepair = carryingRouter,
        outfitStyle = NpcOutfitStyle.CASUAL,
        ageGroup = NpcAgeGroup.ADULT,
        heightFactor = 0.96f,
        isSpeaking = false,
        isNanaySpecial = true,
        nanayActivity = activity,
        nanayOutfitVariant = outfitVariant
    )

    fun buildChapterDialogueSequence(
        st: GameState,
        chapter: Int,
        cashierName: String?
    ): List<DialogueEntry> {
        val list = mutableListOf<DialogueEntry>()
        if (cashierName != null && chapter == 1) {
            list += DialogueEntry(
                speakerName = cashierName,
                speakerRole = "Admin Kasir Nayrex",
                emotion = "Ramah",
                text = "Mas Derrex, ada pelanggan bernama Kak Nanay di konter depan. Katanya beliau ingin langsung berkonsultasi servis WiFi dengan Mas Derrex.",
                voiceType = "customer_female",
                portraitKey = "kasir"
            )
        }

        when (chapter) {
            1 -> {
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Pelanggan WiFi",
                    emotion = "Ramah",
                    text = "Halo Mas Derrex! Saya Nanay, tinggal tak jauh dari sini. Router di rumah saya belakangan sering putus-nyambung, padahal saya dengar servis di Nayrex Network paling teliti.",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Pelanggan WiFi",
                    emotion = "Penasaran",
                    text = "Ngomong-ngomong, bengkel ISP-nya rapi banget ya, Mas? Kalau Mas Derrex tidak keberatan, boleh saya titip cek router saya hari ini?",
                    voiceType = "customer_female",
                    portraitKey = "nanay",
                    storyTag = "ch1_greeting",
                    choices = listOf(
                        DialogueChoice(
                            id = "ch1_warm",
                            label = "Tentu Kak Nanay! Duduk santai dulu, biar saya periksa teliti.",
                            affectionDelta = 12,
                            nextEmotion = "Tersenyum",
                            nextLine = "Wah terima kasih banyak, Mas Derrex! Orangnya ramah banget. Saya tunggu kabar hasilnya ya!"
                        ),
                        DialogueChoice(
                            id = "ch1_pro",
                            label = "Siap, router akan kami cek dari PCB sampai redaman optiknya.",
                            affectionDelta = 8,
                            nextEmotion = "Kagum",
                            nextLine = "Keren, benar-benar teknisi profesional! Pantas pelanggan Nayrex banyak yang betah."
                        )
                    )
                )
            }
            2 -> {
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Pelanggan Tetap",
                    emotion = "Ceria",
                    text = "Hai Mas Derrex, ketemu lagi! Kali ini cuma kabel patch cord rumah saya yang sedikit longgar. Sejak servis kemarin, internet di rumah jadi stabil banget lho.",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Pelanggan Tetap",
                    emotion = "Hangat",
                    text = "Saya sering perhatikan Mas Derrex kerja sampai sore demi warga sekitar. Dari mana sih awalnya bisa punya ide buka Nayrex Network begini?",
                    voiceType = "customer_female",
                    portraitKey = "nanay",
                    storyTag = "ch2_routine",
                    choices = listOf(
                        DialogueChoice(
                            id = "ch2_share",
                            label = "Mulai dari ruangan kecil & obeng seadanya, biar kampung punya akses cepat.",
                            affectionDelta = 15,
                            nextEmotion = "Terharu",
                            nextLine = "Salut banget dengernya, Derrex. Jarang ada anak muda yang sefokus dan setulus kamu membangun usaha."
                        ),
                        DialogueChoice(
                            id = "ch2_humble",
                            label = "Masih banyak yang harus dibenahi kok, Nanay juga sering mampir kasih semangat.",
                            affectionDelta = 13,
                            nextEmotion = "Tersenyum",
                            nextLine = "Haha, kalau gitu saya bakal sering-sering mampir buat ngecek perkembangan kantor ini ya!"
                        )
                    )
                )
            }
            3 -> {
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Pelanggan Spesial",
                    emotion = "Tersenyum",
                    text = "Pagi menuju siang, Derrex! Hari ini router saya sehat kok—saya sengaja mampir mau tambah perangkat extender sekaligus bawain kopi hangat dan camilan buat kamu dan tim.",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Pelanggan Spesial",
                    emotion = "Perhatian",
                    text = "Jangan keseringan lembur tanpa minum ya. Kamu kelihatan capek habis ngurus gangguan jaringan kemarin.",
                    voiceType = "customer_female",
                    portraitKey = "nanay",
                    storyTag = "ch3_snacks",
                    choices = listOf(
                        DialogueChoice(
                            id = "ch3_sweet",
                            label = "Wah makasih banget, Nanay! Kopi dari kamu pas banget balikin energi.",
                            affectionDelta = 18,
                            nextEmotion = "Salah Tingkah",
                            nextLine = "Sama-sama, Derrex... senang lihat kamu bisa senyum santai sebentar di tengah kerjaan."
                        ),
                        DialogueChoice(
                            id = "ch3_team",
                            label = "Terima kasih perhatiannya, Nanay. Anak-anak kantor pasti senang juga!",
                            affectionDelta = 14,
                            nextEmotion = "Tersenyum",
                            nextLine = "Iya dong, kalian semua tim hebat. Kapan-kapan kalau kantor lagi sepi, kita ngobrol lagi ya."
                        )
                    )
                )
            }
            4 -> {
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Teman Dekat",
                    emotion = "Malu-malu",
                    text = "Derrex... boleh minta waktumu sebentar di konter? Sebenarnya akhir-akhir ini aku sering cari-cari alasan ke kantor Nayrex bukan cuma karena urusan WiFi.",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Teman Dekat",
                    emotion = "Tulus",
                    text = "Aku kagum lihat cara kamu berjuang membangun Nayrex Network dari nol, selalu sabar melayani pelanggan. Sejujurnya... aku nyaman banget tiap kali ngobrol sama kamu, Derrex.",
                    voiceType = "customer_female",
                    portraitKey = "nanay",
                    storyTag = "ch4_confession",
                    choices = listOf(
                        DialogueChoice(
                            id = "ch4_accept",
                            label = "Aku juga merasakan hal yang sama, Nanay. Kantor ini selalu lebih hidup saat kamu datang.",
                            affectionDelta = 20,
                            nextEmotion = "Bahagia",
                            nextLine = "Beneran, Derrex? Rasanya lega sekali mendengarnya... mulai hari ini, izinkan aku menemani langkahmu lebih dekat ya."
                        ),
                        DialogueChoice(
                            id = "ch4_gentle",
                            label = "Terima kasih sudah jujur, Nanay. Ayo kita jalani pelan-pelan dengan serius.",
                            affectionDelta = 16,
                            nextEmotion = "Tersenyum",
                            nextLine = "Pelan-pelan tapi pasti... itu sangat cocok dengan sifatmu, Derrex. Aku tunggu perjalanan kita selanjutnya."
                        )
                    )
                )
            }
            5 -> {
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Rekan Terdekat",
                    emotion = "Bersemangat",
                    text = "Halo Derrex! Aku lihat Nayrex Network makin ramai dan orderan tiap hari makin padat. Aku punya pengalaman administrasi, pembukuan, dan layanan pelanggan.",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Calon Pendamping Bisnis",
                    emotion = "Tersenyum",
                    text = "Kalau kamu setuju, aku mau ikut bantu operasional harian kantor—rapikan tagihan, cek stok di rak, dan sambut pelanggan saat kamu turun ke lapangan!",
                    voiceType = "customer_female",
                    portraitKey = "nanay",
                    storyTag = "ch5_partner",
                    choices = listOf(
                        DialogueChoice(
                            id = "ch5_welcome",
                            label = "Dengan senang hati, Nanay! Nayrex Network butuh sentuhanmu di kantor.",
                            affectionDelta = 16,
                            nextEmotion = "Bangga",
                            nextLine = "Yes! Mulai sekarang kamu bisa andalkan aku di meja admin, rak stok, dan konter depan kapan pun aku mampir!"
                        ),
                        DialogueChoice(
                            id = "ch5_care",
                            label = "Boleh banget, asal jangan sampai kelelahan juga ya. Kita bagi tugas bareng!",
                            affectionDelta = 18,
                            nextEmotion = "Terharu",
                            nextLine = "Kamu selalu mikirin aku duluan. Kita bangun Nayrex Network bareng-bareng sampai makin besar ya!"
                        )
                    )
                )
            }
            else -> {
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Pasangan Derrex",
                    emotion = "Penuh Harap",
                    text = "Derrex, lihat deh perkembangan Nayrex Network sekarang—kantor makin rapi, pelanggan percaya, dan kita selalu saling menguatkan.",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
                list += DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Pasangan Derrex",
                    emotion = "Terharu",
                    text = "Rasanya kita sudah siap melangkah ke jenjang pernikahan. Kamu bisa atur tanggal, lokasi acara, undangan tim & pelanggan lewat Kontak Rexme ya, Sayang!",
                    voiceType = "customer_female",
                    portraitKey = "nanay",
                    storyTag = "ch6_proposal",
                    choices = listOf(
                        DialogueChoice(
                            id = "ch6_yes",
                            label = "Ayo kita siapkan pernikahan kita, Nanay! Aku siapkan semua lewat Rexme.",
                            affectionDelta = 15,
                            nextEmotion = "Bahagia",
                            nextLine = "Aku bahagia banget, Derrex! Buka aplikasi Kontak di HP Rexme untuk pilih hari, lokasi, dan undangan pernikahan kita!"
                        ),
                        DialogueChoice(
                            id = "ch6_promise",
                            label = "Semua jerih payahku memang untuk masa depan kita. Ayo wujudkan hari bahagia itu!",
                            affectionDelta = 15,
                            nextEmotion = "Bahagia",
                            nextLine = "Terima kasih, Derrex. Aku tidak sabar merayakan hari spesial bersama tim Nayrex dan keluarga!"
                        )
                    )
                )
            }
        }
        return list
    }

    fun buildCasualVisitDialogue(st: GameState): Pair<String, List<DialogueEntry>> {
        val q = st.nanayQuest
        val hour = st.minuteOfDay / 60
        val pendingJobs = st.jobs.count { it.status != JobStatus.COMPLETED }
        val lowStock = st.inventory.routers <= 1 || st.inventory.fiberCables <= 1
        val isAnniversary = q.isMarried && q.marriedDay > 0 && (st.day - q.marriedDay) > 0 &&
            (st.day - q.marriedDay) % 30 == 0 && q.anniversaryDayLastCelebrated != st.day

        val candidates = mutableListOf<Pair<String, List<DialogueEntry>>>()

        if (isAnniversary) {
            val months = ((st.day - q.marriedDay) / 30).coerceAtLeast(1)
            return "anniversary_m$months" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Istri & Partner Nayrex",
                    emotion = "Romantis",
                    text = "Selamat hari jadi pernikahan kita ke-$months bulan, Derrex! Tak terasa dari dulu cuma datang servis router, sekarang kita membangun hidup & Nayrex Network bersama.",
                    voiceType = "customer_female",
                    portraitKey = "nanay",
                    storyTag = "anniversary",
                    choices = listOf(
                        DialogueChoice(
                            id = "anniv_celebrate",
                            label = "Terima kasih selalu menemani dari nol hingga sukses, Sayang!",
                            affectionDelta = 5,
                            nextEmotion = "Bahagia",
                            nextLine = "Selamanya sama-sama ya, Derrex! Hari ini aku bantu bereskan tagihan & pelanggan biar kamu tidak kecapekan."
                        )
                    )
                )
            )
        }

        if (st.weather == WeatherType.RAINY || st.weather == WeatherType.STORM) {
            candidates += "weather_${st.weather.name}" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = q.relationshipStage.label,
                    emotion = "Perhatian",
                    text = "Di luar lagi ${st.weather.label.lowercase()}, Derrex. Kalau harus turun ke ODP atau rumah warga, pakai jas hujan dan hati-hati jalan licin ya!",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
            )
        }
        if (pendingJobs >= 3) {
            candidates += "busy_jobs_${pendingJobs.coerceAtMost(5)}" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = q.relationshipStage.label,
                    emotion = "Menyemangati",
                    text = "Wah tiket pekerjaan lagi banyak ya ($pendingJobs orderan aktif)! Tetap fokus satu per satu, reputasi Nayrex Network pasti makin melesat.",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
            )
        }
        if (lowStock) {
            candidates += "low_stock" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = q.relationshipStage.label,
                    emotion = "Teliti",
                    text = "Aku sempat lihat rak stok tadi, router atau kabel fiber mulai menipis lho, Derrex. Jangan lupa pesan stok di Nayrex OS sebelum orderan baru masuk!",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
            )
        }
        if (hour < 11) {
            candidates += "morning_${q.relationshipStage.name}" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = q.relationshipStage.label,
                    emotion = "Ceria",
                    text = if (q.isMarried) {
                        "Selamat pagi, Suamiku! Semangat pagi ini ya—kantor sudah wangi rapi, siap menyambut pelanggan pertama Nayrex Network."
                    } else {
                        "Selamat pagi, Derrex! Pagi-pagi gini suasana bengkel selalu terasa produktif. Sudah sarapan belum sebelum mulai servis?"
                    },
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
            )
        } else if (hour >= 15) {
            candidates += "afternoon_${q.relationshipStage.name}" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = q.relationshipStage.label,
                    emotion = "Hangat",
                    text = if (q.isMarried) {
                        "Sebentar lagi tutup shift sore ya, Sayang. Nanti setelah rekap Buku Kas selesai, kita pulang bareng dan istirahat."
                    } else {
                        "Sudah sore nih, Derrex. Hebat sekali kamu bisa menjaga layanan pelanggan tetap stabil sepanjang hari."
                    },
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
            )
        }
        if (q.isMarried) {
            candidates += "married_business_${st.officeLevel.level}" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = "Istri & Partner Nayrex",
                    emotion = "Bangga",
                    text = "Pelanggan kita sekarang sudah ${st.activeCustomersCount} aktif dengan reputasi ${st.reputationTierLabel}! Aku bangga sekali menjadi bagian dari keluarga Nayrex Network.",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
            )
        } else if (q.relationshipStage.ordinal >= NanayRelationshipStage.FRIEND.ordinal) {
            candidates += "midday_chat_${st.day % 3}" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = q.relationshipStage.label,
                    emotion = "Tersenyum",
                    text = "Senang lihat meja kerja dan bengkel Nayrex terus berkembang. Kalau ada yang perlu kubantu di kasir atau rak stok, bilang saja ya, Derrex!",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
            )
        } else {
            candidates += "friendly_checkin_${st.day % 2}" to listOf(
                DialogueEntry(
                    speakerName = "Nanay",
                    speakerRole = q.relationshipStage.label,
                    emotion = "Ramah",
                    text = "Halo Mas Derrex! Kebetulan lewat depan kantor Nayrex, jadi sekalian menyapa. WiFi di rumah lancar jaya sejak diservis kemarin!",
                    voiceType = "customer_female",
                    portraitKey = "nanay"
                )
            )
        }

        val chosen = candidates.firstOrNull { it.first != q.lastSpokenContextKey } ?: candidates.first()
        return chosen
    }
}
