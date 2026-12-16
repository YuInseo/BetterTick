# Google Drive connection for Daydrift Recorder

If Google Play services returns `UNREGISTERED_ON_API_CONSOLE`, verify the
Android OAuth client in the Google Cloud project used for Drive. The recorder
is a different application from Daydrift: its package is
`com.bettertick.recorder`, not `com.bettertick`. A SHA-1 registered only for
the main app is not enough.

1. Run `apksigner verify --print-certs DaydriftRecorder.apk` on the exact APK
   that users install. Use its signer certificate SHA-1 (not the file hash).
2. In Google Auth Platform → Clients, register or verify an **Android** client
   for that package and certificate. Ensure the Drive API is enabled in the
   same project and the account is an allowed test user if the consent screen
   is in testing.
3. Reopen the recorder and retry the connection. Test with a disposable
   recording first. Confirm the file exists in Drive before enabling
   “올린 뒤 휴대폰에서 지우기”.

Do not uninstall the recorder to change OAuth settings. Originals are
app-private and are not restored automatically. Keep the same APK signer for
updates. The app requests only `drive.file`: do not broaden its scope to fix
an unregistered client.

## Drive-first storage

In 설정 → 구글 드라이브 백업 → 저장 위치, choose Google Drive 우선 after
connecting. The setting applies to the next recording file. Android finalizes
each M4A on the phone, then the worker selects it ahead of regular backups once
network constraints are met. Queued files stay tied to the original account
and are not sent to a newly connected account. The separate regular-auto-backup
option controls old and ordinary recordings. Phone copies remain by default;
the explicit copy removal setting requires verified size and MD5 before removal.

Device QA: start with regular automatic backup off and an older local clip,
choose Drive-first, finish a new clip offline, confirm both remain playable,
restore the permitted network, and confirm only the new clip reaches Drive.
Repeat in Wi-Fi only mode and with a disposable account switch; verify a
different account receives nothing from the original queue. With explicit
copy removal on, verify successful files are playable in Drive; error or
mismatched metadata must leave the phone copy intact.
