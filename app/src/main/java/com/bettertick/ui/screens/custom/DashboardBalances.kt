package com.bettertick.ui.screens.custom

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.Task
import com.bettertick.data.model.formatLeaveDays
import com.bettertick.ui.screens.more.leaveName
import com.bettertick.ui.screens.more.rememberLeaveReport
import com.bettertick.ui.screens.more.remainingText
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.screens.tasks.components.leaveColor
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun DashboardBalances(
    date: LocalDate, today: LocalDate, tasks: List<Task>, onBalances: (LocalDate) -> Unit,
    compact: Boolean = false
) {
    val workplace = LeavePrefs.workplaceOn(date)?.takeIf { it.covers(date) }
    val report = workplace?.let { rememberLeaveReport(it, tasks, today, YearMonth.from(date), date) }
    val surface = blockBackground()
    val ink = ThemeState.palette.textPrimary.readableOn(surface)
    val caption = ThemeState.palette.textSecondary.readableOn(surface)
    val scale = LocalDensity.current.fontScale
    val columns = when {
        compact && scale > 1.2f -> 1
        compact || scale > 1.25f -> 2
        else -> 4
    }
    Column(
        Modifier.fillMaxWidth().testTag("work-summary").clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = if (workplace == null) "근무지 설정 열기" else "휴가 잔여·사용 내역 열기") { onBalances(date) },
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text("남은 휴가", color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (!compact && scale <= 1.25f && workplace != null) {
                    Text(workplace.name, Modifier.weight(1f).padding(horizontal = 8.dp), color = caption,
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!compact && workplace != null) Text(if (date == today) "사용 내역" else "${date.monthValue}월 ${date.dayOfMonth}일 기준",
                color = caption, fontSize = 13.sp)
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = caption)
        }
        if ((compact || scale > 1.25f) && workplace != null) {
            Text(workplace.name, color = caption, fontSize = 13.sp)
        }
        when {
            workplace == null -> Text("이 날짜에 등록된 근무지가 없어요. 근무지 설정 열기", color = caption, fontSize = 12.sp)
            report == null -> Text("휴가 기록을 불러오고 있어요.", color = caption, fontSize = 12.sp)
            else -> report.balances.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    row.forEachIndexed { i, balance ->
                        if (i > 0) VerticalDivider(Modifier.height(30.dp), color = caption.copy(alpha = .17f))
                        val tint = leaveColor(balance.type).readableOn(surface)
                        val left = balance.remaining
                        val amount = if (left != null && left >= 0) "${formatLeaveDays(left)}일" else balance.remainingText()
                        Column(Modifier.weight(1f).padding(horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(leaveName(balance.type), color = caption, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(amount, color = tint, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}
