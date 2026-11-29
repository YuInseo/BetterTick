// Two isolated, authenticated Firestore clients use the Android wire format and the PC note edit path.
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import { initializeApp, deleteApp } from "firebase/app";
import {
  initializeFirestore,
  connectFirestoreEmulator,
  doc,
  setDoc,
  getDoc,
  runTransaction,
  terminate,
} from "firebase/firestore";
import { buildSync } from "esbuild";
const address = process.env.FIRESTORE_EMULATOR_HOST;
if (!address)
  throw new Error(
    "Start the Firestore emulator before running the note interoperability test.",
  );
const [host, port] = address.split(":");
const apps = [];
function client(name, uid) {
  const app = initializeApp({ projectId: "demo-bettertick-security" }, name);
  const db = initializeFirestore(app, {});
  apps.push([app, db]);
  connectFirestoreEmulator(db, host, Number(port), {
    mockUserToken: { sub: uid, user_id: uid },
  });
  return db;
}
const source = buildSync({
  entryPoints: [fileURLToPath(new URL("../src/noteData.ts", import.meta.url))],
  bundle: true,
  format: "esm",
  write: false,
}).outputFiles[0].text;
const { applyNoteEdit } = await import(
  "data:text/javascript;base64," + Buffer.from(source).toString("base64")
);
const path = "users/owner/tasks/fish",
  mobile = doc(client("android-schema", "owner"), path),
  pc = doc(client("pc", "owner"), path);
try {
  await setDoc(mobile, {
    id: "fish",
    title: "어부",
    notes: "",
    memos: [
      {
        id: "db",
        kind: "database",
        text: "강 물고기",
        grid: {
          columns: [
            { id: "name", name: "이름", type: "text" },
            { id: "place", name: "서식지", type: "select" },
          ],
          rows: [
            { id: "bass", values: { name: "배스", place: "강" }, body: "기록" },
          ],
        },
      },
      { id: "chart", kind: "chart", sourceId: "db", view: { group: "place" } },
    ],
  });
  const db = pc.firestore;
  await runTransaction(db, async (tx) => {
    const snapshot = await tx.get(pc);
    assert.equal(snapshot.data().memos[0].grid.rows[0].body, "기록");
    tx.update(
      pc,
      applyNoteEdit(snapshot.data(), {
        action: "cell",
        id: "db",
        row: "bass",
        column: "name",
        value: "배스 (bass)",
      }),
    );
  });
  const result = (await getDoc(mobile)).data();
  assert.equal(result.memos[0].grid.rows[0].values.name, "배스 (bass)");
  assert.equal(result.memos[1].sourceId, "db");
  await setDoc(mobile, {
    ...result,
    title: "물고기",
    memos: result.memos.map((b) =>
      b.id === "chart" ? { ...b, view: { ...b.view, chart: "donut" } } : b,
    ),
  });
  assert.equal((await getDoc(pc)).data().memos[1].view.chart, "donut");
  await assert.rejects(
    getDoc(doc(client("other", "other"), path)),
    (e) => e.code === "permission-denied",
  );
  console.log(
    "Android-schema → PC → Android note round trip and owner isolation passed.",
  );
} finally {
  await Promise.all(
    apps.map(async ([app, db]) => {
      await terminate(db);
      await deleteApp(app);
    }),
  );
}
