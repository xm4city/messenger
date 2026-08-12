<div align="center">

# 🔐 CypherMessenger

**Secure Local & End-to-End Encrypted Messenger for Android**

A privacy-first, offline-capable messenger built with **Kotlin + Jetpack Compose**.
All messages are encrypted **end-to-end with AES-256-GCM** and can be routed
directly between devices over a local network (P2P) or an optional self-hosted
WebSocket server — **no cloud, no tracking**.

</div>

---

## ✨ Features

- 🔒 **End-to-End Encryption** — every message is encrypted with **AES-256-GCM**
  (`CryptoEngine`) before it leaves the device.
- 🏠 **Local P2P Chat** — run a small server directly on the phone (`LocalP2PServer`)
  and message peers on the same Wi‑Fi network, fully offline.
- ☁️ **Optional Self-Hosted Server** — point the app at your own Node.js / WebSocket
  server to relay encrypted packets between devices anywhere (e.g. via Ngrok /
  Cloudflare Tunnel).
- 🕵️ **Privacy Controls** — app PIN lock, self-destructing messages, panic wipe,
  and public-key safety numbers for visual peer verification.
- 🗄️ **Local Room Database** — chats, contacts and messages are stored on-device.

> Zero-knowledge design: the server only routes opaque (already-encrypted) packets
> and never sees message contents.

---

## 🧱 Tech Stack

| Layer      | Technology                                    |
|------------|-----------------------------------------------|
| UI         | Jetpack Compose, Material 3                   |
| Language   | Kotlin                                        |
| Persistence| Room (SQLite)                                 |
| Networking | OkHttp, Retrofit, WebSockets, raw TCP sockets |
| Crypto     | Java Cryptography Architecture (AES-256-GCM)  |

---

## 🚀 Getting Started

### Prerequisites

- [Android Studio](https://developer.android.com/studio) (latest stable)
- JDK 11+
- Android SDK (compile/target SDK 36)

### Run Locally

1. Open **Android Studio**.
2. Select **Open** and choose this project directory.
3. Let Gradle sync / fix any incompatibilities when prompted.
4. (Optional) Create a `.env` file at the project root if you use the Gemini AI
   features — see [`.env.example`](.env.example). The app builds and runs without it.
5. Run the app on an emulator or a physical device.

> **Debug builds** are signed automatically with the local `debug.keystore`
> (already git-ignored). For a **release build**, provide signing credentials via
> environment variables:
> ```bash
> export KEYSTORE_PATH=/path/to/upload.jks
> export STORE_PASSWORD=...
> export KEY_PASSWORD=...
> ./gradlew assembleRelease
> ```

---

## 🖥️ Optional Backend Server

The app can connect to your own **Node.js + Express + WebSocket** server that
relays encrypted packets between devices.

```bash
npm install
node server.js   # listens on port 8080
```

Run it on your own laptop and expose it with Ngrok / Cloudflare Tunnel, then
enter the resulting URL in the app's server settings.

---

## 📁 Project Structure

```
app/src/main/java/com/example/
├── MainActivity.kt            # Entry point & navigation
├── network/                   # P2P server + WebSocket client
├── security/CryptoEngine.kt   # AES-256-GCM E2E encryption
├── data/                      # Room entities / DAOs / repository
├── backend/                   # Self-hostable backend code snippets
└── ui/                        # Compose screens, theme & components
```

---

## ⚠️ Security Notes

- The default master key seed in `CryptoEngine.kt` is a **demo placeholder** —
  production deployments should derive keys from user secrets / platform
  keystores. Do **not** rely on the default passphrase for real-world security.
- This project is provided for educational / demonstration purposes. Review the
  cryptography and networking before using it for sensitive communication.

---

## 🌐 GitHub Pages Preview

A hosted preview site lives in [`docs/`](docs/) and is served on **GitHub Pages**
free of charge. A **GitHub Actions** workflow automatically builds the APK and
publishes it to **Releases** whenever you push a version tag. Install the APK
straight from Releases.

> Note: GitHub is **not a VPS** — it cannot keep the WebSocket server running
> around the clock. The Pages site is a static preview; the APK is built and
> attached via Actions.

## 📄 License

Released under the [MIT License](LICENSE). Copyright (c) 2026 Ehsan.
