package id.gayuh.biolab

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.BiolabLocalStore
import id.gayuh.biolab.data.BiolabSyncRepository
import id.gayuh.biolab.data.HardwareKeystoreVault
import id.gayuh.biolab.data.LiquidThemeMode
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.ui.theme.LiquidPearlTheme
import id.gayuh.biolab.ui.theme.UiPill
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Translucent Share-Sheet Intake Activity (`v1.8.0`):
 * - Immediately copies `content://` stream bytes to internal cache `gayuh_health_intake/` BEFORE URI permission expires!
 * - Uploads binary PDF/images directly to Cloudflare R2 (`/v1/presign-upload`) & syncs note to BioLab Cloud.
 * - Supports 1-tap `Ekstrak Lab MCU di Gayuh Health` opening `MainActivity` (`JURNAL_LAB`) with editable AI preview cards.
 */
class ShareIntakeActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CACHED_FILE_PATH = "extra_cached_file_path"
        const val EXTRA_CACHED_MIME = "extra_cached_mime"
        const val EXTRA_SHARED_RAW_TEXT = "extra_shared_raw_text"
        private const val MAX_INTAKE_BYTES = 15 * 1024 * 1024
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        val mime = intent?.type ?: streamUri?.let { contentResolver.getType(it) } ?: "text/plain"
        val copiedFile = streamUri?.let { copyStreamUriToSafeCache(it) }

        val summary = when {
            copiedFile != null && sharedText.isNotEmpty() ->
                "Berkas ${copiedFile.name} (${copiedFile.length() / 1024} KB) · ${sharedText.take(140)}"
            copiedFile != null ->
                "Berkas tersalin aman: ${copiedFile.name} (${(copiedFile.length() / 1024).coerceAtLeast(1)} KB · $mime)"
            sharedText.isNotEmpty() -> sharedText.take(240)
            else -> "Catatan cepat Share Sheet Android"
        }

        val vault = HardwareKeystoreVault(this)
        val store = BiolabLocalStore(this)
        val repo = BiolabSyncRepository(vault, store)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        val today = sdf.format(Date())

        setContent {
            val scope = rememberCoroutineScope()
            var busy by remember { mutableStateOf(false) }
            var statusNote by remember { mutableStateOf("") }

            LiquidPearlTheme(mode = LiquidThemeMode.PEARL_DARK, isCircadianNight = false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88040812))
                        .padding(20.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xF20D1628))
                            .border(1.dp, Color(0x557DD3FC), RoundedCornerShape(24.dp))
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "Gayuh Health · Intake Cepat & Lab MCU",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = summary,
                            color = Color(0xFFCBD5E1),
                            fontSize = 12.5.sp
                        )
                        if (statusNote.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = statusNote,
                                color = Color(0xFF34D399),
                                fontSize = 11.8.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UiPill(
                                text = if (busy) "Mengunggah R2..." else "Simpan & Unggah Cloud",
                                tone = SemanticTone.RECOVERY,
                                selected = true,
                                onClick = {
                                    if (!busy) {
                                        busy = true
                                        scope.launch {
                                            var noteToSave = summary
                                            if (copiedFile != null && vault.hasAuthCredentials()) {
                                                val r2Key = repo.uploadFileBytesToR2(
                                                    bytes = copiedFile.readBytes(),
                                                    fileName = copiedFile.name,
                                                    mimeType = mime
                                                )
                                                if (!r2Key.isNullOrBlank()) {
                                                    noteToSave = "$summary [R2: $r2Key]"
                                                }
                                            }
                                            store.addJournalEvent(today, "Share Gayuh Health ($mime)", noteToSave, false, false)
                                            repo.pushLifeEventToCloud(today, "Share Gayuh Health", noteToSave, false)
                                            statusNote = "Tersimpan di Jurnal & Cloud!"
                                            finish()
                                        }
                                    }
                                }
                            )
                            UiPill(
                                text = "Ekstrak Lab MCU / Buka Penuh",
                                tone = SemanticTone.SPORT,
                                onClick = {
                                    val launchIntent = Intent(this@ShareIntakeActivity, MainActivity::class.java).apply {
                                        if (copiedFile != null) {
                                            putExtra(EXTRA_CACHED_FILE_PATH, copiedFile.absolutePath)
                                            putExtra(EXTRA_CACHED_MIME, mime)
                                        }
                                        if (sharedText.isNotEmpty()) {
                                            putExtra(EXTRA_SHARED_RAW_TEXT, sharedText)
                                        }
                                    }
                                    startActivity(launchIntent)
                                    finish()
                                }
                            )
                            UiPill(
                                text = "Tutup",
                                tone = SemanticTone.CONTEXT,
                                onClick = { finish() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun copyStreamUriToSafeCache(uri: Uri): File? {
        return runCatching {
            val dir = File(cacheDir, "gayuh_health_intake").apply { mkdirs() }
            val cutoff = System.currentTimeMillis() - 48L * 3600L * 1000L
            dir.listFiles()?.forEach { f -> if (f.lastModified() < cutoff) runCatching { f.delete() } }

            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "lampiran_mcu"
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = c.getString(idx) ?: displayName
                    }
                }
            }
            val safeName = "${System.currentTimeMillis()}_${displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
            val target = File(dir, safeName)
            var total = 0
            contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        total += r
                        if (total > MAX_INTAKE_BYTES) break
                        out.write(buf, 0, r)
                    }
                }
            }
            if (target.exists() && target.length() > 0L) target else null
        }.getOrNull()
    }
}
