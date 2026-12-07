package id.gayuh.biolab

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.BiolabLocalStore
import id.gayuh.biolab.data.LiquidThemeMode
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.ui.theme.LiquidPearlTheme
import id.gayuh.biolab.ui.theme.UiPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 0.2s Translucent Share-Sheet Intake Activity (`ACTION_SEND` for Lab PDF, Nutrition Photo, or Text Note).
 * Saves directly into the local SQLite WAL store so 3-Cortex includes it in the next turn.
 */
class ShareIntakeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        val mime = intent?.type ?: "text/plain"
        val summary = when {
            sharedText.isNotEmpty() -> sharedText.take(200)
            streamUri != null -> "Berkas masuk ($mime): ${streamUri.lastPathSegment ?: "lampiran"}"
            else -> "Catatan cepat Share Sheet Android"
        }

        val store = BiolabLocalStore(this)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        setContent {
            var saved by remember { mutableStateOf(false) }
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
                            text = "BioLab 0,2d Share Intake",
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
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UiPill(
                                text = if (saved) "Tersimpan!" else "Simpan ke Jurnal & Lab",
                                tone = SemanticTone.RECOVERY,
                                selected = true,
                                onClick = {
                                    store.addJournalEvent(today, "Share Android ($mime)", summary, false, false)
                                    saved = true
                                    finish()
                                }
                            )
                            UiPill(
                                text = "Buka BioLab Penuh",
                                tone = SemanticTone.SPORT,
                                onClick = {
                                    store.addJournalEvent(today, "Share Android ($mime)", summary, false, false)
                                    startActivity(Intent(this@ShareIntakeActivity, MainActivity::class.java))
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
}
