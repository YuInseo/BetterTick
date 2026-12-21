package com.bettertick.recorder

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val recordingDatePattern = Regex("^(?:rec_|replay_)([0-9]{8})_[0-9]{6}(?:_|\\.)")

/** Use the local capture date in the generated filename, not its later upload/write time. */
internal fun recordingDate(
    fileName: String,
    lastModified: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): LocalDate? {
    val stamp = recordingDatePattern.find(fileName)?.groupValues?.get(1)
    val date = stamp?.let {
        runCatching { LocalDate.parse(it, DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()
    }
    return date ?: lastModified.takeIf { it > 0 }?.let {
        Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
    }
}
