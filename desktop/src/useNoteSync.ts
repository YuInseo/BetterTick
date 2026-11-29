import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type Dispatch,
  type SetStateAction,
} from "react";
import {
  doc,
  runTransaction,
  serverTimestamp,
  type Firestore,
} from "firebase/firestore";
import { applyNoteEdit, NoteEditConflict, type NoteEdit } from "./noteData";
import type { Task } from "./domain";

type Pending = { id: string; task: string; edit: NoteEdit; conflict?: string };
function read(key: string): Pending[] {
  try {
    const raw: unknown = JSON.parse(localStorage.getItem(key) ?? "[]");
    return Array.isArray(raw)
      ? raw.filter(
          (op) =>
            op &&
            typeof op.id === "string" &&
            typeof op.task === "string" &&
            op.edit,
        )
      : [];
  } catch {
    return [];
  }
}

const inFlight = new Map<string, Promise<ReturnType<typeof applyNoteEdit>>>();

/** Offline edits are replayed against the latest server document by block, row, and column ID. */
export function useNoteSync(
  db: Firestore | null,
  uid: string,
  items: Task[],
  setItems: Dispatch<SetStateAction<Task[]>>,
  report: (error: string) => void,
) {
  const key = "bettertick.desktop.note-edits.v1." + uid;
  const [revision, refresh] = useState(0);
  const queue = useMemo(() => (db ? read(key) : []), [db, key, revision]);
  const pending = useMemo(() => queue.filter((op) => !op.conflict), [queue]);
  const conflicts = queue.filter((op) => op.conflict);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    if (!db) return;
    const online = () => setRetry((v) => v + 1);
    window.addEventListener("online", online);
    const tick = window.setInterval(online, 20000);
    return () => {
      window.removeEventListener("online", online);
      window.clearInterval(tick);
    };
  }, [db]);
  const first = pending[0]?.id;
  useEffect(() => {
    if (!db || !first || !navigator.onLine) return;
    let alive = true;
    const op = read(key).find((o) => o.id === first);
    if (!op) {
      refresh((v) => v + 1);
      return;
    }
    const ref = doc(db, "users", uid, "tasks", op.task);
    const flightId = key + "." + op.id;
    let flight = inFlight.get(flightId);
    if (!flight) {
      flight = runTransaction(db, async (tx) => {
        const snap = await tx.get(ref);
        if (!snap.exists())
          throw new NoteEditConflict("삭제된 할 일에는 저장할 수 없어요.");
        const next = applyNoteEdit(snap.data() as Task, op.edit);
        tx.update(ref, { ...next, updatedAt: serverTimestamp() });
        return next;
      })
        .then((next) => {
          localStorage.setItem(
            key,
            JSON.stringify(read(key).filter((o) => o.id !== op.id)),
          );
          return next;
        })
        .catch((err) => {
          if (err instanceof NoteEditConflict) {
            localStorage.setItem(
              key,
              JSON.stringify(
                read(key).map((item) =>
                  item.id === op.id ? { ...item, conflict: err.message } : item,
                ),
              ),
            );
          }
          throw err;
        })
        .finally(() => inFlight.delete(flightId));
      inFlight.set(flightId, flight);
    }
    void flight
      .then((next) => {
        // Only the active subscriber may update this window's displayed account.
        if (alive) {
          setItems((old) =>
            old.map((t) => (t.id === op.task ? { ...t, ...next } : t)),
          );
          refresh((v) => v + 1);
        }
      })
      .catch((err) => {
        if (!alive) return;
        if (err instanceof NoteEditConflict) refresh((v) => v + 1);
        else report("노트 동기화 대기 · " + String(err));
      });
    return () => {
      alive = false;
    };
  }, [db, uid, key, first, retry, report, setItems]);
  const apply = useCallback(
    (task: string, edit: NoteEdit) => {
      if (!db) {
        setItems((old) =>
          old.map((t) =>
            t.id === task ? { ...t, ...applyNoteEdit(t, edit) } : t,
          ),
        );
        return;
      }
      try {
        localStorage.setItem(
          key,
          JSON.stringify([
            ...read(key),
            { id: crypto.randomUUID(), task, edit },
          ]),
        );
        refresh((v) => v + 1);
      } catch (e) {
        report("노트 편집을 보관하지 못했어요. " + String(e));
      }
    },
    [db, key, report, setItems],
  );
  const tasks = useMemo(
    () =>
      items.map((t) => {
        let value = t;
        for (const op of pending)
          if (op.task === t.id) {
            try {
              value = { ...value, ...applyNoteEdit(value, op.edit) };
            } catch {
              /* The sync status reports missing targets. */
            }
          }
        return value;
      }),
    [items, pending],
  );
  const dismissConflict = (id: string) => {
    localStorage.setItem(
      key,
      JSON.stringify(read(key).filter((op) => op.id !== id || !op.conflict)),
    );
    refresh((v) => v + 1);
  };
  return { tasks, apply, pending: pending.length, conflicts, dismissConflict };
}
