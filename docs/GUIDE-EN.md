# Mikrotek Manager — Simple Non-Technical Guide

This guide walks you through setting up **Mikrotek Manager** on your home MikroTik router and Android phone in under 5 minutes — no networking background required.

---

## What You Need
1. **An Android phone** running Android 8.0 or newer.
2. **A MikroTik router** running **RouterOS 7.x** (tested live on **RouterOS 7.25.3** on **MikroTik hEX RB750Gr3**; compatible with any RouterOS 7.1+ model such as hEX, hAP ac2/ac3/ax2/ax3, RB4011, RB5009, L009, etc.).
   - *Note:* Routers on **RouterOS 6.45+** are also supported via **Native API (port 8728)** in the app's Settings, though RouterOS 7.x is recommended.

---

## Step 1: Download & Install the App
1. Open the **[Latest Release page](https://github.com/cairocoder/mikrotek-manager/releases/latest)**.
2. Download **`MikrotekManager-v1.1.0.apk`** on your Android phone.
3. Tap the downloaded file to install. If Android asks to allow installing from unknown sources, allow it and finish installation.

---

## Step 2: Prepare Your MikroTik Router (One-Time Copy & Paste)

> **Important:** Stay connected to your home Wi-Fi while running this step. The script automatically approves every currently connected device so you will **never** lock yourself out.

1. Open [`scripts/mikrotik-setup-v7.rsc`](../scripts/mikrotik-setup-v7.rsc).
2. Copy the entire script and replace:
   ```
   CHANGE_ME_STRONG_PASSWORD
   ```
   with your own strong password (remember it — you will enter it in the app).
3. Open your MikroTik router's Terminal:
   - **Using a browser (WebFig):** Go to `http://192.168.88.1`, log in, and click **Terminal** in the top-right corner.
   - **Or using WinBox:** Log in and click **New Terminal** in the left menu.
4. **Paste** the script and press **Enter**.
5. When you see `MIKROTEK MANAGER SETUP COMPLETE!`, your router is ready.

---

## Step 3: Connect the Android App
1. Open **Mikrotek Manager** on your phone and go to the **Settings** tab.
2. The default settings are already pre-filled:
   - **LAN Host:** `192.168.88.1`
   - **Protocol:** `REST API (RouterOS v7)` — Port `80`
   - **Username:** `mikrotek_app`
3. Enter the **password** you chose in Step 2.
4. Tap **Save**, then tap **Test Connection**.
5. Once your router model and RouterOS version appear, you are all set!

### Everyday Use
- **Requests tab:** Any new device joining your Wi-Fi appears here. Tap **Approve** to grant internet access, or **Reject** to keep it blocked.
- **Devices tab:** View real-time speed and total download/upload usage per device. Tap any device to rename it, set a speed limit, reset its usage counter, or block it.

---

## Step 4 (Optional): Manage Your Router From Outside Home (4G / 5G)

To manage your router when you are away from home, connect via a VPN to your MikroTik:
- **WireGuard** works great on most networks.
- **OpenVPN over TCP 443:** In countries where mobile carriers block WireGuard UDP via Deep Packet Inspection (DPI), running **OpenVPN on TCP port 443** looks like standard HTTPS traffic and works reliably on 4G/5G.
- A ready-to-use commented OpenVPN TCP 443 block is included at the bottom of [`scripts/mikrotik-setup-v7.rsc`](../scripts/mikrotik-setup-v7.rsc). Uncomment it, set your VPN password, and forward TCP port `443` from your ISP modem to your MikroTik.
- When **Connection Mode** is set to **Auto**, the app tries `192.168.88.1` at home and automatically falls back to `10.10.20.1` over VPN.

---

## Troubleshooting & FAQ

### 1. How do I temporarily allow guests without approving each device?
Toggle **Default Block** off inside **Mikrotek Manager**. New devices will get internet access immediately, and you can turn Default Block back on anytime.

### 2. How do I reset a device's data usage counter?
Open the **Devices** tab → tap the device → tap **Reset Counters**.

### 3. The app cannot connect to my router — what should I check?
- Make sure your phone is connected to your MikroTik Wi-Fi (or your VPN is active if you are away).
- Verify your router's LAN IP matches the **LAN Host** in Settings (default `192.168.88.1`).
- Double-check the `mikrotek_app` password matches what you put in the setup script.

### 4. Does the app send my data to any cloud server?
No. All communication happens directly between your phone and your MikroTik router.
