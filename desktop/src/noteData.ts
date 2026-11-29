import type { Task } from "./domain";

export type Property = { id: string; name: string; type: string };
export type NoteRow = {
  id: string;
  values: Record<string, string>;
  body?: string;
};
export type Grid = { columns: Property[]; rows: NoteRow[] };
export type ViewSettings = {
  layout?: string;
  group?: string;
  metric?: string;
  chart?: string;
  sort?: string;
  descending?: boolean;
  filter?: string;
  match?: string;
  hidden?: string[];
};
export type Memo = {
  id: string;
  kind?: string;
  text?: string;
  day?: string;
  indent?: number;
  checked?: boolean;
  grid?: Grid | null;
  view?: ViewSettings | null;
  sourceId?: string;
  sourcePageId?: string;
  views?: { id: string; name: string; settings: ViewSettings }[];
  activeView?: string;
  pageId?: string;
  option?: string;
  attachment?: string;
  color?: string;
};
export type NoteEdit =
  | { action: "block"; block: Memo }
  | { action: "text"; id: string; text: string }
  | { action: "check"; id: string; checked: boolean }
  | { action: "source"; id: string; sourceId: string; sourcePageId: string }
  | { action: "view"; id: string; viewId: string }
  | { action: "cell"; id: string; row: string; column: string; value: string }
  | { action: "body"; id: string; row: string; value: string }
  | { action: "row"; id: string; row: NoteRow }
  | { action: "column"; id: string; column: Property };

export function gridFor(block: Memo): Grid {
  if (block.grid) return block.grid;
  const simple = block.kind === "table" || block.kind === "columns";
  if (simple)
    return {
      columns: ["a", "b"].map((id, i) => ({
        id,
        name: "열 " + (i + 1),
        type: "text",
      })),
      rows: (block.kind === "table" ? ["first", "second"] : ["first"]).map(
        (id) => ({ id, values: {} }),
      ),
    };
  return {
    columns: [
      {
        id: "name",
        name: block.kind === "chart" ? "항목" : "이름",
        type: "text",
      },
      block.kind === "chart"
        ? { id: "value", name: "값", type: "number" }
        : { id: "status", name: "상태", type: "select" },
    ],
    rows: [],
  };
}
export const activeView = (block: Memo): ViewSettings =>
  (block.views?.find((v) => v.id === block.activeView) ?? block.views?.[0])
    ?.settings ??
  block.view ??
  (block.kind === "chart" && !block.sourceId ? { metric: "value" } : {});

export function commonNotes(blocks: Memo[]) {
  return blocks
    .filter((b) => !b.day)
    .flatMap((b) => {
      const s = b.text ?? "",
        pad = "  ".repeat(Math.min(4, Math.max(0, b.indent ?? 0)));
      switch (b.kind) {
        case "image":
        case "file":
        case "toc":
          return [];
        case "divider":
          return "---";
        case "heading":
        case "toggle_h1":
          return "# " + s;
        case "heading2":
        case "toggle_h2":
          return "## " + s;
        case "heading3":
        case "toggle_h3":
          return "### " + s;
        case "todo":
          return pad + (b.checked ? "- [x] " : "- [ ] ") + s;
        case "bullet":
        case "toggle":
          return pad + "- " + s;
        case "numbered":
          return pad + "1. " + s;
        case "quote":
        case "callout":
          return "> " + s;
        case "code":
          return "```\n" + s + "\n```";
        case "page":
        case "page_link":
          return pad + "📄 " + (s || "제목 없음");
        case "database":
        case "chart":
        case "table":
        case "columns": {
          const g = b.grid;
          return [
            s,
            ...(g
              ? [
                  g.columns.map((c) => c.name).join(" | "),
                  ...g.rows.map(
                    (row) =>
                      g.columns.map((c) => row.values[c.id] ?? "").join(" | ") +
                      (row.body ? "\n" + row.body : ""),
                  ),
                ]
              : []),
          ]
            .filter((v, i) => i !== 0 || !!v)
            .join("\n");
        }
        default:
          return pad + s;
      }
    })
    .join("\n")
    .slice(0, 200000);
}

/** Reapply a single edit to the latest task; never reconstruct an Android memo from only known fields. */
export class NoteEditConflict extends Error {}

export function applyNoteEdit(
  task: Pick<Task, "memos" | "notes">,
  op: NoteEdit,
): { memos: Memo[]; notes: string } {
  let blocks = task.memos ?? [];
  if (!blocks.some((b) => b.kind) && task.notes?.trim()) {
    blocks = [
      { id: "legacy-desktop-notes", kind: "text", text: task.notes },
      ...blocks,
    ];
  }
  if (op.action === "block") {
    if (!blocks.some((b) => b.id === op.block.id)) {
      if (blocks.length >= 1000)
        throw new NoteEditConflict("블록은 1,000개까지 저장할 수 있어요.");
      blocks = [...blocks, op.block];
    }
  } else {
    if (!blocks.some((b) => b.id === op.id))
      throw new NoteEditConflict("원본 블록을 찾을 수 없어요.");
    blocks = blocks.map((b) => {
      if (b.id !== op.id) return b;
      switch (op.action) {
        case "text":
          return { ...b, text: op.text };
        case "check":
          return { ...b, checked: op.checked };
        case "source":
          return {
            ...b,
            sourceId: op.sourceId,
            sourcePageId: op.sourcePageId,
            view: null,
            views: [],
            activeView: "",
          };
        case "view": {
          const view = b.views?.find((v) => v.id === op.viewId);
          return view ? { ...b, activeView: view.id, view: view.settings } : b;
        }
      }
      const g = gridFor(b);
      if (op.action === "column")
        return {
          ...b,
          grid: {
            ...g,
            columns: g.columns.some((c) => c.id === op.column.id)
              ? g.columns
              : [...g.columns, op.column],
          },
        };
      if (op.action === "row")
        return {
          ...b,
          grid: {
            ...g,
            rows: g.rows.some((r) => r.id === op.row.id)
              ? g.rows
              : [...g.rows, op.row],
          },
        };
      if (
        !g.rows.some((r) => r.id === op.row) ||
        (op.action === "cell" && !g.columns.some((c) => c.id === op.column))
      )
        throw new NoteEditConflict("원본 행이나 열이 삭제되었어요.");
      return {
        ...b,
        grid: {
          ...g,
          rows: g.rows.map((r) =>
            r.id !== op.row
              ? r
              : op.action === "body"
                ? { ...r, body: op.value }
                : { ...r, values: { ...r.values, [op.column]: op.value } },
          ),
        },
      };
    });
  }
  return { memos: blocks, notes: commonNotes(blocks) };
}

export function visibleRecords(g: Grid, view: ViewSettings) {
  const rows = g.rows.filter(
    (r) =>
      !view.filter ||
      !g.columns.some((c) => c.id === view.filter) ||
      (r.values[view.filter] ?? "")
        .toLocaleLowerCase()
        .includes((view.match ?? "").toLocaleLowerCase()),
  );
  const col = g.columns.find((c) => c.id === view.sort);
  if (!col) return rows;
  return rows.sort((a, b) => {
    const av = a.values[col.id] || "",
      bv = b.values[col.id] || "";
    const delta =
      col.type === "number"
        ? (Number(av) || 0) - (Number(bv) || 0)
        : av.localeCompare(bv);
    return view.descending ? -delta : delta;
  });
}
