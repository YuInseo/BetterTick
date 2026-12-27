#!/usr/bin/env bash
set -euo pipefail
# Start a localhost-only server with disposable test data. Production rules
# run independently in Firebase Security; the Android flow uses no credentials.
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/firebase.json" <<'JSON'
{"firestore":{"rules":"undo.rules"},"emulators":{"firestore":{"host":"127.0.0.1","port":8181},"ui":{"enabled":false},"singleProjectMode":true}}
JSON
cat > "$tmp/undo.rules" <<'RULES'
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /undoCases/{caseId}/tasks/{taskId} {
      allow read, write: if true;
    }
  }
}
RULES
export BT_UNDO_FIRESTORE=1
export BT_UNDO_WORKSPACE="$PWD"
security-tests/node_modules/.bin/firebase emulators:exec --only firestore \
  --project demo-daydrift-undo --config "$tmp/firebase.json" 'cd "$BT_UNDO_WORKSPACE" && bash scripts/run-editor-ui.sh'
