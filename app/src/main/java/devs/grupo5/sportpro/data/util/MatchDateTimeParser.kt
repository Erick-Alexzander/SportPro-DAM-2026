package devs.grupo5.sportpro.data.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.TemporalAdjusters

/**
 * Interpreta los formatos que realmente se guardan en Firestore:
 * fechas ISO, "d/M/yyyy", "dd-MM-yyyy", "Hoy"/"Mañana" y también
 * "Sábado, 15:00" (día de la semana + hora, sin fecha absoluta).
 */
object MatchDateTimeParser {
    private val weekdays = mapOf(
        "lunes" to DayOfWeek.MONDAY,
        "martes" to DayOfWeek.TUESDAY,
        "miércoles" to DayOfWeek.WEDNESDAY,
        "miercoles" to DayOfWeek.WEDNESDAY,
        "jueves" to DayOfWeek.THURSDAY,
        "viernes" to DayOfWeek.FRIDAY,
        "sábado" to DayOfWeek.SATURDAY,
        "sabado" to DayOfWeek.SATURDAY,
        "domingo" to DayOfWeek.SUNDAY
    )

    private val weekdayRegex = Regex(
        """^(lunes|martes|miércoles|miercoles|jueves|viernes|sábado|sabado|domingo)\b.*""",
        RegexOption.IGNORE_CASE
    )

    fun parse(dateValue: String?, timeValue: String?): LocalDateTime? {
        val rawDate = dateValue?.trim().takeUnless { it.isNullOrBlank() } ?: return null
        val lowerDate = rawDate.lowercase()

        val time = parseTime(timeValue) ?: parseTime(rawDate.substringAfter(',', ""))
        ?: LocalTime.MIDNIGHT

        when {
            lowerDate.startsWith("hoy") -> return LocalDateTime.of(LocalDate.now(), time)
            lowerDate.startsWith("mañana") -> return LocalDateTime.of(LocalDate.now().plusDays(1), time)
            lowerDate.startsWith("ayer") -> return LocalDateTime.of(LocalDate.now().minusDays(1), time)
        }

        val weekdayName = weekdayRegex.find(lowerDate)?.groupValues?.first()
        if (weekdayName != null) {
            val target = weekdays[weekdayName] ?: return null
            val today = LocalDate.now()
            var candidate = today.with(TemporalAdjusters.nextOrSame(target)).atTime(time)
            if (candidate.isBefore(LocalDateTime.now())) candidate = candidate.plusWeeks(1)
            return candidate
        }

        val cleanDate = rawDate.substringBefore(',')
        val patterns = listOf(
            "yyyy-MM-dd", "dd/MM/yyyy", "d/M/yyyy", "yyyy/MM/dd", "dd-MM-yyyy"
        )
        for (pattern in patterns) {
            try {
                val date = LocalDate.parse(
                    cleanDate,
                    DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.SMART)
                )
                return LocalDateTime.of(date, time)
            } catch (_: Exception) {
                // Probamos el siguiente formato.
            }
        }

        return try {
            LocalDateTime.parse(rawDate.replace(' ', 'T'))
        } catch (_: Exception) {
            null
        }
    }

    private fun parseTime(value: String?): LocalTime? {
        val raw = value?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return try {
            LocalTime.parse(raw.padStart(5, '0'))
        } catch (_: Exception) {
            null
        }
    }
}
