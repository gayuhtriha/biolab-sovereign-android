package id.gayuh.biolab

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import id.gayuh.biolab.data.AndroidPassiveSensors
import id.gayuh.biolab.ui.BiolabSovereignApp
import id.gayuh.biolab.ui.BiolabViewModel

/**
 * POCO F6 (`24069PC21G` · Snapdragon 8s Gen 3 · 120Hz AMOLED) Main Activity:
 * - Explicitly locks window display mode to the highest 120Hz refresh rate at native resolution
 * - Enables GPU Hardware Acceleration + Edge-to-Edge translucent bars
 * - Hosts Hardware BiometricPrompt (Fingerprint / Face) unlocking the AES-256-GCM Sovereign Keystore Vault
 */
class MainActivity : FragmentActivity() {

    private val viewModel: BiolabViewModel by viewModels()

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setVoiceSanctuaryVisible(true)
            viewModel.voiceController.startListeningIndonesian()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestHighRefreshRate120Hz()

        setContent {
            BiolabSovereignApp(
                viewModel = viewModel,
                onRequestVoiceMic = { launchVoiceWithPermission() },
                onAuthenticateBiometricVault = { authenticateAndOpenVault() },
                onOpenUsageStatsSettings = { AndroidPassiveSensors.openUsageAccessSettings(this) },
                onOpenExternalUrl = { url -> openExternalBrowserUrl(url) }
            )
        }
    }

    /**
     * Requests native 120Hz display refresh rate on POCO F6 HyperOS AMOLED panel
     * so all AGSL shaders, weather particles, and spring physics render at 8.33ms frame budget.
     */
    private fun requestHighRefreshRate120Hz() {
        window.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return

            val currentMode = disp.mode
            val best120Mode = disp.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }

            if (best120Mode != null && best120Mode.refreshRate >= 90f) {
                val params = window.attributes
                params.preferredDisplayModeId = best120Mode.modeId
                window.attributes = params
            }
        }
    }

    private fun launchVoiceWithPermission() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            viewModel.setVoiceSanctuaryVisible(true)
            viewModel.voiceController.startListeningIndonesian()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun authenticateAndOpenVault() {
        val bm = BiometricManager.from(this)
        val canAuth = bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            viewModel.setVaultDialogVisible(true)
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.setVaultDialogVisible(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                        errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE
                    ) {
                        viewModel.setVaultDialogVisible(true)
                    }
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Brankas Kedaulatan BioLab")
            .setSubtitle("Verifikasi sidik jari POCO F6 untuk membuka token AES-256-GCM")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        prompt.authenticate(info)
    }

    private fun openExternalBrowserUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    }
}
