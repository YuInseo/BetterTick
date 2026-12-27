# Daydrift updates

- Change only `hot-ui/hot-ui.json` to publish a data-only UI pack without building an APK.
  It controls cozy shape corners, header radius and header sticker dimensions.
  Optional `stickers` entries map a skin key (peach, lavender, sage, ocean, maple)
  to base64-encoded PNG data (at most 96 KiB per image, 512×512, total pack 256 KiB).
  An empty stickers object restores bundled artwork. Commit a new revision to roll back.
- The app checks the hot manifest once per minute while open, and during manual and
  periodic background checks. Auto-update and Wi-Fi preferences are respected.
  The revision and SHA-256 are verified; invalid packs retain the last valid pack.
  The schema cannot change native code, permissions, user data, or arbitrary layouts.
- Native changes publish the usual signed APK and optionally a DDP1 patch against the
  previous released APK. A patch must save at least 15% of the full APK size.
  Only an exact installed base SHA-256 matches. The final reconstructed bytes, APK package,
  version, and signing certificates are checked before using Android PackageInstaller.
  Missing/invalid patches, skipped versions and nonmatching bases fall back to the full APK.
- Existing auto-install behavior waits for an editor-free background window. Android
  may still require installation permission or user confirmation. The APK update can
  close the process; app data and the existing signing key are not replaced.
- The first upgrade from an older client must use its existing updater. Subsequent
  compatible releases can use the new delta and hot UI paths.
