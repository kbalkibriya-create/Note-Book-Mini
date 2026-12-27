package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtil {

    const val DAY_MS = 86_400_000L

    private val BENGALI_MONTHS = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )
    private val ENGLISH_MONTHS = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val BENGALI_DAYS = arrayOf(
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    )
    private val ENGLISH_DAYS = arrayOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    )

    fun nowMs(): Long = System.currentTimeMillis()

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun yearMonthKey(year: Int, month: Int): String =
        String.format(Locale.US, "%04d-%02d", year, month.coerceIn(1, 12))

    fun yearMonthOf(timestampMs: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun monthStartMs(year: Int, month: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun monthEndMs(year: Int, month: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }.timeInMillis
    }

    fun yearStartMs(year: Int): Long = monthStartMs(year, 1)
    fun yearEndMs(year: Int): Long = monthEndMs(year, 12)

    fun startOfDayMs(timestampMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMs(timestampMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun daysInMonth(year: Int, month: Int): Int {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDayOfWeekInMonth(year: Int, month: Int): Int {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday
    }

    fun dateKey(timestampMs: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestampMs))
    }

    fun monthName(month: Int, isBengali: Boolean): String {
        val idx = (month - 1).coerceIn(0, 11)
        return if (isBengali) BENGALI_MONTHS[idx] else ENGLISH_MONTHS[idx]
    }

    fun shortMonthName(month: Int, isBengali: Boolean): String {
        val name = monthName(month, isBengali)
        return if (isBengali) name.take(4) else name.take(3)
    }

    fun dayOfWeekName(timestampMs: Long, isBengali: Boolean): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val idx = (cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
        return if (isBengali) BENGALI_DAYS[idx] else ENGLISH_DAYS[idx]
    }

    fun formatDate(timestampMs: Long, pattern: String = "dd MMM yyyy", isBengali: Boolean = false): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH) + 1
        val year = cal.get(Calendar.YEAR)
        val raw = when (pattern) {
            "yyyy-MM-dd" -> String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            "dd/MM/yyyy" -> String.format(Locale.US, "%02d/%02d/%04d", day, month, year)
            "MM/dd/yyyy" -> String.format(Locale.US, "%02d/%02d/%04d", month, day, year)
            else -> "$day ${monthName(month, isBengali)} $year"
        }
        return if (isBengali) Money.toBengaliDigits(raw) else raw
    }

    fun formatTime(timestampMs: Long, isBengali: Boolean = false): String {
        val raw = SimpleDateFormat("hh:mm a", Locale.US).format(Date(timestampMs))
        return if (isBengali) Money.toBengaliDigits(raw) else raw
    }

    fun formatDateTime(timestampMs: Long, isBengali: Boolean = false): String {
        return "${formatDate(timestampMs, "dd MMM yyyy", isBengali)}, ${formatTime(timestampMs, isBengali)}"
    }

    fun prevMonth(year: Int, month: Int): Pair<Int, Int> =
        if (month <= 1) (year - 1) to 12 else year to (month - 1)

    fun nextMonth(year: Int, month: Int): Pair<Int, Int> =
        if (month >= 12) (year + 1) to 1 else year to (month + 1)
}
