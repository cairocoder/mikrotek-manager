# MikroGuard — v1.9.2

> **MikroGuard** is the new name of *Mikrotek Manager* (same app, same package `com.cairocoder.mikrotekmanager`).

A modern, bilingual (**Arabic RTL / English LTR**) Android app for managing your home **MikroTik RouterOS 7** network — device approval/blocking, live speed & data quotas, parental controls, real-time new-device alerts, and a **built-in native OpenVPN 3 (`libovpn3.so`) client** for 1-tap remote management over 4G/5G.

**Latest Release:** [v1.9.2 APK](https://github.com/cairocoder/mikrotek-manager/releases/latest) · [English Guide](docs/GUIDE-EN.md) · [الدليل العربي](docs/GUIDE-AR.md)

---

## What's New in v1.9.2

- **Unified Luxury Switches on Every Screen:** All 12 switches (VPN status bar, Home 🔞 +18 Home-Wide, Device Details +18 Safe DNS, Group editor +18, Settings default block / new-device notifications / Demo mode / HTTPS-TLS, VPN settings VPN + auto-connect, QR include passwords, diagnostics default block) now use one `MikroGuardSwitch` component. **OFF** is a clean warm sand track (`#EDE8DC`) with a fine Deep Navy border and a solid navy-slate thumb (`#4A5D7A`) instead of the washed-out Material gray with a white thumb; **ON** is Deep Navy (`#12274A`) with a white thumb in light mode, and Warm Gold (`#C89B3C`) with a Deep Navy thumb in dark mode. VPN ON stays MintSafe (Warm Gold while connecting). The VPN OFF status dot now uses Deep Navy / Warm Gold tones.

## What's New in v1.9.1

- **Rich Pending Request Cards + Tap for Full Details:** Pending request cards now show the device-type icon, best-known title, exact model or suggested name, discovery source (or an **OUI Only** hint when only the MAC vendor is known), plus IP, MAC, DHCP hostname, vendor, DHCP Class ID, DHCP server and Private-MAC badge. Tapping a pending card opens the full **Device Details** sheet (identity, discovery source, DHCP fields, last seen) with **Allow / Block** actions and a **Scan Device Model** button. A **Smart Scan / فحص الموديلات** button is available right on the Pending tab.
- **Deeper Discovery for New & Samsung Devices:** LAN discovery now holds an Android **MulticastLock** (with CHANGE_WIFI_MULTICAST_STATE) so multicast mDNS/SSDP replies are actually received, probes pending devices first, runs immediately when a brand-new pending request appears (bypassing the 5-minute throttle), also works over the remote VPN route via targeted unicast probes, adds per-IP **unicast SSDP** and **Samsung SmartView** (port 8001 /api/v2/) probes, parses DHCP server and active class/client IDs, and decodes short Samsung hostnames (A56, S24-Ultra, Tab-S9, Z-Fold6).
- **Bigger Device Type Badge + Per-Device "Check Type":** Every card on Approved, Pending and Blocked (and the details sheet) shows a large bold device-type pill, plus a **فحص النوع / Check Type** button that probes that one device (LAN + online model/OUI lookup), saves what it finds, and reports the result.
- **Cleaner Top Bar & Home Shortcuts:** VPN Logs moved from the VPN status bar into **Settings → Advanced Settings** as **سجل الأحداث / App Logs**; the duplicate VPN shortcut under the Home hero card is replaced by **فحص الموديلات / Smart Scan**.
- **Adult & Pornography (+18) as a first-class blocker category + Home-Wide toggle:** The App & Content Blocker in Device Details now lists **🔞 Adult & Pornography (+18)** alongside Social Media / Streaming / Gaming / Chat, wired to Safe DNS (Cloudflare Family 1.1.1.3 + DoT 853 drop) and kept in sync with the device's +18 switch; the group editor uses the same label. A 1-tap **🔞 Block +18 Home-Wide** card on Home enables/disables +18 protection for every approved device and shows "Active on X of Y devices".

## What's New in v1.9.0

- **Deep Exact Device Model Discovery (Across Approved, Pending & Blocked Tabs):** Goes far beyond generic vendor labels like "Samsung" or "Apple" to identify exact models — e.g. **Samsung Galaxy A56 5G**, **Samsung Galaxy Tab S9+**, **iPhone 16 Pro Max**, **iPhone 16 Pro**, **LG WebOS TV**, **PlayStation 5** — and distinguishes **Phones** vs **Tablets** (`DeviceType.TABLET`) vs **TVs** vs **Laptops**.
- **Comprehensive Offline Model Catalog (`DeviceModelCatalog`):** Decodes Apple hardware identifiers (`iPhone17,2` -> `iPhone 16 Pro Max`, `iPad16,3` -> `iPad Pro M4`), Samsung `SM-*` phone & tablet codes (`SM-A566B`, `SM-X810`, `SM-S928B`), Xiaomi/Redmi/POCO, OPPO (`CPH*`), Realme (`RMX*`), Vivo (`V2*`), Smart TVs, consoles, cameras, and cleans friendly DHCP hostnames.
- **Active LAN Model Fingerprinting (`LanModelDiscovery`):** Automatically (when on Home Wi-Fi) and on-demand via 1-tap **Smart Scan / فحص الموديلات** probes **mDNS / Bonjour** (`_device-info`, `_airplay`, `_companion-link`, `_googlecast`, `_hap`, `_smb`), **SSDP / UPnP** device XMLs, **NetBIOS (UDP 137)**, and **Reverse DNS**.
- **Online Model Code Lookup & Permanent Model Memory:** Queries public model databases for uncatalogued codes and saves every discovered `exactModel` and `discoverySource` (`mDNS`, `UPnP`, `DHCP Model`, `NetBIOS`, `Online Model`, `OUI`) permanently in `DeviceKnowledgeStore` so models stay known remotely over 5G/VPN or even if blocked.
- **1-Tap Auto-Naming Across Unnamed Devices:** Devices screen displays a **Smart Scan** chip and a 1-tap **Auto-name X devices** banner that writes discovered names directly to MikroTik DHCP lease comments.

## What's New in v1.8.0

- **Friendly Home-Network UI Redesign:** Calm warm luxury palette (`#FAF9F5` background, crisp white rounded cards, Deep Navy `#12274A` primary, Warm Gold `#C89B3C` accents, Mint `#1F8A65` & Coral `#C94A4A` status indicators) with sleek Navy Dark Mode.
- **Custom 16-Icon Duotone Vector System:** Hand-crafted duotone icons (`MikroGuardDuotoneIcon`) across Bottom Navigation, Home quick shortcuts, and controls — crisp outline when inactive, solid Deep Navy fill with Warm Gold accent when active.
- **Calm Home Overview & Progressive Disclosure:** Deep Navy Home Hero status card, 1-tap Quick Family Shortcuts (Study Mode, Safe +18, Groups, VPN), warm gold Pending Device cards with friendly **Allow / Block** actions, 1-tap **Pause / Resume** directly on Device cards, and raw technical metadata (IP, MAC, DNS `1.1.1.3`, OUI lookup) tucked cleanly inside a collapsible **Technical Details (Advanced)** section.
- **VPN Manual Disconnect Fix:** Persists `vpnManuallyDisconnected` in `SettingsStore`, gates `refresh()` and `ConnectivityManager.NetworkCallback` via `VpnAutoConnectPolicy`, and uses `START_NOT_STICKY` in `MikrotekVpnService` so turning VPN OFF stays OFF until you explicitly turn it back ON.
- **Self-Hosted OTA Auto-Update (+ GitHub Fallback):** Checks [mikroguard.cairocoder.com/releases/latest.json](https://mikroguard.cairocoder.com/releases/latest.json) first for fast direct updates, falling back automatically to GitHub Releases if unreachable.

## What's New in v1.7.0

- **Animated Splash Screen:** Zero white flash on cold start (dark indigo `#141538` window background) with a smooth 1.1s Compose splash overlay featuring pulsing cyan radar rings behind the MikroGuard icon while router data refreshes in the background.
- **Custom Device Categories (Family, Kids, Guests, Friends, Smart Home + Custom):** Organize devices into color-coded groups, apply group-level restrictions (blocked apps, +18 Safe DNS filter, custom blocked websites) and 1-tap **Pause All / Unpause All**, plus filter **Analytics** consumption by category with a **Usage by Category** breakdown card.
- **Adult / +18 Content Filter (Safe DNS) & Custom Website Blocker:** Per-device and per-category toggle forcing Cloudflare Family DNS (`1.1.1.3`) via RouterOS `dstnat` plus blocking DNS-over-TLS (`TCP 853`) bypasses, alongside custom domain blocking via TLS SNI + QUIC drop.
- **Persistent Local Device Knowledge Base:** Permanently learns and caches recognized devices (MAC, name, vendor, device type, OS hint, category) and OUI vendors locally (`device_knowledge_v1.json`) for instant offline recognition without repeated network lookups.
- **Router Health & Activity Timeline:** Monitor live CPU, RAM, uptime, RouterOS version, optional temperature/voltage, 1-tap **Ping Check**, and confirmed **Reboot Router**, plus a persistent **Activity Timeline** (`activity_log_v1.json`) of approvals, blocks, pauses, and filter changes.
- **UX Polish:** Decoupled **Router API status pill** (`Router Ready` / `Syncing…` / `Retrying…` / `Router Offline`) with a 2-failure transient guard while VPN is connected, and cleaner **Pending Request** cards showing the friendly vendor/recommended title without duplicating the MAC address.

---

## Previous Highlights (v1.6.0)

- **Per-Device App & Category Blocker:** Block apps (`YouTube`, `TikTok`, `Facebook`, `Instagram`, `WhatsApp`, `Snapchat`, `Netflix`, `Roblox`, `Gaming`) or full categories (`Social Media`, `Streaming`, `Gaming`, `Chat`) per device in 1 tap via RouterOS `TLS SNI (tls-host)` firewall rules placed cleanly ahead of `approved_devices` accept rules — with automatic **QUIC (`UDP 443`)** blocking while any app block is active (and automatic cleanup when unblocked).
- **Deep Auto Device Identification & Online OUI Lookup:** Reads DHCP `active-host-name` and `/ip/neighbor` (`MNDP/LLDP/CDP`) hints, automatically queries online MAC/OUI vendor APIs (`maclookup.app` with `macvendors.com` fallback) with a permanent local cache (`oui_cache_v1.json`) and gentle rate-limiting, and classifies 50+ consumer/network/IoT/PC vendors into clean display names and icons.
- **Smart Name Recommendations & 1-Tap Apply:** Shows `💡 Suggested` chips on Pending Request cards and a 1-tap **Use Suggested Name** chip + **Lookup Device Online** button in `DeviceDetailSheet` — including Private Wi-Fi randomized-MAC heuristics (Android DHCP, Windows `MSFT`, and Apple/iOS fingerprints).

---

## Previous Highlights (v1.5.1)

- **New Name & Brand: MikroGuard** — the app is now called **MikroGuard** on your home screen, in the top bar, the Setup Wizard, and in VPN / new-device notifications. Your existing install upgrades in place via OTA with all settings and VPN configuration preserved.
- **New Launcher Icon:** A router with a protective shield inside a radar ring and three orbiting device nodes, delivered as an Android Adaptive Icon (safe-zone scaled so nothing is clipped on circle, squircle, or rounded-square launchers) plus legacy and round icons for every density.
- **New About Section (`حول التطبيق` / `About`)** in **Settings**, showing the MikroGuard logo, version, **Developed by Said Abdul Aziem**, and clickable links to Email (`cairocoder@gmail.com`), Website (`cairocoder.com`), Facebook, LinkedIn, and X (`cairocoder`).

---

## Previous Highlights (v1.5.0)

- **Dedicated In-App Analytics Tab (`إحصائيات` / `Analytics`):** Filter per-device and total data consumption across any custom **From Date → To Date** range using Material 3 date pickers, plus 1-tap quick presets (`Today`, `Yesterday`, `7 Days`, `30 Days`, `This Month`).
- **Total Summary & Interactive Daily Bar Chart:** Hero card displaying Total Consumption, Download/Upload breakdown, Active Devices count, and Daily Average, paired with a tap-to-inspect daily bar chart.
- **Per-Device Breakdown, Sorting & CSV Export:** Search and sort devices by Top Usage, Download, Upload, or Name, view each device's percentage share bar, tap any device for its day-by-day consumption sheet, and export the filtered range to **CSV**.
- **Hybrid Usage Ledger + Optional 1-Tap 24/7 Router-Side Collector:** Reboot-safe and counter-reset-safe local daily ledger (up to 180 days, recorded in both foreground and background polling, works offline) + optional 1-tap RouterOS `mikrotek_usage_collector` / `mikrotek_usage_db` script with deduplicated `max(local, router)` merging so consumption is tracked 24/7 even when your phone is offline.

---

## Previous Highlights (v1.4.0)

- **Timestamps Everywhere:** Clear bilingual timestamps with relative time on **Pending Requests** (`Requested: Dec 21 • 5:02 PM (3m ago)`), **Approved Devices** (`Approved: ...`), and **Blocked Devices** (`Blocked: ...`) — powered by local first-seen tracking, RouterOS native `creation-time` (v7 & v6), and embedded `@ts=` comment tags.
- **Zero-Restart VPN & Network-Change Recovery:** Atomic `connectionGeneration` guard + clean OpenVPN 3 force-teardown + 18s connect watchdog + Android `ConnectivityManager.NetworkCallback` + OkHttp connection-pool eviction — switching from an offline/VPN-blocked network to a working network now reconnects cleanly without ever restarting the app!
- **Deep Device Identification & Naming:** Embedded offline IEEE OUI vendor database (220+ consumer/home prefixes: Samsung, Apple, Huawei, Honor, Xiaomi, Oppo, OnePlus, Intel, Dell, HP, Lenovo, LG, Sony/PlayStation, Xbox, EZVIZ/Hikvision, TP-Link, Espressif/Tuya/Shelly, etc.) + DHCP `class-id` OS detection (`Android`, `Windows`, `IoT`) + **Randomized / Private Wi-Fi MAC detection**!

---

## Previous Highlights (v1.3.0)

- **Live Bilingual Switch (`العربية / English`)** with automatic RTL/LTR layout switching in Setup Wizard and Settings.
- **Unmistakable VPN ON/OFF Switch:** Vivid green `VPN ON • 10.10.20.x` vs. muted gray `VPN OFF`, amber `Connecting`, and red `Error`.
- **Step-by-Step Connection Diagnostics & Error Codes:** Numbered progress steps for both **VPN** and **Router API** connections, mapped into plain-language bilingual error cards with actionable tips (`ERR-VPN-PERM`, `ERR-VPN-CONFIG`, `ERR-VPN-DNS`, `ERR-VPN-PORT443`, `ERR-VPN-CERT`, `ERR-VPN-AUTH`, `ERR-VPN-TUN`, `ERR-API-UNREACHABLE`, `ERR-API-TIMEOUT`, `ERR-API-AUTH`, `ERR-API-REST-OFF`).
- **Per-Connection VPN Session Logs:** Tracks the last 10 connection attempts separately with 3 copy buttons: **Copy Error**, **Copy Connection Log**, and **Copy All**.
- **3-Step First-Run Setup Wizard** (re-openable anytime from Settings).
- **Real-Time New-Device Notifications** with inline **Allow / Block** notification actions (WorkManager + BroadcastReceiver).
- **Per-Device Data Quotas** (`100 MB`, `500 MB`, `1 GB`, `2 GB`, `3 GB`, `10 GB`, `Unlimited`) + live download/upload speed + RouterOS quota enforcer scheduler + 1-tap Reset Quota.
- **Parental Controls:** 1-tap **Pause Internet** (`1h`, `2h`, `Resume`) using native RouterOS address-list timeouts + daily **Bedtime Schedule** (`22:00 – 07:00`, overnight-safe) via RouterOS firewall filter rules.
- **Selectable Device Type Icons** (Phone, Laptop, TV, Gaming, Smart Home, Other) with smart hostname auto-detection.
- **QR Code Config Share & Import** (passwords excluded by default; import from QR image or config code).
- **In-App OTA Update Checker & Installer** (checks GitHub Releases and installs via Android `FileProvider`).

---

## Quick Build

```bash
ANDROID_HOME=/opt/android-sdk ./gradlew test assembleRelease
```

Release signing uses environment variables (`MIKROTEK_KEYSTORE_PATH`, `MIKROTEK_KEYSTORE_PASSWORD`, `MIKROTEK_KEY_ALIAS`, `MIKROTEK_KEY_PASSWORD`). No secrets are stored in this repository.

---

<div dir="rtl">

## نبذة سريعة (بالعربية)

**MikroGuard** هو الاسم الجديد لتطبيق *Mikrotek Manager*.

### ما الجديد في v1.6.0
- **حظر التطبيقات والفئات لكل جهاز:** احظر تطبيقات محددة (`YouTube`، `TikTok`، `Facebook`، `Instagram`، `WhatsApp`، `Snapchat`، `Netflix`، `Roblox`، `Gaming`) أو فئات كاملة (`سوشيال ميديا`، `فيديو وبث`، `ألعاب`، `محادثات`) عن أي جهاز بضغطة واحدة عبر قواعد `TLS SNI` مع حظر `QUIC (UDP 443)` تلقائياً أثناء تفعيل الحظر وإزالته تلقائياً عند فك الحظر.
- **تعرّف أعمق على الأجهزة وبحث أونلاين عن الـ OUI:** قراءة `active-host-name` و `/ip/neighbor` + بحث أونلاين تلقائي عن الشركة المصنّعة للـ MAC مع كاش محلي دائم وتصنيف ذكي لنوع الجهاز.
- **اقتراحات ذكية لأسماء الأجهزة واعتماد بضغطة واحدة:** بطاقة اقتراح `💡 اقتراح` على طلبات الاتصال الجديدة وزر **اعتماد الاسم المقترح** و**بحث أونلاين عن نوع الجهاز** داخل تفاصيل الجهاز (حتى لأجهزة Private Wi-Fi العشوائية).

### ما جاء في v1.5.1
- **اسم وهوية جديدة: MikroGuard** — يظهر الاسم الجديد على الشاشة الرئيسية وفي الشريط العلوي ومعالج الإعداد وإشعارات الـ VPN والأجهزة الجديدة، مع التحديث فوق النسخة الحالية بدون فقدان أي إعدادات.
- **أيقونة جديدة** على شكل راوتر بدرع حماية داخل حلقة رادار وحولها ثلاث أجهزة، بمقاسات Adaptive Icon مظبوطة لا تُقص على أي شكل أيقونة.
- **قسم جديد «حول التطبيق»** في **الإعدادات** يعرض شعار MikroGuard والإصدار، و**تطوير: Said Abdul Aziem**، وروابط قابلة للضغط: البريد `cairocoder@gmail.com`، الموقع `cairocoder.com`، وفيسبوك ولينكدإن و X.

تطبيق أندرويد مجاني ومفتوح المصدر لإدارة راوتر **MikroTik RouterOS 7** المنزلي بسهولة بالعربية والإنجليزية:

- **موافقة وحظر الأجهزة الجديدة** بضغطة واحدة مع إشعارات فورية تحتوي على زري **قبول / رفض** مباشرة من الإشعار.
- **VPN مدمج أصلي (OpenVPN 3)** للتحكم في الراوتر من خارج البيت على 4G/5G بمفتاح واضح (**VPN شغال / VPN مقفول**).
- **تشخيص خطوة بخطوة وأكواد أخطاء واضحة** مع نصائح عملية وسجل منفصل لكل محاولة اتصال (نسخ الخطأ / نسخ هذه المحاولة / نسخ الكل).
- **حصص بيانات يومية لكل جهاز** (100MB، 500MB، 1GB، 2GB، 3GB، 10GB، غير محدود) + **إيقاف مؤقت للإنترنت** (ساعة / ساعتين) + **جدول النوم اليومي**.
- **مشاركة واستيراد الإعدادات عبر QR Code** + **تحديث تلقائي من داخل التطبيق**.

اقرأ [الدليل العربي الكامل](docs/GUIDE-AR.md) للشرح بالتفصيل.

**تطوير: Said Abdul Aziem** · [cairocoder.com](https://cairocoder.com) · [البريد](mailto:cairocoder@gmail.com) · [Facebook](https://facebook.com/cairocoder) · [LinkedIn](https://linkedin.com/in/cairocoder) · [X](https://x.com/cairocoder)

</div>

---

## Developer

**Developed by Said Abdul Aziem** · [cairocoder.com](https://cairocoder.com) · [Email](mailto:cairocoder@gmail.com) · [Facebook](https://facebook.com/cairocoder) · [LinkedIn](https://linkedin.com/in/cairocoder) · [X](https://x.com/cairocoder)
