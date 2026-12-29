# MikroGuard User Guide — v1.9.2

**MikroGuard** is the new name of *Mikrotek Manager* (same app and package; it updates over your current install without losing settings).

## What's New in v1.9.2
- **Redesigned switches on every screen:** OFF switches now show a warm sand track with a navy-slate knob and a fine navy outline; ON switches are Deep Navy (light mode) or Warm Gold (dark mode), matching the MikroGuard palette. The VPN OFF dot is restyled to match.

## What's New in v1.9.1
- **Pending Requests show full device details:** type, model/suggested name, discovery source (or "OUI Only"), IP, MAC, hostname, vendor and DHCP info; tap a pending card to open full Device Details with Allow/Block, and use **Smart Scan** on the Pending tab.
- **Better model discovery:** multicast reception fixed, new pending devices scanned immediately, unicast SSDP + Samsung SmartView probes, short Samsung hostnames decoded.
- **Large device-type badge and a per-device "Check Type" button** on Approved, Pending and Blocked cards and in Device Details.
- **App Logs** moved to Settings → Advanced Settings; the duplicate Home VPN shortcut is now **Smart Scan**.
- **🔞 Adult & Pornography (+18)** now appears as a category inside the App & Content Blocker (synced with the +18 Safe DNS switch), and Home has a 1-tap **Block +18 Home-Wide** toggle showing "Active on X of Y devices".

## What's New in v1.9.0
- **Deep Device Model Identification (Approved, Pending & Blocked):** Identifies exact models such as **Samsung Galaxy A56 5G**, **Samsung Galaxy Tab S9+**, **iPhone 16 Pro Max**, **LG WebOS TV**, and **PlayStation 5** using an offline catalog (`DeviceModelCatalog`), active LAN **mDNS / SSDP / NetBIOS / rDNS** discovery (`LanModelDiscovery`), and online model-code lookup (`ModelOnlineLookup`).
- **Tablet Detection & Permanent Model Memory:** Adds a dedicated **Tablet** device type (`DeviceType.TABLET`) and permanently stores discovered models & discovery sources (`mDNS`, `UPnP`, `DHCP Model`, `NetBIOS`, `Online Model`, `OUI`) in `DeviceKnowledgeStore` so devices stay identified over 5G/VPN and across all tabs.
- **1-Tap Smart Scan & Auto-Naming:** Use the **Smart Scan** button on the Devices tab to probe LAN & online sources, and tap **Auto-name X devices** (or **Apply Suggested Name** in Device Details) to save discovered names to MikroTik DHCP comments.

## What's New in v1.8.0
- **Animated Splash Screen:** Dark indigo cold-start theme with pulsing radar rings behind the MikroGuard icon while data loads in the background.
- **Custom Device Categories & Analytics Filter:** Pre-seeded `Family`, `Kids`, `Guests`, `Friends`, and `Smart Home` groups (plus create/edit/delete custom groups), 1-tap group restrictions & Pause/Unpause All, and category-filtered Analytics + Usage by Category breakdown.
- **Adult / +18 Safe DNS Filter & Custom Website Blocker:** Per-device & per-category Cloudflare Family (`1.1.1.3`) DNS enforcement with DoT (`TCP 853`) bypass blocking, plus custom domain blocking.
- **Persistent Local Device Knowledge Base:** Permanently saves recognized devices & OUI vendors locally for instant offline identification.
- **Router Health, Ping, Reboot & Activity Timeline:** Live CPU/RAM/Uptime/Temp/Ping + confirmed Reboot + persistent Activity Timeline.
- **UX Polish:** Decoupled Router status badge with transient VPN failure guard & cleaner Pending Request cards without duplicate MACs.

## Previous Highlights (v1.6.0)
- **Per-Device App & Category Blocker:** Open any approved device to toggle individual apps (`YouTube`, `TikTok`, `Facebook`, `Instagram`, `WhatsApp`, `Snapchat`, `Netflix`, `Roblox`, `Gaming`) or full categories (`Social Media`, `Streaming`, `Gaming`, `Chat`) in 1 tap. Rules use RouterOS `TLS SNI` placed before general allow rules and automatically drop `QUIC (UDP 443)` for that device while any app block is active.
- **Deep Auto Device Identification & Online OUI Lookup:** Reads DHCP `active-host-name` and `/ip/neighbor` (`MNDP/LLDP/CDP`), queries online OUI vendor databases (`maclookup.app` + `macvendors.com` fallback) asynchronously with a permanent local cache, and classifies vendors into clean names and device icons.
- **Smart Name Recommendations & 1-Tap Apply:** Pending request cards show `💡 Suggested` chips, and `DeviceDetailSheet` includes a 1-tap **Use Suggested Name** chip plus an on-demand **Lookup Device Online** button (including Private Wi-Fi heuristics for Android, Windows, and Apple devices).

## Previous Highlights (v1.5.1)
- **New name: MikroGuard** on the home screen, top app bar, Setup Wizard, and VPN / new-device notifications.
- **New icon:** a router with a protective shield inside a radar ring, surrounded by network devices.
- **About section:** open **Settings** and scroll to the **About** card to see the MikroGuard logo and version, **Developed by Said Abdul Aziem**, and clickable links to Email ([cairocoder@gmail.com](mailto:cairocoder@gmail.com)), Website ([cairocoder.com](https://cairocoder.com)), [Facebook](https://facebook.com/cairocoder), [LinkedIn](https://linkedin.com/in/cairocoder), and [X](https://x.com/cairocoder).


## What's New in v1.5.0
- **Dedicated In-App Analytics Tab:** Filter per-device and total network consumption by **From Date → To Date** with quick presets (`Today`, `Yesterday`, `7 Days`, `30 Days`, `This Month`).
- **Total Summary & Interactive Daily Bar Chart:** Shows Total Usage, Download/Upload split, Active Devices, Daily Average, and a tap-to-inspect daily bar chart.
- **Per-Device Breakdown & CSV Export:** Search & sort devices (Top Usage, Download, Upload, Name), inspect each device's percentage share and day-by-day breakdown sheet, and share/export **CSV** for the selected range.
- **Hybrid Ledger + Optional 1-Tap 24/7 Router-Side Collector:** Reboot-safe local daily ledger (180-day retention, works offline) plus optional 1-tap RouterOS 24/7 logging (`mikrotek_usage_collector` + `mikrotek_usage_db`) with deduplicated `max(local, router)` merging.

## Previous Highlights (v1.4.0)
- **Timestamps on Every Tab:** Shows exact arrival time on **Pending Requests**, approval time on **Approved Devices**, and block time on **Blocked Devices** using local first-seen tracking, RouterOS native `creation-time`, and clean `@ts=` tags.
- **Seamless Network-Switch Recovery:** Generation-guarded OpenVPN 3 teardown, 18s connect watchdog, `ConnectivityManager.NetworkCallback`, and OkHttp connection-pool eviction eliminate stuck connections when moving from offline/VPN-blocked networks to working networks.
- **Deep Device Identification:** Offline 220+ IEEE OUI vendor database + DHCP `class-id` OS detection + Private Wi-Fi randomized MAC detection so devices show clean names & vendor badges instead of `localhost`.

## 1. Installation & First-Run Setup Wizard
1. Download the latest signed **APK** from [GitHub Releases](https://github.com/cairocoder/mikrotek-manager/releases/latest).
2. On first launch, the **3-Step Setup Wizard** opens automatically (and can be re-opened anytime from **Settings → Run Setup Wizard**):
   - **Step 1:** Choose **English** or **العربية**, enter your Router LAN IP (default `192.168.88.1`), API Username, and API Password, then tap **Test Connection** to see live step-by-step diagnostics.
   - **Step 2:** Toggle **Default Block** to hold unknown Wi-Fi devices until you approve them.
   - **Step 3:** Tap **1-Tap Auto-Setup** to provision MikroTik's built-in OpenVPN server automatically, or skip for later.

## 2. Built-in VPN, Step Diagnostics & Error Codes
- The top bar features an unmistakable **VPN ON / OFF** switch (`VPN ON • 10.10.20.x` in vivid green, `VPN OFF` in muted gray, `Connecting` in amber, `Error` in red).
- Both **VPN** and **Router API** connections display numbered progress steps and structured bilingual error cards with actionable tips (`ERR-VPN-PERM`, `ERR-VPN-CONFIG`, `ERR-VPN-DNS`, `ERR-VPN-PORT443`, `ERR-VPN-CERT`, `ERR-VPN-AUTH`, `ERR-VPN-TUN`, `ERR-API-UNREACHABLE`, `ERR-API-TIMEOUT`, `ERR-API-AUTH`, `ERR-API-REST-OFF`).
- **Per-Connection VPN Logs:** Tap **VPN Log** to inspect the last 10 connection attempts individually with **Copy Error**, **Copy Connection Log**, and **Copy All**.

## 3. Data Quotas, Live Speed & Parental Controls
Tap any approved device to open its control sheet:
- **Device Type Icons:** Phone, Laptop, TV, Gaming, Smart Home, or Other (auto-guessed from hostname).
- **Data Quotas:** Pick `100 MB`, `500 MB`, `1 GB`, `2 GB`, `3 GB`, `10 GB`, or `Unlimited`. Enforced directly on RouterOS via Simple Queues + `MIKROTEK_QUOTA_ENFORCER` scheduler, with a 1-tap **Reset Quota** button.
- **Pause Internet:** Pause a device for `1h` or `2h` using native RouterOS address-list timeouts (auto-resumes even if your phone is off).
- **Daily Bedtime Schedule:** Block a device daily during any time window (e.g., `22:00 – 07:00`, overnight-safe).

## 4. Notifications, QR Config Share & In-App OTA Updates
- **New Device Notifications:** Receive instant alerts with inline **Allow / Block** buttons directly in the notification shade.
- **QR Code Share & Import:** Share your config from Settings (passwords excluded by default) and import on another phone from a QR screenshot or pasted config code.
- **In-App Updates:** Automatically checks `cairocoder/mikrotek-manager` Releases and downloads/installs updates directly via Android `FileProvider`.

## 5. About
- Go to **Settings → About** to see the installed MikroGuard version and developer contact links.
- **Developed by Said Abdul Aziem** · [cairocoder.com](https://cairocoder.com) · [Email](mailto:cairocoder@gmail.com) · [Facebook](https://facebook.com/cairocoder) · [LinkedIn](https://linkedin.com/in/cairocoder) · [X](https://x.com/cairocoder)
