# Mikrotek Manager

**Take full control of your home MikroTik Wi-Fi from your Android phone — 1-tap Approve/Reject for every new device, real-time speed & data usage per device, built-in OpenVPN client with 1-Tap Auto-Setup & Auto-Detect (no second VPN app needed!), and 100% private direct-to-router control.**

<div dir="rtl">

**ملخص سريع بالعربي:** تطبيق أندرويد مجاني ومفتوح المصدر لإدارة راوتر **MikroTik** المنزلي بسهولة. أي جهاز جديد يدخل على الواي فاي بيظهرلك في طلبات الدخول، وتقدر تعملّه **قبول** أو **رفض** بضغطة واحدة، مع متابعة سرعة واستهلاك كل جهاز بالجيجا وتحديد السرعة. الجديد في إصدار **v1.2.1**: التطبيق بقى فيه **عميل OpenVPN مدمج بالكامل** بدون الحاجة لتنزيل أي تطبيق تاني، مع **تفعيل تلقائي بضغطة واحدة** من جوه التطبيق و**اكتشاف تلقائي** لشبكة البيت أو الـ 4G/5G!

👉 **[اقرأ دليل الاستخدام البسيط لغير التقنيين بالعربي](docs/GUIDE-AR.md)**

</div>

---

## Download APK

[![Download Latest APK](https://img.shields.io/badge/Download-APK%20v1.2.1-2ea44f?style=for-the-badge&logo=android&logoColor=white)](https://github.com/cairocoder/mikrotek-manager/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg?style=for-the-badge)](LICENSE)

Download the signed Android APK directly from the **[Latest Release (v1.2.1)](https://github.com/cairocoder/mikrotek-manager/releases/latest)**.

---

## Why Mikrotek Manager?

- **1-Tap Approve / Reject New Devices:** Turn on **Default Block** mode so unknown devices connecting to your Wi-Fi cannot access the internet until you tap **Approve** on your phone.
- **Built-In OpenVPN Client (No Second App Needed!):** Powered by native OpenVPN 3 (`libovpn3.so`) right inside the app with **3 setup modes**:
  1. **1-Tap Auto-Setup (Over Home Wi-Fi):** Automatically reads/enables MikroTik Cloud DDNS, configures OpenVPN TCP 443 + CA + encrypted PPP credentials via REST API, and saves everything inside the app — zero `.ovpn` files needed!
  2. **Minimal Manual Setup:** Enter just Server/DDNS, Port (default `443`), TCP/UDP, Username, Password, and optional CA PEM.
  3. **Import `.ovpn` Profile:** Pick any existing `.ovpn` profile directly from your phone.
- **Smart Auto-Detect (Home Wi-Fi vs. 4G/5G):** Probes your home LAN (`192.168.88.1`) first. When you are away from home, it automatically starts the built-in OpenVPN tunnel and connects over `10.10.20.1` with split-tunneling so your mobile internet stays at full speed.
- **Real-Time Speed & Total Usage Per Device:** See live download/upload speed and total GB consumed by every phone, laptop, and smart TV in your home.
- **Per-Device Speed Limits & Friendly Names:** Rename cryptic MAC addresses into readable names, set speed caps (`2M`, `5M`, `10M`, `20M`, or custom), reset counters, or block a device instantly.
- **100% Private & Direct-to-Router:** Communicates directly with your MikroTik router over RouterOS REST API (or Native API). Zero cloud accounts, zero telemetry, zero third-party servers.
- **Built-in Demo Mode:** Explore the full interface before connecting a router.

---

## Compatibility

| Component | Supported Versions | Notes |
| --- | --- | --- |
| **RouterOS (Recommended)** | **RouterOS 7.1+** | **Tested live on RouterOS 7.25.3** on **MikroTik hEX RB750Gr3**. Works on any RouterOS 7.x device with REST API & Simple Queues (hEX, hAP ac2/ac3/ax2/ax3, RB4011, RB5009, L009, etc.). |
| **RouterOS (Legacy)** | **RouterOS 6.45+** | Supported via **Native API (port 8728)** selectable in Settings. |
| **Android** | **Android 8.0+ (API 26–34+)** | Full Android 14/15 `VpnService` + `FOREGROUND_SERVICE_SPECIAL_USE` support. Native `libovpn3.so` bundled for `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`. |

---

## Quick Start Guides

- 🇬🇧 **[Simple Non-Technical Guide (English)](docs/GUIDE-EN.md)**
- 🇪🇬 **[دليل الاستخدام البسيط لغير التقنيين (بالعربي)](docs/GUIDE-AR.md)**
- 🛠️ **[RouterOS v7 Setup Script (`scripts/mikrotik-setup-v7.rsc`)](scripts/mikrotik-setup-v7.rsc)**

---

## Remote Access (Egypt & DPI-Restricted Networks)

In countries where mobile carriers block WireGuard UDP via Deep Packet Inspection (DPI), **Mikrotek Manager v1.2.1** uses **built-in OpenVPN over TCP port 443** directly inside the app — disguising VPN traffic as standard HTTPS so it works reliably on 4G/5G without installing any second VPN app.

---

## Building From Source

```bash
git clone https://github.com/cairocoder/mikrotek-manager.git
cd mikrotek-manager

# Run unit tests
./gradlew test

# Build debug APK
./gradlew assembleDebug
```

To build a signed release APK, provide your keystore via environment variables:
```bash
export KEYSTORE_FILE=/path/to/your-keystore.jks
export KEYSTORE_PASSWORD=your_store_password
export KEY_ALIAS=your_key_alias
export KEY_PASSWORD=your_key_password
./gradlew assembleRelease
```

---

## License

MIT License — see [`LICENSE`](LICENSE). Created by **Said Abdul Aziem ([CairoCoder](https://cairocoder.com))**.
