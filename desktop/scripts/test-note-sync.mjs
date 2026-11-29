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
import { mkdtemp, rm } from "node:fs/promises";
import { pathToFileURL } from "node:url";
import { join } from "node:path";
import { useState } from "react";
import { JSDOM } from "jsdom";

async function verifyOfflineQueue(db, mobile) {
  const page = new JSDOM("<html><body></body></html>", {
    url: "http://localhost",
  });
  const dir = await mkdtemp(
    fileURLToPath(new URL("../.note-sync-test-", import.meta.url)),
  );
  let hook;
  try {
    for (const name of ["window", "document", "localStorage", "navigator"]) {
      Object.defineProperty(globalThis, name, {
        configurable: true,
        value: name === "window" ? page.window : page.window[name],
      });
    }
    let online = false;
    Object.defineProperty(navigator, "onLine", { get: () => online });
    globalThis.IS_REACT_ACT_ENVIRONMENT = true;
    const { renderHook, act, waitFor } = await import("@testing-library/react");
    const path = join(dir, "hook.mjs");
    buildSync({
      entryPoints: [
        fileURLToPath(new URL("../src/useNoteSync.ts", import.meta.url)),
      ],
      format: "esm",
      platform: "node",
      bundle: true,
      packages: "external",
      outfile: path,
    });
    const { useNoteSync } = await import(pathToFileURL(path).href);
    const task = (await getDoc(mobile)).data();
    const errors = [];
    const report = (e) => errors.push(e);
    const mount = () =>
      renderHook(() => {
        const [items, setItems] = useState([task]);
        return useNoteSync(db, "owner", items, setItems, report);
      });
    hook = mount();
    act(() => {
      hook.result.current.apply("fish", {
        action: "cell",
        id: "db",
        row: "removed",
        column: "name",
        value: "보관할 값",
      });
      hook.result.current.apply("fish", {
        action: "cell",
        id: "db",
        row: "bass",
        column: "place",
        value: "한강",
      });
    });
    assert.equal(hook.result.current.pending, 2);
    hook.unmount();
    hook = mount();
    assert.equal(hook.result.current.pending, 2);
    online = true;
    act(() => window.dispatchEvent(new page.window.Event("online")));
    await waitFor(() => assert.equal(hook.result.current.pending, 0), {
      timeout: 15000,
    });
    assert.equal(hook.result.current.conflicts[0].edit.value, "보관할 값");
    assert.equal(
      (await getDoc(mobile)).data().memos[0].grid.rows[0].values.place,
      "한강",
    );
    assert.deepEqual(errors, []);
  } finally {
    hook?.unmount();
    page.window.close();
    await rm(dir, { recursive: true, force: true });
  }
}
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
  await verifyOfflineQueue(db, mobile);
  await assert.rejects(
    getDoc(doc(client("other", "other"), path)),
    (e) => e.code === "permission-denied",
  );
  console.log(
    "Android-schema → PC → Android note round trip, offline replay after restart, conflict recovery and owner isolation passed.",
  );
} finally {
  await Promise.all(
    apps.map(async ([app, db]) => {
      await terminate(db);
      await deleteApp(app);
    }),
  );
}
