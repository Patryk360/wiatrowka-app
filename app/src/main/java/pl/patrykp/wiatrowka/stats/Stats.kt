package pl.patrykp.wiatrowka.stats

import pl.patrykp.wiatrowka.data.ShootingSession

data class StatsFilter(
    val rifle: String? = null,
    val pellet: String? = null,
    val distanceMeters: Int? = null,
)

data class StatsPoint(
    val dateMillis: Long,
    val accuracyPercent: Double,
    val meanSpreadMm: Double?,
    val sessionId: String,
)

data class StatsSummary(
    val sessionCount: Int,
    val totalShots: Int,
    val averageAccuracyPercent: Double,
    val averageSpreadMm: Double?,
    val bestAccuracyPercent: Double,
    val accuracyTrendPercent: Double,
)

object Stats {

    fun accuracy(session: ShootingSession): Double {
        val shots = session.hits + session.misses
        return if (shots == 0) 0.0 else session.hits * 100.0 / shots
    }

    fun applyFilter(sessions: List<ShootingSession>, filter: StatsFilter): List<ShootingSession> {
        return sessions.filter { session ->
            (filter.rifle == null || session.rifle == filter.rifle) &&
                (filter.pellet == null || session.pellet == filter.pellet) &&
                (filter.distanceMeters == null || session.distanceMeters == filter.distanceMeters)
        }.sortedBy { session -> session.dateMillis }
    }

    fun series(sessions: List<ShootingSession>, filter: StatsFilter): List<StatsPoint> {
        return applyFilter(sessions, filter).map { session ->
            StatsPoint(
                dateMillis = session.dateMillis,
                accuracyPercent = accuracy(session),
                meanSpreadMm = session.meanSpreadMm,
                sessionId = session.id,
            )
        }
    }

    fun summary(sessions: List<ShootingSession>, filter: StatsFilter): StatsSummary {
        val filtered = applyFilter(sessions, filter)
        val totalHits = filtered.sumOf { session -> session.hits }
        val totalShots = filtered.sumOf { session -> session.hits + session.misses }
        val averageAccuracy = if (totalShots == 0) {
            0.0
        } else {
            totalHits * 100.0 / totalShots
        }
        val spreads = filtered.mapNotNull { session -> session.meanSpreadMm }
        val accuracies = filtered.map { session -> accuracy(session) }
        val trend = if (accuracies.size >= 2) {
            val half = accuracies.size / 2
            val firstHalf = accuracies.subList(0, half).average()
            val secondHalf = accuracies.subList(half, accuracies.size).average()
            secondHalf - firstHalf
        } else {
            0.0
        }
        return StatsSummary(
            sessionCount = filtered.size,
            totalShots = totalShots,
            averageAccuracyPercent = averageAccuracy,
            averageSpreadMm = if (spreads.isEmpty()) null else spreads.average(),
            bestAccuracyPercent = accuracies.maxOrNull() ?: 0.0,
            accuracyTrendPercent = trend,
        )
    }

    fun rifleNames(sessions: List<ShootingSession>): List<String> {
        return sessions.map { session -> session.rifle }
            .filter { value -> value.isNotBlank() }
            .distinct()
            .sorted()
    }

    fun pelletNames(sessions: List<ShootingSession>): List<String> {
        return sessions.map { session -> session.pellet }
            .filter { value -> value.isNotBlank() }
            .distinct()
            .sorted()
    }

    fun distances(sessions: List<ShootingSession>): List<Int> {
        return sessions.map { session -> session.distanceMeters }.distinct().sorted()
    }
}
