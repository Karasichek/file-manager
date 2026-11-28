# Zalith File Manager

[![CI](https://github.com/Karasichek/file-manager/actions/workflows/ci.yml/badge.svg)](https://github.com/Karasichek/file-manager/actions/workflows/ci.yml)
[![Release](https://github.com/Karasichek/file-manager/actions/workflows/release.yml/badge.svg)](https://github.com/Karasichek/file-manager/actions/workflows/release.yml)

A standalone Android file manager built on top of the file manager that once lived inside
[ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2).

The original component was limited to the launcher's own private folder and was tightly coupled to
the launcher (Hilt, MMKV, the launcher theme and its UI component library, the Sora code editor).
This project extracts it into a self-contained application and turns it into a real file manager
that works on any folder the user grants access to.

## Highlights

- **SAF based** — all access goes through the Storage Access Framework
  (`DocumentFile` + `ContentResolver`), so no runtime storage permission is required and the app
  works with whatever provider the user picks (internal storage, SD card, USB OTG, Downloads, …).
- **Move / copy / delete** — multi-select operations, copy & paste inside the app, cut & paste,
  "move to…" across different granted trees, and deletion through an application private trash
  bin with restore support.
- **Metadata** — a properties dialog showing name, type, size, modification time, MIME type,
  location and the read/write/delete capability flags reported by the provider.
- **Search by name** — recursive, case-insensitive substring search inside the current folder with
  a depth and result limit, with jump-to-parent navigation.
- **Browsing** — list and grid layouts, breadcrumbs, hidden-file toggle, sorting by name / size /
  modification time, ascending or descending, folders first.
- **Trash** — items are copied into the app private trash before deletion and can be restored or
  purged.
- **Share** — send any file through the system share sheet.
- **Languages** — English (default), Simplified Chinese, Russian.

## Requirements

- Android 8.0 (API 26) or newer
- JDK 17, Android SDK with platform 36

## Build

```bash
git clone <this repository>
cd ZalithFileManager
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. Install it with
`adb install -r app/build/outputs/apk/debug/app-debug.apk`.

Unit tests for the filename validator and the formatters:

```bash
./gradlew test
```

## Usage

1. Launch the app and tap **+** on the folders screen to pick a folder with the system picker.
   Read/write access is persisted, so the folder stays available across restarts.
2. Browse, long-press to multi-select, then copy, cut, paste, move or delete from the bottom bar.
3. Use the search icon to find files by name, the sort icon to change ordering, and the trash icon
   to restore previously deleted items.

## Architecture

```
app/src/main/java/com/movtery/filemanager/
├── MainActivity.kt          – single activity hosting the Compose tree
├── core/                    – filename validation, size/date formatting
├── data/
│   ├── DocumentStore.kt     – SAF facade: list, create, rename, delete, copy, move, metadata
│   ├── RootStore.kt         – granted trees + persisted URI permissions
│   ├── TrashStore.kt        – app private trash with restore
│   ├── SearchEngine.kt      – recursive name search
│   └── SortConfig.kt        – sorting model
├── ui/
│   ├── FmApp.kt             – routing, dialogs, tree picker
│   ├── screens/             – browser, roots, search, trash
│   ├── dialogs/             – new folder, rename, delete, properties, search, sort, move
│   └── theme/               – Material 3 theme
└── viewmodel/               – BrowserViewModel: navigation, selection, operations
```

## Continuous integration and releases

Two GitHub Actions workflows are included:

| Workflow | Trigger | What it does |
|---|---|---|
| `.github/workflows/ci.yml` | push / PR on `main` | installs the SDK, runs the unit tests, builds the debug APK and uploads it as an artifact |
| `.github/workflows/release.yml` | tag `v*` (or manual dispatch) | restores the signing key from secrets, builds a **signed** release APK, verifies the signature with `apksigner` and publishes it as a GitHub Release |

### Publishing a release

```bash
# one-time: create the signing key (kept out of git)
./scripts/generate-signing-key.sh

# one-time: push the code and upload the signing secrets
export GH_TOKEN=<token with repo + workflow scopes>
./scripts/publish-github.sh          # pushes main, sets secrets, tags v1.0.0

# later, for a new version
git tag v1.1.0 && git push origin v1.1.0
```

The workflow expects these repository secrets:

| Secret | Meaning |
|---|---|
| `RELEASE_STORE_BASE64` | base64 of `release.keystore` |
| `RELEASE_STORE_PASSWORD` | keystore password |
| `RELEASE_KEY_ALIAS` | key alias (`zalith-filemanager`) |
| `RELEASE_KEY_PASSWORD` | key password |

> Keep a backup of the keystore outside the repository: losing it makes it impossible to ship an
> update that installs over an already released version.

## Notes and limitations

- Moving files across providers falls back to copy + delete when the provider does not implement a
  native move, which is slower than a real move.
- The trash is a copy of the original data inside the app private directory; it consumes the same
  space as the deleted files.
- Search only covers the folder that is currently open.

## License

**GPL-3.0-or-later.** The file manager core originates from
[ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2) by MovTery and contributors, so the
same license is kept — the standalone implementation is a derivative work and has to stay compatible.

Additional terms carried over from the upstream project (GPLv3 §7):

1. When you distribute a modified version, you must change the name or the version number in a
   reasonable way so that it differs from the original (GPLv3 §7(c)).
2. You must not remove the copyright notices displayed by the program (GPLv3 §7(b)).
3. The upstream "User Agreement" and "Privacy Policy" are proprietary legal documents of the launcher,
   they are **not** part of the GPL-3.0 grant and only ship with official builds. This standalone
   project contains none of them.

Third-party libraries used here (AndroidX, Compose, Material3, documentfile, Kotlin standard library)
are Apache-2.0 licensed and therefore compatible with GPL-3.0.
