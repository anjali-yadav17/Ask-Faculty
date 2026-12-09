package com.example.askfaculty.utils

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object TimeUtils {

    fun formatDisplayTime(rawTimestamp: String?): String {
        if (rawTimestamp.isNullOrBlank()) return "Just now"
        if (!rawTimestamp.contains("T")) return rawTimestamp

        return try {
            val zdt = OffsetDateTime.parse(rawTimestamp)
                .atZoneSameInstant(ZoneId.systemDefault())
            val now = ZonedDateTime.now(ZoneId.systemDefault())

            val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")
            val timeString = zdt.format(timeFormatter)

            val dateDiff = ChronoUnit.DAYS.between(zdt.toLocalDate(), now.toLocalDate())

            when {
                dateDiff == 0L -> timeString
                dateDiff == 1L -> "Yesterday, $timeString"
                zdt.year == now.year -> {
                    val monthDayFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a")
                    zdt.format(monthDayFormatter)
                }
                else -> {
                    val fullFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy • h:mm a")
                    zdt.format(fullFormatter)
                }
            }
        } catch (e: Exception) {
            try {
                val ldt = LocalDateTime.parse(rawTimestamp.take(19))
                val formatter = DateTimeFormatter.ofPattern("MMM d, h:mm a")
                ldt.format(formatter)
            } catch (_: Exception) {
                rawTimestamp.take(16).replace("T", " ")
            }
        }
    }

    fun formatShortTime(rawTimestamp: String?): String {
        if (rawTimestamp.isNullOrBlank()) return "Just now"
        if (!rawTimestamp.contains("T")) return rawTimestamp

        return try {
            val zdt = OffsetDateTime.parse(rawTimestamp)
                .atZoneSameInstant(ZoneId.systemDefault())
            val now = ZonedDateTime.now(ZoneId.systemDefault())

            val dateDiff = ChronoUnit.DAYS.between(zdt.toLocalDate(), now.toLocalDate())

            when {
                dateDiff == 0L -> zdt.format(DateTimeFormatter.ofPattern("h:mm a"))
                dateDiff == 1L -> "Yesterday"
                zdt.year == now.year -> zdt.format(DateTimeFormatter.ofPattern("MMM d"))
                else -> zdt.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
            }
        } catch (e: Exception) {
            rawTimestamp.take(10)
        }
    }
}
