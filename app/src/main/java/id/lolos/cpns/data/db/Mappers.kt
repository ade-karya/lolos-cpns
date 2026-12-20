package id.lolos.cpns.data.db

import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionSummary
import id.lolos.cpns.data.ReviewItem
import kotlinx.serialization.json.Json

internal fun Session.toEntity(json: Json): SessionEntity {
    val summary = summary
    return SessionEntity(
        id = id,
        mode = config.mode,
        exam = config.exam,
        field = config.fieldId,
        title = title,
        startedAt = startedAt,
        finishedAt = finishedAt,
        totalScore = summary?.totalScore ?: 0,
        maxScore = summary?.maxScore ?: 0,
        passed = summary?.passed,
        summaryJson = summary?.let { json.encodeToString(SessionSummary.serializer(), it) },
        dataJson = json.encodeToString(Session.serializer(), this),
    )
}

internal fun SessionEntity.toSession(json: Json): Session? {
    val session = try {
        json.decodeFromString(Session.serializer(), dataJson)
    } catch (_: Exception) {
        return null
    }
    if (session.summary != null) return session
    val rawSummary = summaryJson?.takeIf { it.isNotBlank() } ?: return session
    val summary = try {
        json.decodeFromString(SessionSummary.serializer(), rawSummary)
    } catch (_: Exception) {
        null
    }
    return if (summary != null) session.copy(summary = summary) else session
}

internal fun ReviewItemEntity.toReviewItem(json: Json): ReviewItem? = try {
    ReviewItem(
        question = json.decodeFromString(Question.serializer(), questionJson),
        addedAt = addedAt,
        wrongCount = wrongCount,
        lastWrongAt = lastWrongAt,
        sourceMode = sourceMode,
    )
} catch (_: Exception) {
    null
}
