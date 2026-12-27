package com.bettertick.ui.screens.custom

import com.bettertick.data.model.Task
import com.bettertick.ui.screens.more.shiftHours
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardLeavePreviewTest {
    private val day = LocalDate.of(2041, 2, 28)
    private val night = Task(id = "synthetic", title = "야간", durationMinutes = 900,
        dueDate = Timestamp(Date.from(day.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant())))

    @Test fun endAtMidnightAndEndAfterMidnightHaveDifferentCosts() {
        val midnight = night.copy(durationMinutes = 360)
        assertEquals("18:00–00:00 (다음 날)", midnight.shiftHours())
        assertEquals("이 근무 기준 · 병가 1일", dashboardLeavePreview(midnight, day, "병가"))
        assertEquals("이 근무 기준 · 병가 2일", dashboardLeavePreview(midnight.copy(durationMinutes = 361), day, "병가"))
        assertEquals("18:00–09:00 (다음 날)", night.shiftHours())
        assertEquals("이 근무 기준 · 연가 2일", dashboardLeavePreview(night, day, "연차"))
    }

    @Test fun halfChoicesKeepTheOrdinaryBucketAndFourHourWeightEvenOvernight() {
        for ((type, bucket) in mapOf("전병가" to "병가", "후병가" to "병가", "전반차" to "연가", "후반차" to "연가")) {
            val hint = "이 근무 기준 · $bucket 0.5일 (4시간)"
            assertEquals(hint, dashboardLeavePreview(night, day, type))
            assertEquals(hint, dashboardLeavePreview(null, day, type))
        }
    }

    @Test fun previewFollowsHoursRatherThanTheShiftLabelAndDoesNotRecountDuplicates() {
        val newNight = dashboardShiftDraft(null, day, "야", "연차")
        assertNull(newNight.shiftHours())
        assertEquals("이 근무 기준 · 연가 1일", dashboardLeavePreview(null, day, "연차"))
        assertEquals(1.0, LeavePrefs.leaveEntryDays(newNight, day, "연차"), 0.0)

        val changed = dashboardShiftDraft(night, day, "주", "연차")
        assertEquals("이 근무 기준 · 연가 2일", dashboardLeavePreview(changed, day, "연차"))
        val ledger = LeavePrefs.readLedger(listOf(changed, changed.copy(id = "duplicate"), newNight), day)
        assertEquals(2.0, ledger.entries.single().days, 0.0)
    }
}
