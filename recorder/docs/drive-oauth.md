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
