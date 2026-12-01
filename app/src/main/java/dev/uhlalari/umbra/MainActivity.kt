package dev.uhlalari.umbra

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.uhlalari.umbra.core.audio.SoundEngine
import dev.uhlalari.umbra.core.hardware.Haptics
import dev.uhlalari.umbra.core.security.IntegrityGuard
import dev.uhlalari.umbra.core.security.IntegrityPolicy
import dev.uhlalari.umbra.core.security.KeystorePayloadCipher
import dev.uhlalari.umbra.data.EncryptedProgressStore
import dev.uhlalari.umbra.presentation.BlockedScreen
import dev.uhlalari.umbra.presentation.game.GameScreen
import dev.uhlalari.umbra.presentation.game.GameViewModel
import kotlinx.coroutines.Dispatchers
import java.io.File
import kotlin.random.Random

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels { gameViewModelFactory(applicationContext) }
    private val sound = SoundEngine()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.DEBUG) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        enableEdgeToEdge()
        hideSystemBars()

        val trusted = IntegrityPolicy.isTrusted(
            signals = IntegrityGuard.collect(applicationContext),
            expectedSignatureSha256 = BuildConfig.EXPECTED_SIGNATURE_SHA256,
            enforce = !BuildConfig.DEBUG,
        )
        val haptics = Haptics(applicationContext)

        setContent {
            if (trusted) {
                GameScreen(viewModel = viewModel, haptics = haptics, sound = sound)
            } else {
                BlockedScreen()
            }
        }
    }

    override fun onDestroy() {
        sound.release()
        super.onDestroy()
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private companion object {
        fun gameViewModelFactory(context: Context) = viewModelFactory {
            initializer {
                GameViewModel(
                    store = EncryptedProgressStore(File(context.filesDir, "umbra.progress"), KeystorePayloadCipher()),
                    random = Random.Default,
                    ioDispatcher = Dispatchers.IO,
                )
            }
        }
    }
}
