package id.gayuh.biolab.data

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 100% Crash-Safe Indonesian Number & Decimal Formatters.
 * Never uses String.format on interpolated strings, eliminating UnknownFormatConversionException forever.
 */
object Fmt {
    private val idLocale = Locale("id", "ID")

    fun intId(value: Int): String =
        NumberFormat.getIntegerInstance(idLocale).format(value)

    fun intId(value: Long): String =
        NumberFormat.getIntegerInstance(idLocale).format(value)

    fun dec0(value: Double): String =
        value.roundToInt().toString()

    fun dec1(value: Double): String {
        val tenths = (value * 10.0).roundToInt()
        val sign = if (tenths < 0) "-" else ""
        val absT = abs(tenths)
        return "$sign${absT / 10},${absT % 10}"
    }

    fun dec1Clean(value: Double): String {
        val tenths = (value * 10.0).roundToInt()
        val sign = if (tenths < 0) "-" else ""
        val absT = abs(tenths)
        return if (absT % 10 == 0) "$sign${absT / 10}" else "$sign${absT / 10},${absT % 10}"
    }

    fun dec2(value: Double): String {
        val hund = (value * 100.0).roundToInt()
        val sign = if (hund < 0) "-" else ""
        val absH = abs(hund)
        val frac = (absH % 100).toString().padStart(2, '0')
        return "$sign${absH / 100},$frac"
    }

    fun signed1(value: Double): String {
        val prefix = if (value > 0.001) "+" else ""
        return prefix + dec1(value)
    }

    fun signed2(value: Double): String {
        val prefix = if (value > 0.0001) "+" else ""
        return prefix + dec2(value)
    }

    fun twoDigits(value: Int): String =
        value.coerceAtLeast(0).toString().padStart(2, '0')
}
