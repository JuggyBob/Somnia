package com.example.data

import com.example.model.DailyInsightPoint
import com.example.model.MixUsageSummary
import com.example.model.SessionInsightItem
import com.example.model.SessionInsightType
import com.example.model.SleepFocusInsightsSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

object InsightsCalculator {
    private const val MS_PER_DAY = 86_400_000L

    fun localDayIndex(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val offset = cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET)
        return (cal.timeInMillis + offset) / MS_PER_DAY
    }

    fun buildSummary(
        items: List<SessionInsightItem>,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): SleepFocusInsightsSummary {
        if (items.isEmpty()) {
            val today = localDayIndex(nowEpochMs, timeZone)
            val emptyDays = (6 downTo 0).map { offset ->
                DailyInsightPoint(
                    dayEpochDay = today - offset,
                    sleepMinutes = 0,
                    focusMinutes = 0
                )
            }
            return SleepFocusInsightsSummary(dailyPoints = emptyDays)
        }

        val today = localDayIndex(nowEpochMs, timeZone)
        val weekStartDay = today - 6L

        val sleepByDay = HashMap<Long, Int>(8)
        val focusByDay = HashMap<Long, Int>(8)
        val activeDays = HashSet<Long>()
        val mixMinutes = HashMap<String, Pair<Int, Int>>() // label -> (minutes, count)

        var weeklySleep = 0
        var weeklyFocus = 0
        var validSessionsCount = 0

        for (item in items) {
            if (item.durationMinutes <= 0) continue
            validSessionsCount++
            val day = localDayIndex(item.startedAtEpochMs, timeZone)
            activeDays.add(day)

            val label = item.mixLabel.ifBlank { "Custom Mix" }
            val prev = mixMinutes[label] ?: (0 to 0)
            mixMinutes[label] = (prev.first + item.durationMinutes) to (prev.second + 1)

            if (day in weekStartDay..today) {
                when (item.type) {
                    SessionInsightType.SLEEP -> {
                        weeklySleep += item.durationMinutes
                        sleepByDay[day] = (sleepByDay[day] ?: 0) + item.durationMinutes
                    }
                    SessionInsightType.FOCUS -> {
                        weeklyFocus += item.durationMinutes
                        focusByDay[day] = (focusByDay[day] ?: 0) + item.durationMinutes
                    }
                }
            }
        }

        // Streak starts today if active today, or yesterday if not yet logged today.
        var streak = 0
        var cursor = if (today in activeDays) today else today - 1L
        while (cursor in activeDays) {
            streak++
            cursor--
        }

        val dailyPoints = (6 downTo 0).map { offset ->
            val day = today - offset
            DailyInsightPoint(
                dayEpochDay = day,
                sleepMinutes = sleepByDay[day] ?: 0,
                focusMinutes = focusByDay[day] ?: 0
            )
        }

        val topMixes = mixMinutes.entries
            .map { (label, pair) ->
                MixUsageSummary(
                    mixLabel = label,
                    totalMinutes = pair.first,
                    sessionCount = pair.second
                )
            }
            .sortedByDescending { it.totalMinutes }
            .take(5)

        return SleepFocusInsightsSummary(
            weeklyTotalMinutes = weeklySleep + weeklyFocus,
            weeklySleepMinutes = weeklySleep,
            weeklyFocusMinutes = weeklyFocus,
            totalSessionsCount = validSessionsCount,
            currentStreakDays = streak,
            dailyPoints = dailyPoints,
            topMixes = topMixes,
            recentSessions = items.filter { it.durationMinutes > 0 }.take(25)
        )
    }
}

class SessionHistoryRepository(
    private val dao: SessionHistoryDao
) {
    val sessionsFlow: Flow<List<SessionInsightItem>> = dao.observeAll().map { entities ->
        entities.map { entity ->
            SessionInsightItem(
                id = entity.id,
                type = if (entity.sessionType == SessionInsightType.FOCUS.name) {
                    SessionInsightType.FOCUS
                } else {
                    SessionInsightType.SLEEP
                },
                startedAtEpochMs = entity.startedAtEpochMs,
                durationMinutes = entity.durationMinutes,
                mixLabel = entity.mixLabel,
                completedFully = entity.completedFully
            )
        }
    }

    val summaryFlow: Flow<SleepFocusInsightsSummary> = sessionsFlow.map { items ->
        InsightsCalculator.buildSummary(items)
    }

    suspend fun recordSession(
        type: SessionInsightType,
        startedAtEpochMs: Long,
        durationMinutes: Int,
        mixLabel: String,
        completedFully: Boolean
    ) {
        if (durationMinutes <= 0) return
        dao.insert(
            SessionHistoryEntity(
                id = UUID.randomUUID().toString(),
                sessionType = type.name,
                startedAtEpochMs = startedAtEpochMs,
                durationMinutes = durationMinutes.coerceIn(1, 1440),
                mixLabel = mixLabel.ifBlank { "Custom Mix" },
                completedFully = completedFully
            )
        )
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
