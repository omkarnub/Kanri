<div align="center">
  <img src="kanri_app_icon_dark.png?v=1.20.1" width="120" height="120" alt="Kanri app icon" />

  # Kanri

  **The offline-first personal finance ledger for Android**

  Kanri reads your bank SMS and payment notifications, keeps a running tally of every rupee that moves, and never sends any of it off your phone.

  <p align="center">
    <a href="https://rookieenough.github.io/Orion-Data/redirect.html?id=kanri" target="_blank"><img src="https://raw.githubusercontent.com/RookieEnough/Orion-Store/refs/heads/main/assets/orion-badge.png" alt="Get it on Orion Store" height="52" /></a>
    &nbsp;&nbsp;
    <a href="https://github.com/omkarnub/Kanri/releases/latest" target="_blank"><img src="assets/github-badge.svg" alt="Download on GitHub" height="52" /></a>
  </p>

  [![Website](https://img.shields.io/badge/Website-kanri--web-30A46C?style=for-the-badge)](https://omkarnub.github.io/kanri-web/)
  [![Latest release](https://img.shields.io/github/v/release/omkarnub/Kanri?style=for-the-badge&color=30A46C&label=Release)](https://github.com/omkarnub/Kanri/releases/latest)
  [![Downloads](https://img.shields.io/github/downloads/omkarnub/Kanri/total?style=for-the-badge&color=30A46C&label=Downloads)](https://github.com/omkarnub/Kanri/releases)
  [![License](https://img.shields.io/badge/License-GPL%203.0-30A46C?style=for-the-badge)](LICENSE)
  [![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#installation)
  [![Encryption](https://img.shields.io/badge/SQLCipher-AES--256-121212?style=for-the-badge)](#privacy--security)
</div>

---

## Table of Contents

- [Official Website (kanri-web)](https://omkarnub.github.io/kanri-web/)
- [Overview](#overview)
- [Screenshots](#screenshots)
- [Features](#features)
- [Documentation & Deep Dive](docs/APP_DOCUMENTATION.md)
- [Architecture](#architecture)
- [Tech Stack](#tech-stack)
- [Installation](#installation)
- [Building from Source](#building-from-source)
- [Privacy & Security](#privacy--security)
- [Contributing](#contributing)
- [License](#license)
- [Star History](#star-history)

## Overview :milky_way:

Most expense trackers stop at your own spending. Kanri also keeps a ledger of money you lend and borrow, splits shared bills, and projects your month-end balance before it happens — all from parsed SMS and notifications, with no login and no server.

Everything runs fully offline — there's no Kanri backend to breach, because there isn't one.

## Screenshots :framed_picture:

<p align="center">
  <img src="docs/screenshots/home.png?v=1.20.1" width="180" alt="Home screen" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/insights.png?v=1.20.1" width="180" alt="Insights screen" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/lend-borrow.png?v=1.20.1" width="180" alt="Lend & Borrow screen" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/goals.png?v=1.20.1" width="180" alt="Goals screen" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/profile.png?v=1.20.1" width="180" alt="Profile screen" />
</p>

<p align="center">
  <sub>Home &nbsp;·&nbsp; Insights &nbsp;·&nbsp; Lend & Borrow &nbsp;·&nbsp; Goals &nbsp;·&nbsp; Profile</sub>
</p>

## Features :sparkles:

<p align="center">
  <img src="assets/features-pill.svg" width="520" alt="Kanri features" />
</p>

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="assets/feature-sentinel.svg" width="55" alt="Offline by default icon" /><br>
      <strong>Offline by default & private sync</strong><br>
      All records, categories, and notes are encrypted on-device with SQLCipher (AES-256) behind Android Keystore hardware keys. No analytics, no ad SDKs, no credit-score inquiries. Optional client-side encrypted Google Drive backup uses strictly the restricted <code>drive.file</code> scope.<br><br>
      <code>SQLCipher AES-256</code> <code>Android Keystore</code> <code>Zero Trackers</code>
    </td>
    <td width="50%" valign="top">
      <img src="assets/feature-release.svg" width="55" alt="Dual-engine capture icon" /><br>
      <strong>Dual-engine transaction capture</strong><br>
      An SMS parser covers 98 Indian banks, credit cards, small finance &amp; payments banks; a notification listener catches 19 supported UPI &amp; payment apps (Google Pay, PhonePe, Paytm, CRED, FamPay, Amazon Pay, Navi, super.money, MobiKwik, Slice, Jupiter, Fi Money, BharatPe, Freecharge, PayZapp, POP UPI, Kiwi, Samsung Wallet, BHIM UPI) in real time with installed-only app routing. Cross-channel 5-minute sliding window deduplication drops duplicates, while a background watchdog auto-rebinds listeners. Messaging apps are never read.<br><br>
      <code>SMS Parser</code> <code>Notification Listener</code> <code>Smart Deduplication</code>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="assets/feature-update.svg" width="55" alt="Lend & borrow ledger icon" /><br>
      <strong>Lend & borrow ledger</strong><br>
      Track what you're owed and what you owe, log partial repayments, split a bill across 2–20 people, and settle up with a pre-filled UPI deep link or a one-tap WhatsApp reminder.<br><br>
      <code>Debt & Credit Ledger</code> <code>Bill Splitting</code> <code>UPI Deep Links</code>
    </td>
    <td width="50%" valign="top">
      <img src="assets/feature-savings.svg" width="55" alt="Savings milestones icon" /><br>
      <strong>Savings milestones</strong><br>
      Set a target, see the daily and monthly pace needed to hit it, and log contributions with quick steppers (+₹500 / +₹1,000 / +₹2,000 / +₹5,000).<br><br>
      <code>Goal Pacing</code> <code>Quick Steppers</code> <code>Target Milestones</code>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="assets/feature-dev.svg" width="55" alt="Insights & financial health icon" /><br>
      <strong>Insights, health score & smart rules</strong><br>
      18+ visualizations — a GitHub-style spending heatmap, a 365-day matrix, burn-rate projections, month-over-month comparisons — plus a 0–100 health score and smart merchant rules with longest-match auto-categorization and an interactive simulator.<br><br>
      <code>Heatmap & Matrix</code> <code>Health Score 0–100</code> <code>Merchant Rules</code>
    </td>
    <td width="50%" valign="top">
      <img src="assets/feature-tools.svg" width="55" alt="Home screen widgets icon" /><br>
      <strong>Home screen & quick settings</strong><br>
      Twelve glanceable widgets built on a unified Pixel DotTiles (7-row dot-matrix) design system with 1:1 live interactive previews in Settings, and a Quick Settings tile for logging an expense from anywhere. Screen-off auto-lock re-secures the app with biometrics the moment the display turns off.<br><br>
      <code>12 DotTiles Widgets</code> <code>Pixel Design System</code> <code>Quick Settings Tile</code> <code>Biometric Lock</code>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="assets/feature-aesthetic.svg" width="55" alt="A quieter aesthetic icon" /><br>
      <strong>A quieter aesthetic</strong><br>
      A matte <code>#121212</code> dark palette, Panchang wordmark display type paired with Google Sans Flex (or any custom imported <code>.ttf</code>/<code>.otf</code> font), single-pass 120 FPS frosted-glass surfaces, and a customizable instant transaction popup.<br><br>
      <code>Light, Dark, AMOLED & Glass Themes (22 Animated Shaders)</code> <code>Panchang Typography</code> <code>Single-Pass Glassmorphism</code>
    </td>
    <td width="50%" valign="top">
      <img src="assets/feature-haptics.svg" width="55" alt="Haptics icon" /><br>
      <strong>Haptics that match the hardware</strong><br>
      Calibrated feedback for linear resonant actuators on newer phones, with a soft 3–8 ms fallback on older ERM motors so it never buzzes harder than it should.<br><br>
      <code>LRA Actuators</code> <code>ERM Fallback</code> <code>Subtle Feedback</code>
    </td>
  </tr>
</table>

## Architecture :compass:

```mermaid
flowchart LR
    A[Bank SMS] --> C{Dual-engine parser<br/>& 5-min deduplication}
    B[Payment app notification] --> C
    W[Watchdog worker] -. auto-rebind .-> B
    C --> D[(Room + SQLCipher<br/>AES-256, on-device)]
    D --> E[Budgets & 18+ insights]
    D --> F[Lend & borrow ledger]
    D --> G[12 Pixel DotTiles widgets & QS tile]
    D --> H[Savings milestones]
    D --> I[Client-side encrypted backups]
```

> [!NOTE]
> For an exhaustive, in-depth technical manual covering every subsystem, data model, background worker, deduplication algorithm, and package map, see the [Master Application Documentation & System Architecture Manual](docs/APP_DOCUMENTATION.md).

## Tech Stack :hammer_and_wrench:

| | |
|---|---|
| ![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white) | Language |
| ![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white) | UI toolkit, BOM 2026.02.01 |
| ![Room](https://img.shields.io/badge/Room-2.8.5-3DDC84?style=flat-square&logo=sqlite&logoColor=white) | Local database, KSP compiler |
| ![SQLCipher](https://img.shields.io/badge/SQLCipher-4.6.1-121212?style=flat-square&logo=sqlite&logoColor=white) | AES-256 encryption at rest, Android Keystore, Google Tink |
| ![WorkManager](https://img.shields.io/badge/WorkManager-2.9.1-3DDC84?style=flat-square&logo=android&logoColor=white) | Background tasks |
| ![Biometric](https://img.shields.io/badge/Biometric-1.1.0-30A46C?style=flat-square&logo=android&logoColor=white) | Lock screen authentication |
| ![Haze](https://img.shields.io/badge/Haze-1.3.1-30A46C?style=flat-square) | Glassmorphism effects |
| ![ZXing](https://img.shields.io/badge/ZXing%20Core-3.5.3-30A46C?style=flat-square) | Offline UPI & USDT QR generation |
| ![Tests](https://img.shields.io/badge/Unit%20tests-339%20passing-30A46C?style=flat-square) | 55 suites covering financial, widget, QR, backup & migration logic |

## Installation :package:

<p align="center">
  <a href="https://rookieenough.github.io/Orion-Data/redirect.html?id=kanri" target="_blank"><img src="https://raw.githubusercontent.com/RookieEnough/Orion-Store/refs/heads/main/assets/orion-badge.png" alt="Get it on Orion Store" height="60" /></a>
  &nbsp;&nbsp;
  <a href="https://github.com/omkarnub/Kanri/releases/latest" target="_blank"><img src="assets/github-badge.svg" alt="Download on GitHub" height="60" /></a>
</p>

Kanri is available directly on **Orion Store** for automated background updates and verified release delivery, or you can sideload the standalone signed APK.

### Install Options

- **[Orion Store (Recommended)](https://rookieenough.github.io/Orion-Data/redirect.html?id=kanri):** Seamless one-tap install, automatic updates, and transparent provenance tracking.
- **Direct GitHub APK:** Grab the latest signed APK from the [Releases page](https://github.com/omkarnub/Kanri/releases/latest).

- **Package:** `com.omkarnub.kanri`
- **Size:** ~21.8 MB (universal release APK, R8 minified & shrunk; `arm64-v8a` / `armeabi-v7a` / `x86_64`)
- **Requires:** Android 8.0 (API 26) or later

> [!NOTE]
> When installing via standalone APK download instead of Orion Store, Android may ask you to confirm installing from an unknown source the first time. That's expected for a sideloaded APK — just confirm you got it from this repository's Releases page.

## Building from Source :hammer:

```bash
git clone https://github.com/omkarnub/Kanri.git
cd Kanri
```

Open the project in Android Studio (Ladybug/Meerkat or later, JDK 17 or 21), then:

```bash
./gradlew assembleDebug        # build a debug APK
./gradlew testDebugUnitTest    # run the unit test suite
```

## Privacy & Security :shield:

Kanri starts from one premise: your financial data is yours.

- **No analytics or tracking SDKs** — nothing about how you use the app leaves the app.
- **No account required** — no email, phone verification, or password.
- **No credential harvesting** — Kanri never asks for banking passwords, ATM PINs, or UPI credentials.
- **Encrypted, user-initiated backups** — local backups use AES-GCM with PBKDF2 under a passphrase you choose.

Full details: [Privacy Policy](PRIVACY_POLICY.md)

## Contributing :handshake:

Issues and pull requests are welcome. For anything larger than a small fix, open an issue first so we can talk through the approach before you put the work in.

## License :page_facing_up:

This project is licensed under the **GNU General Public License v3.0** (GPL-3.0). See the [LICENSE](LICENSE) file for the full license text.

## Star History :star2:

<p align="center">
  <a href="https://www.star-history.com/?type=date&repos=omkarnub%2FKanri">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=omkarnub/Kanri&type=date&theme=dark&legend=top-left" />
      <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=omkarnub/Kanri&type=date&legend=top-left" />
      <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=omkarnub/Kanri&type=date&legend=top-left" />
    </picture>
  </a>
</p>

---

<div align="center">

Built by [omkarnub](https://github.com/omkarnub)

</div>