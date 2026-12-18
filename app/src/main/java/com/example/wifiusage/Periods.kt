package com.example.wifiusage

import java.util.Calendar
import kotlin.math.min

/** Start times (in milliseconds) for the periods the app shows. */
object Periods {

    private fun midnight(): Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    fun startOfToday(): Long = midnight().timeInMillis

    /** The first day of this week, using the phone's own week start. */
    fun startOfWeek(): Long {
        val calendar = midnight()
        while (calendar.get(Calendar.DAY_OF_WEEK) != calendar.firstDayOfWeek) {
            calendar.add(Calendar.DAY_OF_MONTH, -1)
        }
        return calendar.timeInMillis
    }

    /** The billing month: the last day of the month that is [startDay] or earlier, but not after today. */
    fun startOfCycle(startDay: Int): Long {
        val calendar = midnight()
        if (calendar.get(Calendar.DAY_OF_MONTH) < startDay) {
            calendar.add(Calendar.MONTH, -1)
        }
        val lastDayOfMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        calendar.set(Calendar.DAY_OF_MONTH, min(startDay, lastDayOfMonth))
        return calendar.timeInMillis
    }
}
