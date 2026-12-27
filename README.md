# Valence

[![Build & Release](https://github.com/wcg90/valence/actions/workflows/build-apk.yml/badge.svg)](https://github.com/wcg90/valence/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/wcg90/valence?label=release)](https://github.com/wcg90/valence/releases/latest)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

Offline-first Android mood and energy check-in tracker with optional Health Connect context, built with Kotlin, Jetpack Compose, and Material 3.

## Features
- Fast mood & energy check-ins with custom quick tags, notes, randomized nudges, and a quick-log home-screen widget.
- Optional read-only **Health Connect** context (sleep, HRV, resting HR, steps, and alcohol consumption) with consistent single-source selection and deduplication.
- Refresh Health Connect context for recent check-ins without altering user-entered mood or notes.
- Daily auto-backup and JSON import/export via Android's Storage Access Framework.
- Built-in **Feedback & Support** in Settings with sanitized local crash logs (stack traces only—never exception messages or personal data).

## Privacy
- **100% offline** — no accounts, no analytics, no ad SDKs, and no `INTERNET` permission.
- Privacy Policy: https://wcg90.github.io/privacy/valence.html

## Downloads & Releases
Signed APK and AAB builds are published via GitHub Actions on the [Releases](https://github.com/wcg90/valence/releases) page.

## Feedback & Support
- Bug reports & feature requests: [GitHub Issues](https://github.com/wcg90/valence/issues/new/choose)
- Email: `gentry.will+apps@gmail.com`

## Building & Testing
```bash
./gradlew testDebugUnitTest
```

## License
Licensed under the [GNU General Public License v3.0](LICENSE).
