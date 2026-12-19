# Mikrotek Manager

**Take full control of your home MikroTik Wi-Fi from your Android phone — 1-tap Approve/Reject for every new device, real-time speed & data usage per device, and 100% private direct-to-router control (no cloud, no servers, no subscriptions).**

<div dir="rtl">

**ملخص سريع بالعربي:** تطبيق أندرويد مجاني ومفتوح المصدر لإدارة راوتر **MikroTik** المنزلي بسهولة. أي جهاز جديد يدخل على الواي فاي بيظهرلك في طلبات الدخول، وتقدر تعملّه **قبول** أو **رفض** بضغطة واحدة، مع متابعة سرعة واستهلاك كل جهاز بالجيجا وتحديد السرعة. التطبيق شغال محليًا جوه البيت، وشغال كمان من بره البيت عن طريق الشبكة الخاصة الافتراضية VPN، من غير أي سيرفرات خارجية.

👉 **[اقرأ دليل الاستخدام البسيط لغير التقنيين بالعربي](docs/GUIDE-AR.md)**

</div>

---

## Download APK

[![Download Latest APK](https://img.shields.io/badge/Download-APK%20v1.1.0-2ea44f?style=for-the-badge&logo=android&logoColor=white)](https://github.com/cairocoder/mikrotek-manager/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg?style=for-the-badge)](LICENSE)

Download the signed Android APK directly from the **[Latest Release (v1.1.0)](https://github.com/cairocoder/mikrotek-manager/releases/latest)**.

---

## Why Mikrotek Manager?

- **1-Tap Approve / Reject New Devices:** Turn on **Default Block** mode so unknown devices connecting to your Wi-Fi cannot access the internet until you tap **Approve** on your phone.
- **Real-Time Speed & Total Usage Per Device:** See live download/upload speed and total GB consumed by every phone, laptop, and smart TV in your home.
- **Per-Device Speed Limits & Friendly Names:** Rename cryptic MAC addresses into readable names (e.g., *Living Room TV*, *Ahmed's Phone*), set speed caps (`2M`, `5M`, `10M`, `20M`, or custom), reset counters, or block a device instantly.
- **Works on Home Wi-Fi + Remote VPN:** Automatically tries your LAN IP (`192.168.88.1`) when you are home and seamlessly falls back to your VPN IP (`10.10.20.1`) when you are away.
- **100% Private & Direct-to-Router:** Communicates directly with your MikroTik router over RouterOS REST API (or Native API). Zero cloud accounts, zero telemetry, zero third-party servers.
- **Built-in Demo Mode:** Explore the full interface before connecting a router.

---

## Compatibility

| Component | Supported Versions | Notes |
| --- | --- | --- |
| **RouterOS (Recommended)** | **RouterOS 7.1+** | **Tested live on RouterOS 7.25.3** on **MikroTik hEX RB750Gr3**. Works on any RouterOS 7.x device supporting REST API & Simple Queues (hEX, hAP ac2/ac3/ax2/ax3, RB4011, RB5009, L009, etc.). |
| **RouterOS (Legacy Fallback)** | **RouterOS 6.45+** | Supported via Native API (port `8728`) selectable inside App Settings. |
| **Android** | **Android 8.0+ (API 26+)** | Modern Jetpack Compose Material 3 UI. |

---

## 3-Step Quick Start

1. **Install the App:** Download `MikrotekManager-v1.1.0.apk` from **[Releases](https://github.com/cairocoder/mikrotek-manager/releases/latest)** and install it on your Android phone.
2. **Run the RouterOS Setup Script:** Open [`scripts/mikrotik-setup-v7.rsc`](scripts/mikrotik-setup-v7.rsc), replace `CHANGE_ME_STRONG_PASSWORD` with your own strong password, and paste it into your MikroTik Terminal (**WinBox → New Terminal** or **WebFig → Terminal**).
   > The script automatically approves currently connected devices so you will **not** lock yourself out.
3. **Connect the App:** Open **Mikrotek Manager → Settings**, enter your password for user `mikrotek_app`, tap **Save**, and tap **Test Connection**.

Need step-by-step instructions with zero networking jargon?
- 🇪🇬 [**دليل الاستخدام البسيط لغير التقنيين، بالعربي**](docs/GUIDE-AR.md)
- 🇬🇧 **Simple Non-Technical Guide (English):** [`docs/GUIDE-EN.md`](docs/GUIDE-EN.md)

---

## Remote Access Over Mobile Data (4G / 5G)

You can manage your home router from anywhere using a VPN back to your MikroTik:
- **WireGuard:** Fast and lightweight on standard mobile networks.
- **OpenVPN over TCP 443 (Recommended in Egypt & DPI-restricted networks):** In countries where mobile carriers block WireGuard UDP via Deep Packet Inspection (DPI), running **OpenVPN on TCP port 443** disguises VPN traffic as normal HTTPS and works reliably over 4G/5G. A ready-to-uncomment configuration template is included at the bottom of [`scripts/mikrotik-setup-v7.rsc`](scripts/mikrotik-setup-v7.rsc).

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
