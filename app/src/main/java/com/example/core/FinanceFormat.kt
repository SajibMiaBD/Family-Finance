package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

object FinanceFormat {
    val dhakaTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val bnMonths = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private val enMonths = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    fun toLocalizedDigits(input: String, useBengali: Boolean): String {
        if (!useBengali) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bengaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeDigitsToAscii(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val bnIdx = bengaliDigits.indexOf(ch)
            if (bnIdx >= 0) {
                sb.append(('0' + bnIdx))
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseTakaToPoisha(raw: String): Long? {
        val clean = normalizeDigitsToAscii(raw)
            .replace(",", "")
            .replace("৳", "")
            .replace("$", "")
            .replace(" ", "")
            .replace("\u00A0", "")
            .trim()
        if (clean.isEmpty()) return null
        val value = clean.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < 0.0) return null
        return (value * 100.0).roundToLong()
    }

    fun formatMoney(
        poisha: Long,
        currency: String = "BDT",
        useBengaliNumerals: Boolean = true,
        showDecimals: Boolean = false,
        showSign: Boolean = false
    ): String {
        val symbol = if (currency == "USD") "$" else "৳"
        val isNeg = poisha < 0
        val absPoisha = abs(poisha)
        val taka = absPoisha / 100
        val remPoisha = absPoisha % 100

        val formattedInt = if (currency == "BDT") formatIndianGrouping(taka) else formatWesternGrouping(taka)
        val numberStr = if (showDecimals || remPoisha != 0L) {
            "$formattedInt.${remPoisha.toString().padStart(2, '0')}"
        } else {
            formattedInt
        }
        val sign = when {
            isNeg -> "-"
            showSign && poisha > 0 -> "+"
            else -> ""
        }
        return "$sign$symbol${toLocalizedDigits(numberStr, useBengaliNumerals)}"
    }

    private fun formatIndianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count % 2 == 0 && i != 0) sb.append(',')
        }
        return "${sb.reverse()},$lastThree"
    }

    private fun formatWesternGrouping(value: Long): String {
        val s = value.toString()
        val sb = StringBuilder()
        var count = 0
        for (i in s.length - 1 downTo 0) {
            sb.append(s[i])
            count++
            if (count % 3 == 0 && i != 0) sb.append(',')
        }
        return sb.reverse().toString()
    }

    fun formatDate(timeMs: Long, isBengali: Boolean, useBengaliNumerals: Boolean): String {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.timeInMillis = timeMs
        val day = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val year = cal.get(Calendar.YEAR).toString()
        val month = if (isBengali) bnMonths[monthIdx] else enMonths[monthIdx]
        return "${toLocalizedDigits(day, useBengaliNumerals)} $month ${toLocalizedDigits(year, useBengaliNumerals)}"
    }

    fun formatShortDate(timeMs: Long, isBengali: Boolean, useBengaliNumerals: Boolean): String {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.timeInMillis = timeMs
        val day = cal.get(Calendar.DAY_OF_MONTH).toString()
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val month = if (isBengali) bnMonths[monthIdx] else enMonths[monthIdx].take(3)
        return "${toLocalizedDigits(day, useBengaliNumerals)} $month"
    }

    fun formatTime(timeMs: Long, useBengaliNumerals: Boolean): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.US)
        sdf.timeZone = dhakaTimeZone
        return toLocalizedDigits(sdf.format(Date(timeMs)), useBengaliNumerals)
    }

    fun monthKey(timeMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.timeInMillis = timeMs
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return "$y-${m.toString().padStart(2, '0')}"
    }

    fun startOfTodayMs(): Long {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun endOfTodayMs(): Long = startOfTodayMs() + 86_400_000L - 1L

    fun dayKey(timeMs: Long): String {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.timeInMillis = timeMs
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return "$y-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
    }

    fun formatDateGroupLabel(timeMs: Long, isBengali: Boolean, useBengaliNumerals: Boolean): String {
        val todayStart = startOfTodayMs()
        val yesterdayStart = todayStart - 86_400_000L
        val targetKey = dayKey(timeMs)
        val formattedDate = formatDate(timeMs, isBengali, useBengaliNumerals)
        return when (targetKey) {
            dayKey(todayStart) -> if (isBengali) "আজ • $formattedDate" else "Today • $formattedDate"
            dayKey(yesterdayStart) -> if (isBengali) "গতকাল • $formattedDate" else "Yesterday • $formattedDate"
            else -> formattedDate
        }
    }

    fun dhakaMsToDatePickerUtc(timeMs: Long): Long {
        val dhakaCal = Calendar.getInstance(dhakaTimeZone).apply { timeInMillis = timeMs }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                dhakaCal.get(Calendar.YEAR),
                dhakaCal.get(Calendar.MONTH),
                dhakaCal.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }

    fun datePickerUtcToDhakaMs(utcMillis: Long, timeSourceMs: Long = System.currentTimeMillis()): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        val timeCal = Calendar.getInstance(dhakaTimeZone).apply { timeInMillis = timeSourceMs }
        val dhakaCal = Calendar.getInstance(dhakaTimeZone).apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, timeCal.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, timeCal.get(Calendar.MINUTE))
            set(Calendar.SECOND, timeCal.get(Calendar.SECOND))
            set(Calendar.MILLISECOND, timeCal.get(Calendar.MILLISECOND))
        }
        return dhakaCal.timeInMillis
    }

    fun startOfWeekMs(): Long {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.firstDayOfWeek = Calendar.SATURDAY // Standard Bangladesh week start
        cal.set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis > System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_MONTH, -7)
        }
        return cal.timeInMillis
    }

    fun startOfMonthMs(offsetMonths: Int = 0): Long {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (offsetMonths != 0) cal.add(Calendar.MONTH, offsetMonths)
        return cal.timeInMillis
    }

    fun endOfMonthMs(offsetMonths: Int = 0): Long {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.timeInMillis = startOfMonthMs(offsetMonths)
        cal.add(Calendar.MONTH, 1)
        return cal.timeInMillis - 1L
    }

    fun startOfYearMs(): Long {
        val cal = Calendar.getInstance(dhakaTimeZone)
        cal.set(Calendar.MONTH, Calendar.JANUARY)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun monthLabelShort(monthKey: String, isBengali: Boolean): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val m = parts[1].toIntOrNull()?.minus(1)?.coerceIn(0, 11) ?: return monthKey
        return if (isBengali) bnMonths[m].take(4) else enMonths[m].take(3)
    }

    fun formatPercent(value: Double, useBengaliNumerals: Boolean): String {
        val rounded = value.roundToLong()
        return "${toLocalizedDigits(rounded.toString(), useBengaliNumerals)}%"
    }
}
