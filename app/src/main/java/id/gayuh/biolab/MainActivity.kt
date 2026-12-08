package id.gayuh.biolab

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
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
        handleIncomingIntakeIntent(intent)

        setContent {
            BiolabSovereignApp(
                viewModel = viewModel,
                onRequestVoiceMic = { launchVoiceWithPermission() },
                onAuthenticateBiometricVault = { authenticateAndOpenVault() },
                onOpenUsageStatsSettings = { AndroidPassiveSensors.openUsageAccessSettings(this) },
                onOpenExternalUrl = { url -> openExternalBrowserUrl(url) },
                onOpenDownloadedPdf = { uriStr -> openDownloadedPdfUri(uriStr) },
                onShareDownloadedPdf = { uriStr -> shareDownloadedPdfUri(uriStr) }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntakeIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }

    private fun handleIncomingIntakeIntent(incoming: Intent?) {
        if (incoming == null) return
        val cachedPath = incoming.getStringExtra(ShareIntakeActivity.EXTRA_CACHED_FILE_PATH)
        val mime = incoming.getStringExtra(ShareIntakeActivity.EXTRA_CACHED_MIME).orEmpty()
        val rawText = incoming.getStringExtra(ShareIntakeActivity.EXTRA_SHARED_RAW_TEXT).orEmpty()
        if (!cachedPath.isNullOrBlank() || rawText.isNotBlank()) {
            viewModel.handleSharedLabOrDocumentIntake(cachedPath, mime, rawText)
            incoming.removeExtra(ShareIntakeActivity.EXTRA_CACHED_FILE_PATH)
            incoming.removeExtra(ShareIntakeActivity.EXTRA_SHARED_RAW_TEXT)
        }
    }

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
            .setTitle("Brankas Gayuh Health")
            .setSubtitle("Verifikasi biometrik perangkat untuk membuka pengaturan brankas")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        prompt.authenticate(info)
    }

    private fun openDownloadedPdfUri(uriStr: String) {
        runCatching {
            val uri = Uri.parse(uriStr)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(viewIntent)
        }.onFailure {
            Toast.makeText(this, "PDF tersimpan di folder Downloads/GayuhHealth", Toast.LENGTH_LONG).show()
        }
    }

    private fun shareDownloadedPdfUri(uriStr: String) {
        runCatching {
            val uri = Uri.parse(uriStr)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Bagikan Laporan PDF"))
        }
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
