// PC-only display settings/attachments are cached per UID. The shared task contains
// only fields from the Android task schema, so strict Firestore rules accept it.
const shared = [
  "title",
  "notes",
  "listId",
  "tagIds",
  "dueDate",
  "createdAt",
  "completedAt",
  "priority",
  "repeatRule",
  "sortOrder",
  "durationMinutes",
  "reminders",
  "exceptions",
  "repeatEnd",
  "memos",
  "dayNotes",
  "attachments",
  "parentId",
  "kanbanColumn",
  "notionUrl",
  "leaves",
  "dayShifts",
  "completedDates",
  "checkWholeSeries",
  "abandonedAt",
] as const;
const extras = [
  "desktopAttachments",
  "isNote",
  "startDate",
  "dueTime",
  "repeatInterval",
  "repeatUntil",
  "repeatFromCompletion",
  "recurrenceDay",
  "recurrenceMonth",
  "repeatSource",
  "deletedAt",
  "section",
  "subtasks",
] as const;
type Fields = Record<string, unknown>;
export function desktopExtras(task: Fields): Fields {
  return Object.fromEntries(
    extras.filter((k) => task[k] !== undefined).map((k) => [k, task[k]]),
  );
}
export function taskFromWire(raw: Fields, local: Fields = {}): Fields {
  return {
    ...desktopExtras(local),
    ...raw,
    isCompleted: raw.completed ?? raw.isCompleted ?? false,
    pinned: raw.pinned ?? raw.isPinned ?? false,
    duration: raw.durationMinutes ?? raw.duration ?? 60,
    reminderMinutes: raw.reminders ?? raw.reminderMinutes ?? [],
  };
}
export function taskToWire(
  item: Fields,
  previous: Fields | undefined,
  restore: boolean,
): Fields {
  const normalized = {
    ...item,
    sortOrder:
      typeof item.sortOrder === "number"
        ? Math.round(item.sortOrder)
        : item.sortOrder,
    durationMinutes: item.duration ?? item.durationMinutes,
    reminders: item.reminderMinutes ?? item.reminders,
  } as Fields;
  const result: Fields = {};
  const add = (key: string, v: unknown) => {
    if (
      v !== undefined &&
      (!previous ||
        restore ||
        JSON.stringify(v) !== JSON.stringify(previous[key]))
    )
      result[key] = v;
  };
  if (!previous || restore) result.id = item.id;
  for (const k of shared) {
    if (
      previous &&
      !restore &&
      (k === "memos" ||
        (k === "notes" &&
          Array.isArray(previous.memos) &&
          previous.memos.some((m) => m?.kind)))
    )
      continue;
    add(k, normalized[k]);
  }
  // Kotlin's boolean bean getters serialize without 'is'. Keep both historical spellings in agreement.
  for (const [a, b, v] of [
    ["completed", "isCompleted", item.isCompleted],
    ["pinned", "isPinned", item.pinned],
  ] as const) {
    if (
      v !== undefined &&
      (!previous || restore || v !== (previous[a] ?? previous[b] ?? false))
    ) {
      result[a] = v;
      result[b] = v;
    }
  }
  return result;
}
