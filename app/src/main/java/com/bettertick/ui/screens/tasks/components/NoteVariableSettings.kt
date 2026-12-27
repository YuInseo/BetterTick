package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.bettertick.ui.screens.calendar.OptionCard
import com.bettertick.ui.screens.calendar.OptionPage
import com.bettertick.ui.theme.*
import java.time.LocalDate

@Composable
internal fun NoteVariableSettings(onBack: () -> Unit) {
    val store = NoteVariables.current
    var editing by rememberSaveable(store) { mutableStateOf<String?>(null) }
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(GroupedCard)
    val day = LocalDate.now()
    OptionPage(title = "메모 변수", onBack = onBack) {
        OptionCard {
            TextButton(onClick = { editing = "" }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Outlined.Add, null, tint = accent)
                Text("변수 만들기", color = accent)
            }
            for (entry in store.entries) {
                Row(Modifier.fillMaxWidth().clickable { editing = entry.name }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("$" + entry.name, color = accent, style = MaterialTheme.typography.titleMedium)
                        Text(entry.source.label + " · " + entry.valueOn(day),
                            color = p.textSecondary.readableOn(GroupedCard), style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Outlined.Edit, null, tint = accent, modifier = Modifier.size(19.dp))
                }
            }
        }
        Text("할 일 메모에 \$를 입력하고 변수를 고르세요. 반복 일정은 해당 날짜에 맞는 값을 보여 줘요.",
            Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodyMedium,
            color = p.textSecondary.readableOn(GroupedBackground))
        OptionCard {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text("기본 변수", color = p.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(MILITARY_PAYCHECK, color = accent, style = MaterialTheme.typography.bodyLarge)
                Text("군 월급 · " + militaryPaycheck(day), color = p.textSecondary.readableOn(GroupedCard),
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text("변수 설정은 이 기기의 로그인 계정에 저장돼요. 동기화되는 메모에는 변수 이름만 들어가요.",
            Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodySmall,
            color = p.textSecondary.readableOn(GroupedBackground))
    }
    editing?.let { name ->
        val original = store.entries.find { it.name == name }
        VariableDialog(store, original, name, day, onDismiss = { editing = null }, onSaved = { editing = null })
    }
}

@Composable
internal fun VariableSuggestions(query: String, day: LocalDate, onInsert: (String) -> Unit) {
    val store = NoteVariables.current
    var creating by rememberSaveable(store) { mutableStateOf(false) }
    val p = ThemeState.palette
    val tint = ThemeState.accentColor
    val fill = p.labelFill(tint)
    val ink = tint.readableOn(fill)
    val matches = store.entries.filter { it.name.startsWith(query, ignoreCase = true) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { creating = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
            Text("만들기")
        }
        LazyRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(matches, key = { it.name }) { entry ->
                TextButton(onClick = { onInsert(entry.name) },
                    modifier = Modifier.widthIn(max = 208.dp),
                    colors = ButtonDefaults.textButtonColors(containerColor = fill, contentColor = ink)) {
                    Text("$" + entry.name + " · " + entry.valueOn(day), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (reservedNames.any { it.startsWith(query, ignoreCase = true) } || "군월급".startsWith(query)) {
                item {
                    TextButton(onClick = { onInsert(MILITARY_PAYCHECK.drop(1)) },
                        modifier = Modifier.widthIn(max = 208.dp),
                        colors = ButtonDefaults.textButtonColors(containerColor = fill, contentColor = ink)) {
                        Text("군 월급 · " + militaryPaycheck(day), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    if (creating) VariableDialog(store, null, query, day, onDismiss = { creating = false }) {
        creating = false
        onInsert(it.name)
    }
}

@Composable
internal fun VariableDialog(
    store: NoteVariableStore, original: NoteVariable?, initial: String, date: LocalDate,
    onDismiss: () -> Unit, onSaved: (NoteVariable) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    var source by rememberSaveable { mutableStateOf(original?.source ?: NoteSource.DATE) }
    var value by rememberSaveable { mutableStateOf(original?.value.orEmpty()) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    val problem = variableNameError(name, store.entries.filterNot { it == original })
    val draft = NoteVariable(name, source, if (source == NoteSource.TEXT) value.trim() else "")
    val valid = problem == null && (source != NoteSource.TEXT || value.isNotBlank())
    if (deleting && original != null) {
        AlertDialog(onDismissRequest = { deleting = false }, containerColor = p.surface,
            title = { Text("$" + original.name + " 변수를 삭제할까요?") },
            text = { Text("기존 메모에는 변수 이름이 그대로 남아요.") },
            confirmButton = { TextButton(onClick = { store.delete(original); onDismiss() }) {
                Text("삭제", color = MaterialTheme.colorScheme.error.readableOn(p.surface))
            } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("취소") } })
        return
    }
    AlertDialog(
        onDismissRequest = { if (choosing) choosing = false else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = Modifier.systemBarsPadding().imePadding().padding(horizontal = 20.dp),
        containerColor = p.surface,
        title = { Text(when { choosing -> "연결할 값"; original == null -> "변수 만들기"; else -> "변수 편집" }) },
        text = {
            key(choosing) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (choosing) 0.dp else 12.dp)) {
                    if (choosing) {
                        NoteSource.entries.filter { it != NoteSource.LEAVE }.forEach { option ->
                            Row(Modifier.fillMaxWidth().clickable { source = option; choosing = false }
                                .heightIn(min = 50.dp).padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(option.label, Modifier.weight(1f), color = if (source == option) accent else p.textPrimary,
                                    style = MaterialTheme.typography.bodyLarge)
                                if (source == option) Icon(Icons.Outlined.Check, "선택됨", tint = accent)
                            }
                        }
                    } else {
                        OutlinedTextField(name, { name = it.trim().removePrefix("$") },
                            modifier = Modifier.fillMaxWidth().testTag("variable-name"), singleLine = true,
                            label = { Text("변수 이름") }, placeholder = { Text("예시  월급") },
                            prefix = { Text("$") }, isError = name.isNotEmpty() && problem != null)
                        if (name.isNotEmpty() && problem != null) {
                            Text(problem, color = MaterialTheme.colorScheme.error.readableOn(p.surface))
                        }
                        Row(Modifier.fillMaxWidth().clickable { choosing = true }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("연결할 값", Modifier.weight(1f), color = p.textPrimary)
                            Text(source.label, color = accent)
                            Icon(Icons.Outlined.ExpandMore, null, tint = accent)
                        }
                        if (source == NoteSource.TEXT) {
                            OutlinedTextField(value, { value = it }, label = { Text("표시할 값") },
                                modifier = Modifier.fillMaxWidth().testTag("variable-value"), singleLine = true)
                        }
                        val fill = p.labelFill(accent)
                        Column(Modifier.fillMaxWidth().background(fill, RoundedCornerShape(14.dp)).padding(14.dp)) {
                            Text(if (source == NoteSource.TEXT) "미리보기" else "${date.monthValue}월 ${date.dayOfMonth}일 기준",
                                style = MaterialTheme.typography.labelMedium, color = p.textSecondary.readableOn(fill))
                            Text(draft.valueOn(date).ifBlank { "값을 입력해 주세요" }, color = accent.readableOn(fill),
                                style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        if (original != null) {
                            TextButton(onClick = { deleting = true }) {
                                Text("변수 삭제", color = MaterialTheme.colorScheme.error.readableOn(p.surface))
                            }
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = { if (choosing) choosing = false else onDismiss() }) { Text("취소") } },
        confirmButton = {
            if (!choosing) TextButton(enabled = valid, onClick = { store.save(original, draft); onSaved(draft) }) {
                Text("저장")
            }
        }
    )
}
