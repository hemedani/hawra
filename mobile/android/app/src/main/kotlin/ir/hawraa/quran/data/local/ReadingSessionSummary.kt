package ir.hawraa.quran.data.local

import ir.hawraa.quran.domain.session.SessionSummary

/**
 * Storage row → the pure summary the statistics are computed over.
 *
 * The mapping lives here, at the edge, so `SessionStats` never sees Room and the home screen's
 * numbers are computed from a value a unit test can build by hand. A session that is still open
 * has no `endedAt`; it is summarised at its last known moment rather than dropped, because the
 * home card's "today" total should count the reading the reader is doing right now.
 */
fun ReadingSessionEntity.toSummary(): SessionSummary = SessionSummary(
    clientId = clientId,
    startedAt = startedAt,
    endedAt = endedAt ?: updatedAt,
    durationReadSec = durationReadSec,
    surah = surah,
    fromAyah = fromAyah,
    toAyah = toAyah,
    page = toPage ?: fromPage,
    completed = completed,
    interrupted = interrupted,
)
