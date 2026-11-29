import { useEffect, useState } from "react";
import type { Task } from "./domain";
import {
  activeView,
  gridFor,
  visibleRecords,
  type Memo,
  type NoteEdit,
} from "./noteData";
import "./noteBlocks.css";

type Props = {
  task: Task;
  tasks: Task[];
  preview: boolean;
  apply: (task: string, edit: NoteEdit) => void;
  open: (id: string) => void;
};

function EditText({
  value,
  label,
  save,
  readonly,
}: {
  value: string;
  label: string;
  save: (s: string) => void;
  readonly: boolean;
}) {
  const [draft, setDraft] = useState(value);
  const [dirty, setDirty] = useState(false);
  useEffect(() => {
    if (!dirty) setDraft(value);
  }, [value, dirty]);
  if (readonly) return <span className="note-value">{value || "—"}</span>;
  return (
    <textarea
      aria-label={label}
      placeholder={label}
      value={draft}
      rows={Math.max(1, Math.min(5, draft.split("\n").length))}
      onChange={(e) => {
        setDraft(e.target.value);
        setDirty(true);
      }}
      onBlur={() => {
        if (dirty && draft !== value) save(draft);
        setDirty(false);
      }}
    />
  );
}

function DataBlock({
  block,
  task,
  tasks,
  preview,
  apply,
  open,
}: Props & { block: Memo }) {
  const [opened, setOpened] = useState("");
  const [search, setSearch] = useState("");
  const [pickSource, setPickSource] = useState(false);
  const linked = block.kind === "chart" || block.kind === "linked_database";
  const owner = block.sourcePageId
    ? tasks.find((t) => t.id === block.sourcePageId)
    : task;
  const src =
    linked && (block.sourceId || block.kind === "linked_database")
      ? owner?.memos?.find(
          (m) => m.id === block.sourceId && m.kind === "database",
        )
      : block;
  const view = activeView(block);
  const g = src && gridFor(src);
  const rows = g
    ? visibleRecords(g, view).filter((r) =>
        [...Object.values(r.values), r.body ?? ""]
          .join(" ")
          .toLowerCase()
          .includes(search.toLowerCase()),
      )
    : [];
  const columns =
    g?.columns.filter((c, i) => !i || !view.hidden?.includes(c.id)) ?? [];
  const isChart = block.kind === "chart" || view.layout === "chart";
  const simple = block.kind === "table" || block.kind === "columns";
  const external = !!block.sourcePageId && block.sourcePageId !== task.id;
  const readonly = preview || external;
  const row = rows.find((r) => r.id === opened);
  const group =
    g?.columns.find((c) => c.id === view.group)?.id ?? g?.columns[0]?.id ?? "";
  const metric = g?.columns.find(
    (c) => c.type === "number" && c.id === view.metric,
  );
  const values = new Map<string, number>();
  for (const r of rows) {
    const key = r.values[group] || "미지정";
    const raw = metric ? r.values[metric.id]?.trim() : "1";
    const n = Number(raw);
    if (raw && Number.isFinite(n)) values.set(key, (values.get(key) ?? 0) + n);
  }
  const setCell = (r: string, col: string, value: string) => {
    if (src && owner && !readonly)
      apply(owner.id, {
        action: "cell",
        id: src.id,
        row: r,
        column: col,
        value,
      });
  };
  return (
    <section className="note-data">
      {block.day && <small>{block.day}</small>}
      <header>
        <EditText
          value={block.text ?? ""}
          label={
            simple ? "표 제목" : isChart ? "차트 제목" : "데이터베이스 제목"
          }
          readonly={preview}
          save={(text) =>
            apply(task.id, { action: "text", id: block.id, text })
          }
        />
        {external && owner && (
          <button onClick={() => open(owner.id)}>원본에서 편집</button>
        )}
        {linked && !preview && (
          <button onClick={() => setPickSource(!pickSource)}>원본 선택</button>
        )}
      </header>
      {linked && (!src || pickSource) && !preview && (
        <select
          aria-label="데이터베이스 원본"
          value=""
          onChange={(e) => {
            if (!e.target.value) return;
            const [pageId, id] = JSON.parse(e.target.value) as [string, string];
            apply(task.id, {
              action: "source",
              id: block.id,
              sourceId: id,
              sourcePageId: pageId === task.id ? "" : pageId,
            });
            setPickSource(false);
          }}
        >
          <option value="">원본 선택</option>
          {block.kind === "chart" && (
            <option value={JSON.stringify([task.id, ""])}>직접 입력</option>
          )}
          {tasks.flatMap((t) =>
            (t.memos ?? [])
              .filter(
                (m) =>
                  m.kind === "database" &&
                  (!m.day || (t.id === task.id && m.day === block.day)),
              )
              .map((m) => (
                <option key={t.id + m.id} value={JSON.stringify([t.id, m.id])}>
                  {t.title} › {m.text || "데이터베이스"}
                </option>
              )),
          )}
        </select>
      )}
      {src && g && owner ? (
        <>
          {!simple && (
            <div className="note-tools">
              {Boolean(block.views?.length) && (
                <select
                  aria-label="저장된 보기"
                  value={block.activeView || block.views![0].id}
                  disabled={preview}
                  onChange={(e) =>
                    apply(task.id, {
                      action: "view",
                      id: block.id,
                      viewId: e.target.value,
                    })
                  }
                >
                  {block.views!.map((v) => (
                    <option key={v.id} value={v.id}>
                      {v.name}
                    </option>
                  ))}
                </select>
              )}
              <input
                aria-label="레코드 검색"
                placeholder="레코드 검색"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
          )}
          {isChart && <Chart values={[...values]} kind={view.chart ?? "bar"} />}
          <div className="note-grid-scroll">
            <table>
              <thead>
                <tr>
                  {columns.map((c) => (
                    <th key={c.id}>{c.name}</th>
                  ))}
                  {!simple && <th />}
                </tr>
              </thead>
              <tbody>
                {rows.map((r) => (
                  <tr key={r.id}>
                    {columns.map((c) => (
                      <td key={c.id}>
                        {c.type === "check" ? (
                          <input
                            aria-label={c.name}
                            type="checkbox"
                            checked={r.values[c.id] === "true"}
                            disabled={readonly}
                            onChange={(e) =>
                              setCell(r.id, c.id, String(e.target.checked))
                            }
                          />
                        ) : (
                          <EditText
                            value={r.values[c.id] ?? ""}
                            label={c.name}
                            readonly={readonly}
                            save={(s) => setCell(r.id, c.id, s)}
                          />
                        )}
                      </td>
                    ))}
                    {!simple && (
                      <td>
                        <button
                          onClick={() => setOpened(opened === r.id ? "" : r.id)}
                        >
                          열기
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {row && (
            <EditText
              label="레코드 본문"
              value={row.body ?? ""}
              readonly={readonly}
              save={(value) =>
                apply(owner.id, {
                  action: "body",
                  id: src.id,
                  row: row.id,
                  value,
                })
              }
            />
          )}
          {!readonly && (
            <div className="note-tools">
              <button
                onClick={() =>
                  apply(owner.id, {
                    action: "row",
                    id: src.id,
                    row: { id: crypto.randomUUID(), values: {}, body: "" },
                  })
                }
              >
                + 행
              </button>
              <button
                onClick={() => {
                  const name = prompt("열 이름")?.trim();
                  if (name)
                    apply(owner.id, {
                      action: "column",
                      id: src.id,
                      column: { id: crypto.randomUUID(), name, type: "text" },
                    });
                }}
              >
                + 열
              </button>
            </div>
          )}
        </>
      ) : (
        <small>연결된 원본을 찾을 수 없어요.</small>
      )}
    </section>
  );
}

const palette = ["#6397da", "#5aa68b", "#c89c58", "#a98cc4", "#c67787"];
function Chart({ values, kind }: { values: [string, number][]; kind: string }) {
  if (!values.length) return <small>표시할 데이터가 없어요.</small>;
  const max = Math.max(1, ...values.map(([, n]) => Math.abs(n)));
  const pos = values.reduce((s, [, n]) => s + Math.max(0, n) / max, 0);
  let angle = 0;
  const stops = values.flatMap(([, n], i) => {
    if (n <= 0) return [];
    const a = angle;
    angle += (n / max / pos) * 100;
    return palette[i % palette.length] + " " + a + "% " + angle + "%";
  });
  const low = Math.min(0, ...values.map(([, n]) => n / max)),
    high = Math.max(0, ...values.map(([, n]) => n / max));
  const y = (n: number) => 100 - ((n / max - low) / (high - low || 1)) * 100;
  const step = 280 / values.length,
    zero = y(0);
  return (
    <figure className="note-chart">
      {kind === "number" ? (
        <strong>
          {values.reduce((s, [, n]) => s + n, 0).toLocaleString()}
        </strong>
      ) : kind === "donut" ? (
        pos > 0 ? (
          <div
            className="note-donut"
            style={{ background: "conic-gradient(" + stops.join(",") + ")" }}
          />
        ) : (
          <span>양수 값이 필요해요.</span>
        )
      ) : (
        <svg viewBox="0 0 280 110" role="img" aria-label="데이터 차트">
          {kind === "line" ? (
            <>
              <polyline
                fill="none"
                stroke={palette[0]}
                strokeWidth="2"
                points={values
                  .map(([, n], i) => (i + 0.5) * step + "," + y(n))
                  .join(" ")}
              />
              {values.map(([k, n], i) => (
                <circle
                  key={k}
                  cx={(i + 0.5) * step}
                  cy={y(n)}
                  r="2"
                  fill={palette[0]}
                />
              ))}
            </>
          ) : (
            values.map(([k, n], i) =>
              kind === "horizontal" ? (
                <rect
                  key={k}
                  x={(100 - Math.max(zero, y(n))) * 2.8}
                  y={((i + 0.1) * 100) / values.length}
                  width={Math.abs(zero - y(n)) * 2.8}
                  height={75 / values.length}
                  fill={palette[i % palette.length]}
                />
              ) : (
                <rect
                  key={k}
                  x={(i + 0.15) * step}
                  y={Math.min(zero, y(n))}
                  width={step * 0.7}
                  height={Math.abs(zero - y(n))}
                  fill={palette[i % palette.length]}
                />
              ),
            )
          )}
        </svg>
      )}
      <figcaption>
        {values.map(([label, value]) => (
          <span key={label}>
            {label} · {value.toLocaleString()}
          </span>
        ))}
      </figcaption>
    </figure>
  );
}

export function NoteBlocks(props: Props) {
  const { task, tasks, preview, apply, open } = props;
  return (
    <div className="shared-notes">
      {(task.memos ?? []).map((b) => {
        const t = b.text ?? "";
        if (
          ["table", "columns", "database", "linked_database", "chart"].includes(
            b.kind ?? "",
          )
        )
          return <DataBlock key={b.id} block={b} {...props} />;
        if (b.kind === "divider") return <hr key={b.id} />;
        if (b.kind === "toc")
          return (
            <nav key={b.id}>
              {task.memos
                ?.filter(
                  (m) =>
                    m.kind?.includes("heading") ||
                    m.kind?.startsWith("toggle_h"),
                )
                .map((m) => (
                  <a key={m.id} href={"#note-" + m.id}>
                    {m.text}{" "}
                  </a>
                ))}
            </nav>
          );
        if (b.kind === "page" || b.kind === "page_link")
          return (
            <button
              key={b.id}
              disabled={!tasks.some((t) => t.id === b.pageId)}
              onClick={() => open(b.pageId!)}
            >
              ↗ {t || "페이지"}
            </button>
          );
        if (
          b.attachment ||
          ["audio", "video", "pdf", "file", "image"].includes(b.kind ?? "")
        )
          return (
            <small key={b.id}>
              {t || "첨부 파일"} ·{" "}
              {b.option?.startsWith("https://") ? (
                <a href={b.option} target="_blank" rel="noreferrer">
                  열기
                </a>
              ) : (
                "첨부한 기기에서 열기"
              )}
            </small>
          );
        const sourceTask =
          b.kind === "synced" && b.sourcePageId
            ? tasks.find((t) => t.id === b.sourcePageId)
            : task;
        const source =
          b.kind === "synced" && b.sourceId
            ? sourceTask?.memos?.find((m) => m.id === b.sourceId)
            : b;
        return (
          <div
            key={b.id}
            id={"note-" + b.id}
            className="note-line"
            style={{ paddingInlineStart: (b.indent ?? 0) * 16 }}
          >
            {b.day && <small>{b.day}</small>}
            {b.kind === "todo" && (
              <input
                aria-label="완료"
                type="checkbox"
                checked={!!b.checked}
                disabled={preview}
                onChange={(e) =>
                  apply(task.id, {
                    action: "check",
                    id: b.id,
                    checked: e.target.checked,
                  })
                }
              />
            )}
            {source && (
              <EditText
                value={source.text ?? ""}
                label={b.kind === "equation" ? "LaTeX" : "블록 내용"}
                readonly={
                  preview ||
                  sourceTask !== task ||
                  ["breadcrumb", "button"].includes(b.kind ?? "")
                }
                save={(text) =>
                  apply(task.id, { action: "text", id: source.id, text })
                }
              />
            )}
          </div>
        );
      })}
    </div>
  );
}

export function AddNoteBlock({ add }: { add: (b: Memo) => void }) {
  return (
    <select
      aria-label="노트 블록 추가"
      value=""
      onChange={(e) => {
        if (e.target.value)
          add({ id: crypto.randomUUID(), kind: e.target.value, text: "" });
      }}
    >
      <option value="">+ 블록</option>
      {Object.entries({
        text: "텍스트",
        todo: "체크리스트",
        table: "표",
        database: "데이터베이스",
        linked_database: "연결된 데이터베이스",
        chart: "차트",
      }).map(([k, v]) => (
        <option value={k} key={k}>
          {v}
        </option>
      ))}
    </select>
  );
}
