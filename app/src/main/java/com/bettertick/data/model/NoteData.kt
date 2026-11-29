package com.bettertick.data.model

import java.util.UUID

/** Stable property/record keys keep edits and references intact after renaming or sorting. */
data class NoteProperty(val id: String = "", val name: String = "", val type: String = "text")
data class NoteRecord(val id: String = "", val values: Map<String, String> = emptyMap(), val body: String = "")
data class NoteGrid(val columns: List<NoteProperty> = emptyList(), val rows: List<NoteRecord> = emptyList()) {
    fun put(record: NoteRecord): NoteGrid = copy(rows = if (rows.any { it.id == record.id })
        rows.map { if (it.id == record.id) record else it } else rows + record)

    fun removeColumn(id: String) = copy(columns = columns.filterNot { it.id == id },
        rows = rows.map { it.copy(values = it.values - id) })
}
data class NamedNoteView(val id: String = "", val name: String = "", val settings: NoteView = NoteView())

data class NoteView(
    val layout: String = "table", val group: String = "", val metric: String = "",
    val chart: String = "bar", val sort: String = "", val descending: Boolean = false,
    val filter: String = "", val match: String = "", val hidden: List<String> = emptyList()
)

fun TaskMemo.noteGrid(): NoteGrid = grid ?: when (kind) {
    NoteBlockKind.TABLE, NoteBlockKind.COLUMNS -> NoteGrid(
        listOf(NoteProperty("a", "열 1"), NoteProperty("b", "열 2")),
        listOf(NoteRecord("first")) + if (kind == NoteBlockKind.TABLE) listOf(NoteRecord("second")) else emptyList())
    NoteBlockKind.CHART -> NoteGrid(listOf(NoteProperty("name", "항목"), NoteProperty("value", "값", "number")))
    else -> NoteGrid(listOf(NoteProperty("name", "이름"), NoteProperty("status", "상태", "select")))
}

fun NoteRecord.value(key: String) = values[key].orEmpty()
fun newNoteKey(): String = UUID.randomUUID().toString()

fun NoteGrid.records(view: NoteView, query: String = ""): List<NoteRecord> {
    val filtered = rows.filter { row ->
        (view.filter.isEmpty() || columns.none { it.id == view.filter } ||
            row.value(view.filter).contains(view.match, ignoreCase = true)) &&
            (query.isBlank() || row.body.contains(query, true) || row.values.values.any { it.contains(query, true) })
    }
    val property = columns.find { it.id == view.sort } ?: return filtered
    val order = if (property.type == "number") compareBy<NoteRecord> { it.value(property.id).toDoubleOrNull() }
        else compareBy(String.CASE_INSENSITIVE_ORDER) { row: NoteRecord -> row.value(property.id) }
    return filtered.sortedWith(if (view.descending) order.reversed() else order)
}

fun NoteGrid.chartValues(records: List<NoteRecord>, group: String, metric: String): Map<String, Double> {
    val column = columns.find { it.id == group } ?: columns.firstOrNull() ?: return emptyMap()
    val result = linkedMapOf<String, Double>()
    records.forEach { row ->
        val key = row.value(column.id).ifBlank { "미지정" }
        val value = if (metric.isEmpty()) 1.0 else row.value(metric).toDoubleOrNull()?.takeIf { it.isFinite() }
        if (value != null) result[key] = (result.getOrDefault(key, 0.0) + value).takeIf { it.isFinite() } ?: result.getOrDefault(key, 0.0)
    }
    return result
}

fun NoteGrid.plainText() = buildString {
    append(columns.joinToString(" | ") { it.name })
    for (row in rows) {
        append('\n')
        append(columns.joinToString(" | ") { row.value(it.id) })
        if (row.body.isNotBlank()) append("\n" + row.body)
    }
}
