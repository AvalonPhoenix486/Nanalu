package app.nanalu.domain.sleep

import java.time.Instant

object SleepEpisodeRules {
    /** O término deve ser estritamente posterior ao início (DATA_MODEL §6). */
    fun isEndAfterStart(startedAt: Instant, endedAt: Instant): Boolean = endedAt.isAfter(startedAt)
}
