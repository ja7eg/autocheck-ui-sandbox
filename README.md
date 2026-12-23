<div align="center">

# HandleProbe — Instagram & Telegram Username Generator for Android and Web

**Generate username ideas offline, organize your shortlist, and verify availability in a user-controlled Android workspace.**

[![Download source ZIP](https://img.shields.io/badge/Download-Source%20ZIP-2563eb?style=for-the-badge)](https://github.com/ja7eg/autocheck-ui-sandbox/archive/refs/heads/main.zip)
[![Android](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android)](#android-app)
[![Web](https://img.shields.io/badge/Web-React%20%2B%20TypeScript-3178C6?logo=typescript)](#web-companion-console)
[![Languages](https://img.shields.io/badge/Languages-EN%20%7C%20UZ%20%7C%20RU-64748b)](#features)

[Quick start](#quick-start) · [Features](#features) · [Android vs Web](#android-vs-web) · [FAQ](#faq)

</div>

## Find a memorable username without losing your shortlist

Looking for a Telegram username generator, Instagram handle ideas, or a local username availability workflow? HandleProbe combines a configurable username generator, a native Android UI verification engine, and a browser-based companion for organizing candidates and results.

Unlike a browser tool that guesses whether a username is available, the Web Companion marks generated candidates as **UNKNOWN** until you have verified them. The Android code is designed to evaluate visible signals from the target app without automatically confirming a username change.

**Start with the [source ZIP](https://github.com/ja7eg/autocheck-ui-sandbox/archive/refs/heads/main.zip) or clone the repository.** This is a development source release, not a signed APK.

## Features

| Feature | What you can do |
| --- | --- |
| Username generator | Create Instagram and Telegram username ideas with length, prefix, suffix, character, and wildcard pattern filters. |
| Offline candidate lists | Import your own list, generate candidates without a platform request, and save them for manual review. |
| Username syntax validation | Apply platform-specific format rules before reviewing candidates. |
| Android UI verification | Native Kotlin implementation that evaluates input and visible status signals; ambiguous evidence remains UNKNOWN. |
| Local history and results | Search, filter, favorite, and manage results in SQLite on Android or IndexedDB on Web. |
| Export and config sync | Export TXT, CSV, or JSON; transfer configuration bundles between Android and Web. |
| Session controls | State machine, permission monitoring, and manual pause and stop controls. |
| Interface | English, Uzbek, and Russian with dark and light themes. |

## Android vs Web

| | Android app | Web Companion Console |
| --- | --- | --- |
| Generate username candidates | Yes | Yes |
| Store and export results locally | Yes | Yes |
| Verify visible status in the target Android app | Native implementation; device testing pending | No |
| Save unverified candidates | Yes | Yes — UNKNOWN |
| Automatically reserve or claim handles | No | No |

HandleProbe is not an Instagram or Telegram API service and is not affiliated with either platform. Availability can change at any time; always confirm it yourself. Use the project only with accounts, devices, and workflows you are authorized to operate, and respect platform rules and rate limits. Do not use it for account enumeration, harassment, or unsolicited outreach.

## Quick start

### Web Companion Console

Use Node.js 24 and npm (verified with Node.js 24.24.0). The current dependency manifest has an upstream Vite/esbuild peer-version conflict, so the installation command below uses npm’s legacy peer resolver.

```bash
git clone https://github.com/ja7eg/autocheck-ui-sandbox.git
cd autocheck-ui-sandbox
npm install --legacy-peer-deps
npm run dev
```

Open **http://localhost:3000**. Select a platform in the Generator view, choose your username criteria, generate a batch, and save the candidates as UNKNOWN. The Results and History views help you organize them.

```bash
npm run lint
npm run build
node --import tsx --test src/core/core.test.ts
```

The Web Companion does not perform live Instagram or Telegram availability requests.

**Verified for this source import:** 9/9 Web core tests, TypeScript check, and Vite production build passed after dependency installation with the command above. Android device tests are still pending.

### Android app

The native source is included under [android/](android/).

- Android 11 or later (API 30+)
- JDK 17 and Android SDK 35
- Android Studio with Gradle 8.9 support

Open the `android/` directory in Android Studio, configure the Android SDK and Gradle 8.9, then sync and build the project. The supplied archive contains wrapper configuration but not a complete Gradle wrapper executable/JAR, so use Android Studio or an installed Gradle version.

See [build instructions](docs/BUILD_INSTRUCTIONS.md) for module requirements and the build workflow.

**Current release status:** Android APK compilation, signing, and physical-device instrumentation still need verification. No APK is distributed in this repository at present. Android accessibility and overlay access should be enabled only if you understand and trust the requested permissions.

## How it works

- **Android:** Kotlin, Jetpack Compose Material 3, AccessibilityService, WindowManager and SQLite.
- **Web:** React, TypeScript, Vite, Tailwind CSS and IndexedDB.
- **Core:** BigInt / BigInteger candidate generator, non-repeating iteration, a shared state-machine model, and conservative result validation.

The native manifest does not request Android INTERNET permission. The application depends on the target apps to display their own current status. Local records stay in device storage unless you explicitly export or sync them. The Web interface loads Google Fonts and is not asserted to operate without any network access on first load.

[Architecture](docs/ARCHITECTURE.md) · [Database schema](docs/DATABASE_SCHEMA.md) · [Test report](docs/TEST_REPORT.md) · [Roadmap](ROADMAP.md) · [Changelog](CHANGELOG.md)

## FAQ

**Is this an Instagram or Telegram username availability checker?**  
The native Android implementation is designed to interpret visible availability signals. The Web Companion is a candidate generator and result organizer, not a live availability checker. Android live-device compatibility is not yet independently verified.

**Can I use the username generator without logging into a social account?**  
Yes. Generating and organizing candidate lists in the Web Companion does not require an Instagram or Telegram account.

**Can I download an APK?**  
Not yet. The repository contains Android source code and the Web Companion; build and signing work remains on the [roadmap](ROADMAP.md).

**Does it automatically claim usernames?**  
No. The native design does not confirm account changes. A candidate marked available is not a guarantee that it can be claimed.

**Is this project licensed for redistribution?**  
A separate software license has not yet been provided. Public source visibility does not itself grant redistribution or modification rights.

## Help improve HandleProbe

If HandleProbe helps you organize username ideas, consider starring the repository so you can find the project again. Report reproducible bugs, compatibility issues, and feature requests in [GitHub Issues](https://github.com/ja7eg/autocheck-ui-sandbox/issues).

**[Download the source ZIP](https://github.com/ja7eg/autocheck-ui-sandbox/archive/refs/heads/main.zip)** · [Browse the code](https://github.com/ja7eg/autocheck-ui-sandbox)

## O‘zbekcha: Instagram va Telegram username generator

HandleProbe — Telegram va Instagram uchun username (nik, foydalanuvchi nomi) g‘oyalarini yaratish, filtrlash, mahalliy ro‘yxatda saqlash va TXT/CSV/JSON formatida eksport qilish uchun Kotlin/React asosidagi loyiha. Web Companion internetdagi akkauntlar bandligini tekshirmaydi: tasdiqlanmagan nomlar UNKNOWN bo‘lib qoladi. Android UI tekshiruvining real qurilmalardagi mosligi hali sinovdan o‘tmagan.

**Username g‘oyalari uchun veb-generatorni o‘rnatish mumkinmi?** Source ZIP yoki git clone orqali Web Companion’ni yuqoridagi Quick start bo‘yicha mahalliy ishga tushiring. Bu tayyor APK yoki akkaunt nomini avtomatik egallaydigan bot emas.

**Is there a local username generator for developers to study?** Yes. The public TypeScript and Kotlin source includes candidate-generation and validation logic, local result storage, and CSV/JSON/TXT export. Android source is a prototype; the web tests and build were verified as described above.
