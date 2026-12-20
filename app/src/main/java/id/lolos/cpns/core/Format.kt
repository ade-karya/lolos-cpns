package id.lolos.cpns.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Helper format tanggal, durasi, dan angka berbahasa Indonesia. */
object Fmt {
    private val months = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des",
    )
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale("id", "ID"))

    /** "20 Des 2026" */
    fun dateShort(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = Instant.ofEpochMilli(epochMs).atZone(zone)
        return "${d.dayOfMonth} ${months[d.monthValue - 1]} ${d.year}"
    }

    /** "20 Des 2026 · 14:05" */
    fun dateTime(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = Instant.ofEpochMilli(epochMs).atZone(zone)
        return "${dateShort(epochMs, zone)} · ${d.format(timeFmt)}"
    }

    /** "1 j 25 mnt" / "12 mnt 05 dtk" / "45 dtk" — ringkas untuk durasi belajar. */
    fun duration(totalSec: Long): String {
        val sec = totalSec.coerceAtLeast(0)
        return when {
            sec >= 3600 -> {
                val h = sec / 3600
                val m = (sec % 3600) / 60
                if (m > 0) "$h j $m mnt" else "$h j"
            }
            sec >= 60 -> {
                val m = sec / 60
                val s = sec % 60
                if (s > 0 && m < 10) "$m mnt $s dtk" else "$m mnt"
            }
            else -> "$sec dtk"
        }
    }

    /** Format jam hitung mundur: "MM:SS" atau "HH:MM:SS". */
    fun clock(totalSec: Long): String {
        val s = totalSec.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) {
            "%d:%02d:%02d".format(h, m, sec)
        } else {
            "%02d:%02d".format(m, sec)
        }
    }

    /** Skor dengan pemisah ribuan Indonesia, mis. 311. */
    fun score(value: Int): String {
        val neg = value < 0
        val digits = kotlin.math.abs(value).toString()
        val out = StringBuilder()
        digits.reversed().forEachIndexed { i, c ->
            if (i > 0 && i % 3 == 0) out.append('.')
            out.append(c)
        }
        return (if (neg) "-" else "") + out.reverse().toString()
    }
}
