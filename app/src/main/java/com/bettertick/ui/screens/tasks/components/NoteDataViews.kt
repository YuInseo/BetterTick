package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.*
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

@Composable
internal fun RecordLayout(layout: String, grid: NoteGrid, rows: List<NoteRecord>, view: NoteView, open: (NoteRecord) -> Unit, update: ((NoteRecord) -> Unit)?) {
    val title = grid.columns.firstOrNull()?.id.orEmpty()
    val group = grid.columns.find { it.id == view.group } ?: grid.columns.firstOrNull { it.type == "select" }
    val date = grid.columns.find { it.id == view.group && it.type == "date" } ?: grid.columns.firstOrNull { it.type == "date" }
    @Composable fun record(row: NoteRecord, modifier: Modifier = Modifier) {
        Column(modifier.fillMaxWidth().clickable { open(row) }.padding(8.dp)) {
            Text(row.value(title).ifBlank { "제목 없음" }, color = TextPrimary, fontSize = 15.sp)
            if (row.body.isNotBlank() && layout == "gallery") Text(row.body, maxLines = 3, color = TextSecondary, fontSize = 12.sp)
        }
    }
    when (layout) {
        "board" -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.groupBy { it.value(group?.id.orEmpty()).ifBlank { "미지정" } }.forEach { (name, items) ->
                Column(Modifier.width(165.dp).background(TextSecondary.copy(alpha = 0.08f), RoundedCornerShape(6.dp)).padding(6.dp)) {
                    Text(name + "  " + items.size, color = TextSecondary, fontWeight = FontWeight.Medium)
                    items.forEach { row ->
                        record(row)
                        if (group != null && update != null) {
                            val options = rows.map { it.value(group.id) }.distinct().filter { it != row.value(group.id) }
                            if (options.isNotEmpty()) NoteChoice("그룹 이동", options.map { it to it.ifBlank { "미지정" } }) {
                                update(row.copy(values = row.values + (group.id to it)))
                            }
                        }
                    }
                }
            }
        }
        "gallery" -> rows.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { record(it, Modifier.weight(1f).padding(vertical = 3.dp).border(1.dp, TextSecondary.copy(alpha = 0.25f), RoundedCornerShape(6.dp))) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        "calendar", "timeline" -> {
            if (date == null) {
                Text("보기 설정에서 날짜 속성을 추가하세요.", color = TextSecondary, fontSize = 13.sp)
                return
            }
            val days = rows.groupBy { runCatching { LocalDate.parse(it.value(date.id)) }.getOrNull() }
            if (layout == "timeline") {
                val endProperty = grid.columns.firstOrNull { it.type == "date" && it.id != date.id }
                val dated = rows.mapNotNull { row ->
                    val start = runCatching { LocalDate.parse(row.value(date.id)) }.getOrNull() ?: return@mapNotNull null
                    val end = endProperty?.let { runCatching { LocalDate.parse(row.value(it.id)) }.getOrNull() } ?: start
                    Triple(row, start, maxOf(start, end))
                }.sortedBy { it.second }
                val first = dated.minOfOrNull { it.second.toEpochDay() } ?: 0L
                val last = dated.maxOfOrNull { it.third.toEpochDay() } ?: first
                val span = (last - first + 1).toFloat()
                dated.forEach { (row, start, end) ->
                    Column(Modifier.fillMaxWidth().clickable { open(row) }.padding(vertical = 4.dp)) {
                        Text(row.value(title).ifBlank { "제목 없음" }, color = TextPrimary)
                        Text(if (start == end) start.toString() else "$start – $end", color = TextSecondary, fontSize = 12.sp)
                        BoxWithConstraints(Modifier.fillMaxWidth().height(8.dp)) {
                            val offset = maxWidth * ((start.toEpochDay() - first) / span)
                            val width = maxWidth * ((end.toEpochDay() - start.toEpochDay() + 1) / span)
                            Spacer(Modifier.offset(x = offset).width(width.coerceAtLeast(2.dp)).fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)))
                        }
                    }
                }
            } else {
                var month by remember(date.id) { mutableStateOf(YearMonth.from(days.keys.filterNotNull().minOrNull() ?: LocalDate.now())) }
                var selected by remember(month) { mutableStateOf<LocalDate?>(null) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ month = month.minusMonths(1) }) { Text("‹") }; Text(month.toString(), color = TextPrimary)
                    TextButton({ month = month.plusMonths(1) }) { Text("›") }
                }
                Row { listOf("월","화","수","목","금","토","일").forEach { Text(it, Modifier.weight(1f), color = TextSecondary, fontSize = 12.sp) } }
                val start = month.atDay(1).minusDays((month.atDay(1).dayOfWeek.value - 1).toLong())
                val weeks = ((month.atDay(1).dayOfWeek.value - 1 + month.lengthOfMonth() + 6) / 7)
                repeat(weeks) { week -> Row {
                    repeat(7) { index ->
                        val day = start.plusDays((7 * week + index).toLong())
                        val items = days[day].orEmpty()
                        Column(Modifier.weight(1f).heightIn(min = 38.dp).clickable { selected = day }.padding(2.dp)) {
                            Text(day.dayOfMonth.toString(), color = if (YearMonth.from(day) == month) TextPrimary else TextSecondary)
                            if (items.isNotEmpty()) Text(items.size.toString() + "건", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp)
                        }
                    }
                } }
                selected?.let { days[it].orEmpty().forEach { row -> record(row) } }
            }
            if (days[null].orEmpty().isNotEmpty()) {
                Text("날짜 미지정", color = TextSecondary, fontSize = 13.sp)
                days[null].orEmpty().forEach { record(it) }
            }
        }
        else -> rows.forEach { record(it); HorizontalDivider(color = TextSecondary.copy(alpha = 0.16f)) }
    }
}

private val chartColors = listOf(0xff699be4, 0xff59a88c, 0xffd5a15b, 0xffa98bca, 0xffca7984, 0xff61a6b2).map { Color(it) }
private val charts = mapOf("bar" to "세로 막대", "horizontal" to "가로 막대", "line" to "꺾은선", "donut" to "도넛", "number" to "숫자")
private fun formatValue(value: Double) = java.text.DecimalFormat("#,##0.###").format(value)

@Composable
internal fun NoteChart(grid: NoteGrid, view: NoteView, rows: List<NoteRecord>, save: (NoteView) -> Unit, open: (NoteRecord) -> Unit) {
    val group = grid.columns.find { it.id == view.group } ?: grid.columns.firstOrNull() ?: return
    val metric = grid.columns.find { it.id == view.metric && it.type == "number" }
    val values = grid.chartValues(rows, group.id, metric?.id.orEmpty()).entries.toList()
    var drill by remember { mutableStateOf<String?>(null) }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        NoteChoice(charts[view.chart] ?: "세로 막대", charts.toList()) { save(view.copy(chart = it)) }
        NoteChoice(group.name, grid.columns.map { it.id to it.name }) { save(view.copy(group = it)) }
        NoteChoice(metric?.name?.let { "합계 · " + it } ?: "개수",
            listOf("" to "개수") + grid.columns.filter { it.type == "number" }.map { it.id to it.name }) { save(view.copy(metric = it)) }
    }
    if (values.isEmpty()) { Text("표시할 데이터가 없어요.", color = TextSecondary, fontSize = 13.sp); return }
    val axis = TextSecondary.copy(alpha = 0.5f)
    val positive = values.filter { it.value > 0 }
    if (view.chart == "number") Text(formatValue(values.sumOf { it.value }), color = TextPrimary, fontSize = 32.sp)
    else if (view.chart == "donut" && positive.isEmpty()) Text("도넛은 양수 값으로 표시해요.", color = TextSecondary)
    else Canvas(Modifier.fillMaxWidth().height(155.dp).padding(10.dp)) {
        val w = size.width
        val h = size.height
        val scale = values.maxOf { abs(it.value) }.takeIf { it > 0 } ?: 1.0
        val scaled = values.map { it.value / scale }
        val low = minOf(0.0, scaled.min()); val high = maxOf(0.0, scaled.max())
        val range = (high - low).takeIf { it > 0 } ?: 1.0
        fun fraction(v: Double) = ((v - low) / range).toFloat()
        val zero = fraction(0.0)
        when (view.chart) {
            "donut" -> {
                val total = positive.sumOf { it.value / scale }
                val side = minOf(h, w) * 0.8f
                var angle = -90f
                values.forEachIndexed { i, entry -> if (entry.value > 0) {
                    val sweep = (entry.value / scale / total * 360).toFloat()
                    drawArc(chartColors[i % chartColors.size], angle, sweep, false, Offset((w - side)/2, (h - side)/2),
                        Size(side, side), style = Stroke(side * 0.2f))
                    angle += sweep
                } }
            }
            "horizontal" -> {
                val step = h / scaled.size
                drawLine(axis, Offset(zero*w, 0f), Offset(zero*w, h))
                scaled.forEachIndexed { i, v ->
                    val x = fraction(v) * w
                    drawRect(chartColors[i % chartColors.size], Offset(minOf(x, zero*w), step*(i+0.15f)), Size(abs(x-zero*w), step*0.7f))
                }
            }
            else -> {
                val step = w / scaled.size
                val base = h * (1-zero)
                drawLine(axis, Offset(0f, base), Offset(w, base))
                var last: Offset? = null
                scaled.forEachIndexed { i, v ->
                    val p = Offset(step*(i+0.5f), (1-fraction(v))*h)
                    if (view.chart == "line") {
                        last?.let { drawLine(chartColors.first(), it, p, 2.dp.toPx()) }
                        drawCircle(chartColors.first(), 3.dp.toPx(), p); last = p
                    } else drawRect(chartColors[i % chartColors.size], Offset(step*(i+0.15f), minOf(base,p.y)), Size(step*0.7f,abs(p.y-base)))
                }
            }
        }
    }
    values.forEachIndexed { i, entry ->
        Row(Modifier.fillMaxWidth().clickable { drill = if (drill == entry.key) null else entry.key }.padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(8.dp).background(chartColors[i % chartColors.size], RoundedCornerShape(2.dp)))
            Text(entry.key, Modifier.weight(1f).padding(start = 8.dp), color = TextSecondary, fontSize = 13.sp)
            Text(formatValue(entry.value), color = TextPrimary, fontSize = 13.sp)
        }
        if (drill == entry.key) rows.filter { it.value(group.id).ifBlank { "미지정" } == entry.key }.forEach { row ->
            TextButton({ open(row) }) { Text(row.value(grid.columns.first().id).ifBlank { "제목 없음" }) }
        }
    }
}
