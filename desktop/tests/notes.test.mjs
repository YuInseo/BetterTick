import { test } from "node:test";
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import { buildSync } from "esbuild";

async function load(path) {
  const source = buildSync({
    entryPoints: [fileURLToPath(new URL(path, import.meta.url))],
    format: "esm",
    bundle: true,
    write: false,
  }).outputFiles[0].text;
  return import(
    "data:text/javascript;base64," + Buffer.from(source).toString("base64")
  );
}
const { applyNoteEdit, activeView, visibleRecords } =
  await load("../src/noteData.ts");
const { taskFromWire, taskToWire } = await load("../src/taskWire.ts");
const task = {
  id: "test",
  title: "어부",
  completed: true,
  notes: "",
  parentId: "parent",
  memos: [
    {
      id: "db",
      kind: "database",
      text: "강 물고기",
      unknownField: "keep",
      grid: {
        columns: [
          { id: "name", name: "이름", type: "text" },
          { id: "count", name: "수", type: "number" },
        ],
        rows: [
          { id: "bass", values: { name: "배스", count: "10" }, body: "서식지" },
          { id: "carp", values: { name: "잉어", count: "2" } },
        ],
      },
      views: [
        {
          id: "small",
          name: "수량순",
          settings: { sort: "count", layout: "table" },
        },
      ],
      activeView: "small",
    },
    { id: "chart", kind: "chart", sourceId: "db", view: { metric: "count" } },
    { id: "hidden", kind: "text", day: "2026-11-29", text: "날짜 메모" },
    { id: "future", kind: "future", futureData: { nested: [1, 2] } },
  ],
};
test("PC cell edits retain Android IDs, per-view settings, dates and unknown block fields", () => {
  const next = applyNoteEdit(task, {
    action: "cell",
    id: "db",
    row: "carp",
    column: "count",
    value: "22",
  });
  assert.equal(next.memos[0].grid.rows[1].values.count, "22");
  assert.deepEqual(next.memos.slice(1), task.memos.slice(1));
  assert.equal(next.memos[0].unknownField, "keep");
  assert.deepEqual(
    visibleRecords(task.memos[0].grid, activeView(task.memos[0])).map(
      (r) => r.id,
    ),
    ["carp", "bass"],
  );
  assert.match(next.notes, /잉어 \| 22/);
  assert.doesNotMatch(next.notes, /날짜 메모/);
});
test("retrying inserts or independent cell edits does not duplicate or discard data", () => {
  const op = {
    action: "row",
    id: "db",
    row: { id: "trout", values: { name: "송어" } },
  };
  const one = applyNoteEdit(task, op),
    two = applyNoteEdit(one, op);
  assert.deepEqual(one, two);
  const a = applyNoteEdit(two, {
    action: "cell",
    id: "db",
    row: "bass",
    column: "name",
    value: "배스 (bass)",
  });
  const b = applyNoteEdit(a, {
    action: "cell",
    id: "db",
    row: "bass",
    column: "count",
    value: "3",
  });
  assert.deepEqual(b.memos[0].grid.rows[0].values, {
    name: "배스 (bass)",
    count: "3",
  });
});
test("ordinary task updates omit memo arrays and desktop-only fields from the wire", () => {
  const pc = taskFromWire(task, { isNote: true });
  const changes = taskToWire(
    { ...pc, title: "도감", memos: [], subtasks: [{}] },
    task,
    false,
  );
  assert.equal(changes.title, "도감");
  for (const k of [
    "memos",
    "notes",
    "desktopAttachments",
    "isNote",
    "subtasks",
    "parentId",
  ])
    assert.ok(!(k in changes));
  assert.equal(pc.isCompleted, true);
  const created = taskToWire({ ...pc, id: "copy" }, undefined, false);
  assert.equal(created.completed, true);
  assert.deepEqual(created.memos, task.memos);
});
