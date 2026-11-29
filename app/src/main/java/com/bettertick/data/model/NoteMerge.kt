package com.bettertick.data.model

/** A late save only replaces fields edited in this session. Server-side deletions stay deleted. */
private fun <T> edited(base: T, draft: T, remote: T) = if (base == draft) remote else draft

private fun <T> mergeById(base: List<T>, draft: List<T>, remote: List<T>, key: (T) -> String,
                          combine: (T, T, T) -> T): List<T> {
    if (base == draft) return remote
    if (base == remote) return draft
    val b = base.associateBy(key)
    val d = draft.associateBy(key)
    val r = remote.associateBy(key)
    val shared = b.keys.intersect(d.keys).intersect(r.keys)
    val reordered = base.map(key).filter(shared::contains) != draft.map(key).filter(shared::contains)
    val primary = if (reordered) draft else remote
    val secondary = if (reordered) remote else draft
    val order = primary.map(key).filter { it !in b || it in shared }.toMutableList()
    var after: String? = null
    secondary.forEach { item ->
        val id = key(item)
        if (id !in b && id !in order) order.add(after?.let { order.indexOf(it) + 1 } ?: 0, id)
        if (id in order) after = id
    }
    return order.map { id ->
        if (id in shared) combine(b.getValue(id), d.getValue(id), r.getValue(id))
        else d[id] ?: r.getValue(id)
    }
}

private fun mergeGrid(base: NoteGrid, draft: NoteGrid, remote: NoteGrid): NoteGrid {
    val columns = mergeById(base.columns, draft.columns, remote.columns, NoteProperty::id) { b, d, r ->
        r.copy(name = edited(b.name,d.name,r.name), type = edited(b.type,d.type,r.type))
    }
    val keys = columns.map { it.id }.toSet()
    val rows = mergeById(base.rows, draft.rows, remote.rows, NoteRecord::id) { b, d, r ->
        val values = r.values.toMutableMap()
        for (id in b.values.keys + d.values.keys) {
            if (b.values[id] != d.values[id]) d.values[id]?.let { values[id] = it } ?: values.remove(id)
        }
        r.copy(values = values.filterKeys(keys::contains), body = edited(b.body,d.body,r.body))
    }
    return NoteGrid(columns,rows)
}

fun mergeNoteBlocks(base: List<TaskMemo>, draft: List<TaskMemo>, remote: List<TaskMemo>): List<TaskMemo> =
    mergeById(base,draft,remote,TaskMemo::id) { b,d,r ->
        val grid = if (d.grid != b.grid && r.grid != b.grid && d.grid != null && r.grid != null)
            mergeGrid(b.noteGrid(),d.grid,r.grid) else edited(b.grid,d.grid,r.grid)
        r.copy(text = edited(b.text,d.text,r.text), kind = edited(b.kind,d.kind,r.kind),
            checked = edited(b.checked,d.checked,r.checked), day = edited(b.day,d.day,r.day),
            indent = edited(b.indent,d.indent,r.indent), color = edited(b.color,d.color,r.color),
            attachment = edited(b.attachment,d.attachment,r.attachment), pageId = edited(b.pageId,d.pageId,r.pageId),
            grid = grid, sourceId = edited(b.sourceId,d.sourceId,r.sourceId), sourcePageId = edited(b.sourcePageId,d.sourcePageId,r.sourcePageId),
            option = edited(b.option,d.option,r.option), view = edited(b.view,d.view,r.view),
            activeView = edited(b.activeView,d.activeView,r.activeView),
            views = mergeById(b.views,d.views,r.views,NamedNoteView::id) { prev, now, other ->
                other.copy(name = edited(prev.name,now.name,other.name), settings = edited(prev.settings,now.settings,other.settings))
            })
    }
