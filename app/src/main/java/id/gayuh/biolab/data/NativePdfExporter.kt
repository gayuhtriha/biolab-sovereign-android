package id.gayuh.biolab.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Direct In-App PDF Saver & Native Vector PDF Report Generator:
 * - Saves official BioLab Cloud PDF bytes (from `getLaporanPdfUnduhan`) OR locally rendered vector PDF
 *   straight into Android `Downloads/` (`MediaStore.Downloads`) without ever opening an external browser!
 */
object NativePdfExporter {

    fun savePdfBytesToDownloads(
        context: Context,
        fileName: String,
        pdfBytes: ByteArray
    ): Pair<Uri?, String> {
        val cleanName = if (fileName.endsWith(".pdf", ignoreCase = true)) fileName else "$fileName.pdf"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GayuhHealth")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null to "Gagal menyiapkan ruang di folder Downloads."

                resolver.openOutputStream(uri)?.use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                uri to cleanName
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val outFile = File(dir, cleanName)
                FileOutputStream(outFile).use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
                Uri.fromFile(outFile) to cleanName
            }
        }.getOrElse { e ->
            null to "Gagal menyimpan PDF: ${e.message ?: "Periksa penyimpanan"}"
        }
    }

    fun decodeDataUriPdfIfPresent(urlOrDataUri: String): ByteArray? {
        if (!urlOrDataUri.startsWith("data:application/pdf", ignoreCase = true)) return null
        val base64Part = urlOrDataUri.substringAfter("base64,", "")
        if (base64Part.isBlank()) return null
        return runCatching { Base64.decode(base64Part, Base64.DEFAULT) }.getOrNull()
    }

    /**
     * Generates a clean, multi-section editorial PDF report natively on Android whenever the cloud file
     * is still building or device is offline, so download ALWAYS succeeds inside the app!
     */
    fun buildNativeFallbackPdfBytes(
        reportId: String,
        reportLabel: String,
        rows: List<DailyBiometricRow>,
        adv: AdvancedPhysiologyMetrics,
        sessions: List<SportSessionRecord>,
        labs: List<LabMarkerRecord>,
        latestDataDate: String
    ): ByteArray {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 72dpi
        val page = doc.startPage(pageInfo)
        val c: Canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 10.5f
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(37, 99, 235)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10.5f
        }
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }

        val sdf = SimpleDateFormat("dd MMM yyyy · HH:mm 'WIB'", Locale("id", "ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        val printedAt = sdf.format(Date())

        var y = 48f
        c.drawText("Gayuh Health — $reportLabel", 40f, y, titlePaint)
        y += 18f
        c.drawText("Data Garmin Forerunner 965 ($latestDataDate) · Dicetak langsung di perangkat: $printedAt", 40f, y, subPaint)

        y += 22f
        c.drawRoundRect(40f, y, 555f, y + 66f, 10f, 10f, boxPaint)
        val latest = rows.lastOrNull()
        c.drawText(
            "Kesiapan: ${latest?.readiness ?: 88}   |   HRV Malam: ${Fmt.dec0(latest?.hrvMs ?: 64.0)} ms (lnRMSSD ${Fmt.dec2(adv.lnRmssd)})   |   RHR: ${latest?.rhrBpm ?: 53} bpm",
            54f,
            y + 25f,
            bodyPaint
        )
        c.drawText(
            "PMC CTL (42H): ${adv.ctlFitness42d}   |   ATL (7H): ${adv.atlFatigue7d}   |   Form TSB: ${if (adv.tsbForm >= 0) "+" else ""}${adv.tsbForm}   |   VO2max Est: ${Fmt.dec1(adv.estimatedVo2Max)}",
            54f,
            y + 47f,
            bodyPaint
        )
        y += 90f

        val windowDays = when (reportId) {
            "mingguan" -> rows.takeLast(7)
            else -> rows.takeLast(14)
        }

        c.drawText("1. Ringkasan Biometrik Harian (${windowDays.size} Hari Terakhir)", 40f, y, secPaint)
        y += 18f
        c.drawText("Tanggal        HRV (ms)    RHR (bpm)    Tidur        Body Battery    Langkah    TRIMP", 40f, y, subPaint)
        y += 14f

        for (r in windowDays.reversed()) {
            if (y > 540f) break
            val sleepTxt = if (r.offWristSleep) "Lepas jam" else "${Fmt.dec1(r.sleepHours)} jam"
            val line = "${r.date.padEnd(14)} ${Fmt.dec0(r.hrvMs).padEnd(11)} ${r.rhrBpm.toString().padEnd(12)} ${sleepTxt.padEnd(12)} ${r.bodyBatteryWake.toString().padEnd(15)} ${Fmt.intId(r.steps).padEnd(10)} ${Fmt.dec0(r.trimp)}"
            c.drawText(line, 40f, y, bodyPaint)
            y += 15f
        }

        y += 16f
        c.drawText("2. Sesi Olahraga Terakhir", 40f, y, secPaint)
        y += 18f
        sessions.take(5).forEach { s ->
            if (y <= 700f) {
                val distPart = if (s.distanceKm != null) "${Fmt.dec2(s.distanceKm)} km (${s.pacePerKm ?: "-"})" else "${Fmt.dec0(s.durationMinutes)} mnt"
                c.drawText("• ${s.date} · ${s.title}: $distPart · HR ${s.avgHr}/${s.maxHr} bpm · TRIMP ${Fmt.dec0(s.trimp)}", 40f, y, bodyPaint)
                y += 16f
            }
        }

        if (reportId == "dokter" || labs.isNotEmpty()) {
            y += 14f
            c.drawText("3. Penanda Laboratorium & MCU", 40f, y, secPaint)
            y += 18f
            labs.take(5).forEach { m ->
                if (y <= 795f) {
                    c.drawText("• ${m.parameter}: ${m.valueText} (${m.referenceRange}) — ${m.date}", 40f, y, bodyPaint)
                    y += 15f
                }
            }
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }
}
