package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bettertick.data.model.ShiftDetection
import com.bettertick.data.model.matchedPrefixLength
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindName
import com.bettertick.ui.components.DropdownMenu
import com.bettertick.ui.screens.more.WorkStartPickerDialog
import com.bettertick.ui.screens.more.workplaceRotationKinds
import com.bettertick.ui.theme.DarkCard
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private enum class ShiftRepeatEnd(val label: String, val months: Long? = null) {
    Forever("끝없이"), ThreeMonths("3개월", 3), SixMonths("6개월", 6), OneYear("1년", 12), Custom("날짜 선택")
}

private val shiftPresets = mapOf(
    "주야비휴" to listOf("주", "야", "비", "휴"),
    "주주야야비비" to listOf("주", "주", "야", "야", "비", "비"),
    "당비휴" to listOf("당직", "비", "휴")
)
private const val MAX_SLOTS = 31
private val shortDay = DateTimeFormatter.ofPattern("M/d (E)", Locale.KOREAN)
private val rangeDay = DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.KOREAN)
private val fullDay = DateTimeFormatter.ofPattern("yyyy년 M월 d일", Locale.KOREAN)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftRotationDialog(
    detection: ShiftDetection,
    onDismiss: () -> Unit,
    workplaceEnd: LocalDate? = null,
    existingDays: Set<LocalDate> = emptySet(),
    periodError: ((LocalDate, LocalDate) -> String?)? = null,
    onApply: (start: LocalDate, pattern: List<String>, end: LocalDate?) -> Unit
) {
    com.bettertick.update.ProtectEditFromUpdate()
    // Use a saved list of strings and replace it on edit so rotation preserves empty slots too.
    var slots by rememberSaveable(detection) {
        mutableStateOf<List<String>>(ArrayList(detection.pattern.ifEmpty { shiftPresets.values.first() }))
    }
    var repeatEnd by rememberSaveable(detection) { mutableStateOf(ShiftRepeatEnd.Forever) }
    var customEndKey by rememberSaveable(detection) { mutableStateOf<String?>(null) }
    var choosingEnd by rememberSaveable(detection) { mutableStateOf(false) }

    val explicit = periodError != null
    var startKey by rememberSaveable(detection) { mutableStateOf(detection.start.toString()) }
    var choosingStart by rememberSaveable(detection) { mutableStateOf(false) }
    val start = if (explicit) LocalDate.parse(startKey) else detection.start
    val skip = if (explicit) 0 else matchedPrefixLength(detection.run, slots)
    val from = start.plusDays(skip.toLong())
    val customEnd = customEndKey?.let { LocalDate.parse(it) }
    val requestedEnd = if (explicit || repeatEnd == ShiftRepeatEnd.Custom) customEnd
        else repeatEnd.months?.let { from.plusMonths(it).minusDays(1) }
    val kinds = slots.map(::shiftKind)
    // The dashboard requires the exact dates picked. Only the workplace flow caps the end.
    val limit = if (explicit) null else workplaceEnd
    val preview = remember(from, kinds, requestedEnd, limit, existingDays, skip) {
        previewShiftPattern(from, kinds, requestedEnd, limit, existingDays, skip)
    }
    val error = customEnd?.let { periodError?.invoke(start, it) } ?: preview.error
    val canApply = error == null && (!explicit || customEnd != null)
    val secondary = TextSecondary.readableOn(DarkSurface)
    val accent = MaterialTheme.colorScheme.primary.readableOn(DarkSurface)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = 680.dp)
                .clip(RoundedCornerShape(24.dp)).background(DarkSurface)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text("근무 패턴 반복", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Spacer(Modifier.height(10.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                if (explicit) {
                    WorkRangeFields(start, customEnd, onStart = { choosingStart = true }, onEnd = { choosingEnd = true })
                    FlowRow(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (customEnd != null && customEnd >= start) {
                            val count = ChronoUnit.DAYS.between(start, customEnd) + 1
                            Text("총 ${count}일", Modifier.testTag("work-range-count"),
                                style = MaterialTheme.typography.labelLarge, color = accent)
                        }
                        Text("종일 근무 등록 · 종료일 포함", style = MaterialTheme.typography.bodySmall, color = secondary)
                    }
                    Text("근무 패턴 · ${slots.size}일 주기", style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary)
                } else {
                    Text("${start.format(fullDay)} 시작 · ${slots.size}일 주기",
                        style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    shiftPresets.forEach { (name, preset) ->
                        FilterChip(selected = kinds == preset, onClick = { slots = ArrayList(preset) },
                            label = { Text(name) })
                    }
                }

                if (!explicit) {
                    Spacer(Modifier.height(8.dp))
                    Text("반복 종료", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShiftRepeatEnd.entries.forEach { option ->
                            val label = if (option == ShiftRepeatEnd.Forever && workplaceEnd != null) "재직 기간" else option.label
                            FilterChip(
                                selected = option == repeatEnd,
                                onClick = {
                                    if (option == ShiftRepeatEnd.Custom) choosingEnd = true
                                    else repeatEnd = option
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (preview.end != null) {
                        val limited = workplaceEnd != null && (requestedEnd == null || requestedEnd > workplaceEnd)
                        Text(if (limited) "재직 기간에 맞춰 ${preview.end.format(fullDay)}까지 등록해요."
                            else "${preview.end.format(fullDay)}까지 등록해요.",
                            style = MaterialTheme.typography.bodySmall, color = secondary)
                    }
                }

                if (preview.days.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text("미리보기 · ${from.format(shortDay)} – ${preview.days.last().date.format(shortDay)}",
                        style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    PreviewGrid(preview.days)
                    if (preview.days.any { it.existing }) {
                        Text("‘기존’으로 표시된 날은 직접 등록한 근무를 유지해요.",
                            Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = secondary)
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("근무 순서", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("‘일정 없음’을 고르면 그날은 비워 두고 다음 순서로 넘어가요.",
                    Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = secondary)
                kinds.forEachIndexed { index, kind ->
                    SlotRow(
                        index = index,
                        date = start.plusDays(index.toLong()),
                        kind = kind,
                        canRemove = slots.size > 1,
                        onValueChange = { slots = ArrayList(slots).apply { set(index, it) } },
                        onRemove = { slots = ArrayList(slots).apply { removeAt(index) } }
                    )
                }
                if (slots.size < MAX_SLOTS) {
                    TextButton(onClick = { slots = ArrayList(slots).apply { add("") } }) {
                        Icon(Icons.Default.Add, null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("하루 추가", color = accent)
                    }
                }
            }
            error?.let {
                Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error.readableOn(DarkSurface))
            }
            FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("취소", color = secondary) }
                Button(
                    modifier = if (explicit) Modifier.testTag("work-range-submit") else Modifier,
                    enabled = canApply,
                    onClick = { if (canApply) onApply(start, slots, preview.end) }
                ) {
                    Text(if (explicit) "근무 등록" else "반복 적용")
                }
            }
        }
    }

    if (explicit && choosingStart) {
        WorkStartPickerDialog(
            initial = start, title = "반복 시작일",
            onDismiss = { choosingStart = false },
            onPick = { startKey = it.toString(); choosingStart = false }
        )
    }
    if (choosingEnd) {
        WorkStartPickerDialog(
            initial = if (explicit) customEnd ?: start
                else (customEnd ?: preview.end ?: from).coerceIn(LocalDate.of(1900, 1, 1), LocalDate.of(2100, 12, 31)),
            title = "반복 종료일",
            onDismiss = { choosingEnd = false },
            onPick = {
                customEndKey = it.toString()
                repeatEnd = ShiftRepeatEnd.Custom
                choosingEnd = false
            }
        )
    }
}

@Composable
private fun WorkRangeFields(start: LocalDate, end: LocalDate?, onStart: () -> Unit, onEnd: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale
        if (scale > 1.2f || maxWidth < 244.dp * scale) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkRangeField("시작일", start, "work-range-start", Modifier.fillMaxWidth(), onStart)
                WorkRangeField("종료일", end, "work-range-end", Modifier.fillMaxWidth(), onEnd)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkRangeField("시작일", start, "work-range-start", Modifier.weight(1f), onStart)
                WorkRangeField("종료일", end, "work-range-end", Modifier.weight(1f), onEnd)
            }
        }
    }
}

@Composable
private fun WorkRangeField(label: String, date: LocalDate?, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val fill = accent.copy(alpha = if (date == null) .13f else .07f).compositeOver(DarkSurface)
    Column(modifier.testTag(tag).clip(RoundedCornerShape(14.dp)).background(fill)
        .clickable(role = Role.Button, onClickLabel = "$label 선택", onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = TextSecondary.readableOn(fill),
                style = MaterialTheme.typography.labelMedium)
            Icon(Icons.Default.ArrowDropDown, null, tint = accent.readableOn(fill), modifier = Modifier.size(18.dp))
        }
        Text(date?.format(rangeDay) ?: "날짜 선택", Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.titleSmall,
            color = (if (date == null) accent else TextPrimary).readableOn(fill))
    }
}

@Composable
private fun SlotRow(
    index: Int,
    date: LocalDate,
    kind: String,
    canRemove: Boolean,
    onValueChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    var showKinds by remember { mutableStateOf(false) }
    val label = shiftKindName(kind).ifEmpty { "일정 없음" }
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DarkCard)
                    .clickable(role = Role.Button, onClickLabel = "근무 종류 선택") { showKinds = true }
                    .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${index + 1}일차", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Text(date.format(shortDay), style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary.readableOn(DarkCard))
                }
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    color = (shiftColor(kind) ?: TextSecondary).readableOn(DarkCard))
                Icon(Icons.Default.ArrowDropDown, null, tint = TextSecondary.readableOn(DarkCard))
            }
            DropdownMenu(expanded = showKinds, onDismissRequest = { showKinds = false }) {
                (workplaceRotationKinds + "").forEach { value ->
                    DropdownMenuItem(
                        text = { Text(shiftKindName(value).ifEmpty { "일정 없음" }) },
                        onClick = { showKinds = false; onValueChange(value) }
                    )
                }
            }
        }
        IconButton(
            enabled = canRemove, onClick = onRemove,
            colors = IconButtonDefaults.iconButtonColors(contentColor = TextPrimary.readableOn(DarkSurface))
        ) {
            Icon(Icons.Default.Close, "${index + 1}일차 삭제", Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PreviewGrid(days: List<ShiftPreviewDay>) {
    val columns = if (LocalDensity.current.fontScale > 1.3f) 4 else 7
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        days.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { day ->
                    val ink = if (day.existing) TextSecondary else shiftColor(day.kind) ?: TextSecondary
                    val background = ink.copy(alpha = .12f).compositeOver(DarkSurface)
                    val label = if (day.existing) "기존" else day.kind.ifBlank { "–" }
                    val description = if (day.existing) "기존 근무 유지" else shiftKindName(day.kind).ifBlank { "일정 없음" }
                    Column(
                        Modifier.weight(1f).background(background, RoundedCornerShape(8.dp))
                            .clearAndSetSemantics { contentDescription = "${day.date.format(fullDay)} $description" }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary.readableOn(background))
                        Text(label, style = MaterialTheme.typography.labelMedium, color = ink.readableOn(background))
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
