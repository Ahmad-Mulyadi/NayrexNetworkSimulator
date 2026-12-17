package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

private val Context.settingsDataStore by preferencesDataStore(name = "nayrex_settings")

@Keep
@IgnoreExtraProperties
data class CloudSaveSlot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotName: String = "Autosave",
    val companyName: String = "Nayrex Network",
    val day: Long = 1L,
    val month: Long = 1L,
    val year: Long = 2026L,
    val balance: Long = 10_000_000L,
    val reputation: Long = 55L,
    val officeLevel: Long = 1L,
    val activeCustomers: Long = 0L,
    val employeesCount: Long = 0L,
    val stateJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
data class LocalSaveSlot(
    val id: String,
    val slotName: String,
    val companyName: String,
    val day: Long,
    val balance: Long,
    val activeCustomers: Int,
    val updatedAtMillis: Long,
    val stateJson: String,
    val difficultyLabel: String = "Normal",
    val officeLevel: Int = 1,
    val reputation: Int = 55,
    val completedJobs: Int = 0
)

@Keep
data class UserSettings(
    val voiceVolume: Float = 0.85f,
    val sfxVolume: Float = 0.80f,
    val musicVolume: Float = 0.70f,
    val ambienceVolume: Float = 0.70f,
    val graphicsQuality: Int = 2, // 0=Rendah, 1=Sedang, 2=Tinggi
    val targetFps: Int = 60,       // 60 or 30
    val hapticsEnabled: Boolean = true,
    val showTutorialHints: Boolean = true,
    val language: String = "id",
    val hudLayoutJson: String = ""
)

class SaveRepository(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        appContext = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val gameStateAdapter = moshi.adapter(GameState::class.java)
    private val localSaveSlotAdapter = moshi.adapter(LocalSaveSlot::class.java)
    private val localSaveFile: File get() = File(appContext.filesDir, "nayrex_autosave.json")
    private val localSlotsDir: File
        get() = File(appContext.filesDir, "local_saves").apply { if (!exists()) mkdirs() }

    private object PrefKeys {
        val VOICE_VOL = floatPreferencesKey("voice_volume")
        val SFX_VOL = floatPreferencesKey("sfx_volume")
        val MUSIC_VOL = floatPreferencesKey("music_volume")
        val AMBIENCE_VOL = floatPreferencesKey("ambience_volume")
        val GRAPHICS = intPreferencesKey("graphics_quality")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val HINTS = booleanPreferencesKey("show_tutorial_hints")
        val LANGUAGE = stringPreferencesKey("app_language")
        val HUD_LAYOUT = stringPreferencesKey("hud_layout_json")
    }

    fun hasLocalSave(): Boolean = localSaveFile.exists() && localSaveFile.length() > 10

    suspend fun saveLocal(state: GameState): Result<String> = withContext(Dispatchers.IO) {
        try {
            val json = gameStateAdapter.toJson(state)
            localSaveFile.writeText(json)
            val slotKey = state.activeSlotId.ifBlank { "slot_1" }
            val slotTitle = when (slotKey) {
                "slot_1" -> "Slot 1"
                "slot_2" -> "Slot 2"
                "slot_3" -> "Slot 3"
                else -> "Autosave Otomatis"
            }
            saveLocalSlotInternal(slotKey, slotTitle, state, json)
            Result.success(json)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SaveRepo", "Local save failed", e)
            Result.failure(e)
        }
    }

    suspend fun saveLocalSlot(slotId: String, slotName: String, state: GameState): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val json = gameStateAdapter.toJson(state)
                saveLocalSlotInternal(slotId, slotName, state, json)
                localSaveFile.writeText(json)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SaveRepo", "Local slot save failed", e)
                Result.failure(e)
            }
        }

    private fun saveLocalSlotInternal(slotId: String, slotName: String, state: GameState, json: String) {
        val safeId = slotId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { "slot_1" }
        val slot = LocalSaveSlot(
            id = safeId,
            slotName = slotName.ifBlank { "Local Save" },
            companyName = state.companyName,
            day = state.day.toLong(),
            balance = state.balance,
            activeCustomers = state.activeCustomersCount,
            updatedAtMillis = System.currentTimeMillis(),
            stateJson = json,
            difficultyLabel = state.difficultyLabel,
            officeLevel = state.officeLevel.level,
            reputation = state.reputation,
            completedJobs = state.technicianStats.completedCount
        )
        File(localSlotsDir, "$safeId.json").writeText(localSaveSlotAdapter.toJson(slot))
    }

    suspend fun listLocalSlots(): List<LocalSaveSlot> = withContext(Dispatchers.IO) {
        try {
            localSlotsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.mapNotNull { file ->
                    try {
                        localSaveSlotAdapter.fromJson(file.readText())
                    } catch (_: Exception) {
                        null
                    }
                }
                ?.sortedByDescending { it.updatedAtMillis }
                ?: emptyList()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SaveRepo", "List local slots failed", e)
            emptyList()
        }
    }

    suspend fun deleteLocalSlot(slotId: String): Boolean = withContext(Dispatchers.IO) {
        val safeId = slotId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val file = File(localSlotsDir, "$safeId.json")
        val deleted = if (file.exists()) file.delete() else false
        if (safeId == "slot_autosave" && localSaveFile.exists()) {
            localSaveFile.delete()
        }
        deleted
    }

    suspend fun loadLocal(): GameState? = withContext(Dispatchers.IO) {
        try {
            if (!localSaveFile.exists()) return@withContext null
            val json = localSaveFile.readText()
            gameStateAdapter.fromJson(json)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SaveRepo", "Local load failed", e)
            null
        }
    }

    fun deserializeState(json: String): GameState? = try {
        gameStateAdapter.fromJson(json)
    } catch (e: Exception) {
        Log.e("SaveRepo", "Deserialize failed", e)
        null
    }

    fun serializeState(state: GameState): String = gameStateAdapter.toJson(state)

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Harus login Google sebelum sinkronisasi cloud.")
    }

    fun observeCloudSaves(userId: String): Flow<List<CloudSaveSlot>> = flow {
        val uid = auth.currentUser?.uid
        if (userId.isBlank() || uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/save_slots"
        emitAll(
            db.collection("users").document(uid).collection("save_slots")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSaveSlot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncSaveToCloud(
        slotId: String,
        slotName: String,
        state: GameState
    ): Result<Unit> {
        val safeSlotId = slotId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { "slot_autosave" }
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/save_slots/$safeSlotId"
        return try {
            val uid = requireUserId()
            val json = withContext(Dispatchers.Default) { serializeState(state) }
            require(json.length <= 650_000) { "Ukuran save melebihi batas cloud." }

            val docRef = db.collection("users").document(uid)
                .collection("save_slots").document(safeSlotId)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mapOf(
                    "slotName" to slotName.take(60).ifBlank { "Autosave" },
                    "companyName" to state.companyName.take(60).ifBlank { "Nayrex Network" },
                    "day" to state.day.coerceIn(1, 100_000),
                    "month" to state.month.coerceIn(1, 12),
                    "year" to state.year.coerceIn(2020, 2200),
                    "balance" to state.balance.coerceIn(-10_000_000_000L, 1_000_000_000_000L),
                    "reputation" to state.reputation.coerceIn(0, 100),
                    "officeLevel" to state.officeLevel.level.coerceIn(1, 5),
                    "activeCustomers" to state.activeCustomersCount.coerceIn(0, 100_000),
                    "employeesCount" to state.employees.size.coerceIn(0, 1000),
                    "stateJson" to json,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "slotName" to slotName.take(60).ifBlank { "Autosave" },
                    "companyName" to state.companyName.take(60).ifBlank { "Nayrex Network" },
                    "day" to state.day.coerceIn(1, 100_000),
                    "month" to state.month.coerceIn(1, 12),
                    "year" to state.year.coerceIn(2020, 2200),
                    "balance" to state.balance.coerceIn(-10_000_000_000L, 1_000_000_000_000L),
                    "reputation" to state.reputation.coerceIn(0, 100),
                    "officeLevel" to state.officeLevel.level.coerceIn(1, 5),
                    "activeCustomers" to state.activeCustomersCount.coerceIn(0, 100_000),
                    "employeesCount" to state.employees.size.coerceIn(0, 1000),
                    "stateJson" to json,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudSave(slotId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/save_slots/$slotId"
        return try {
            val uid = requireUserId()
            require(slotId.isNotBlank()) { "Slot ID kosong" }
            val docRef = db.collection("users").document(uid).collection("save_slots").document(slotId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    val userSettingsFlow: Flow<UserSettings> = appContext.settingsDataStore.data.map { prefs ->
        UserSettings(
            voiceVolume = prefs[PrefKeys.VOICE_VOL] ?: 0.85f,
            sfxVolume = prefs[PrefKeys.SFX_VOL] ?: 0.80f,
            musicVolume = prefs[PrefKeys.MUSIC_VOL] ?: 0.70f,
            ambienceVolume = prefs[PrefKeys.AMBIENCE_VOL] ?: 0.70f,
            graphicsQuality = prefs[PrefKeys.GRAPHICS] ?: 2,
            targetFps = prefs[PrefKeys.TARGET_FPS] ?: 60,
            hapticsEnabled = prefs[PrefKeys.HAPTICS] ?: true,
            showTutorialHints = prefs[PrefKeys.HINTS] ?: true,
            language = prefs[PrefKeys.LANGUAGE] ?: "id",
            hudLayoutJson = prefs[PrefKeys.HUD_LAYOUT] ?: ""
        )
    }

    suspend fun updateSettings(newSettings: UserSettings) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[PrefKeys.VOICE_VOL] = newSettings.voiceVolume.coerceIn(0f, 1f)
            prefs[PrefKeys.SFX_VOL] = newSettings.sfxVolume.coerceIn(0f, 1f)
            prefs[PrefKeys.MUSIC_VOL] = newSettings.musicVolume.coerceIn(0f, 1f)
            prefs[PrefKeys.AMBIENCE_VOL] = newSettings.ambienceVolume.coerceIn(0f, 1f)
            prefs[PrefKeys.GRAPHICS] = newSettings.graphicsQuality.coerceIn(0, 3)
            prefs[PrefKeys.TARGET_FPS] = if (newSettings.targetFps <= 30) 30 else 60
            prefs[PrefKeys.HAPTICS] = newSettings.hapticsEnabled
            prefs[PrefKeys.HINTS] = newSettings.showTutorialHints
            prefs[PrefKeys.LANGUAGE] = newSettings.language
        }
    }

    suspend fun saveHudLayout(json: String) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[PrefKeys.HUD_LAYOUT] = json
        }
    }
}
