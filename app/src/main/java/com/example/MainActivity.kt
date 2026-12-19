package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.NayrexAiService
import com.example.audio.VoiceAndAudioManager
import com.example.data.CrashGuard
import com.example.data.SaveRepository
import com.example.firebase.configureAppCheck
import com.example.ui.NayrexGameRoot
import com.example.ui.theme.NayrexNetworkTheme
import com.example.ui.theme.NayrexObsidian
import com.example.viewmodel.GameViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashGuard.install(applicationContext)
        com.example.engine3d.GlbAssetRegistry.init(applicationContext)
        // STEP 1: Mandatory App Check configuration before Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NayrexNetworkTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = NayrexObsidian
                ) {
                    AppContent()
                }
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val uid = currentUser?.uid.orEmpty()
    key(uid) {
        val vm: GameViewModel = viewModel(
            key = uid.ifBlank { "local_guest" },
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    GameViewModel(
                        saveRepository = SaveRepository(app.applicationContext, db),
                        aiService = NayrexAiService(),
                        audioManager = VoiceAndAudioManager(app.applicationContext),
                        currentUserId = uid
                    )
                }
            }
        )
        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, vm) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                when (event) {
                    androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                    androidx.lifecycle.Lifecycle.Event.ON_STOP -> vm.setAppPaused(true)
                    androidx.lifecycle.Lifecycle.Event.ON_RESUME -> vm.setAppPaused(false)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        NayrexGameRoot(vm = vm)
    }
}
