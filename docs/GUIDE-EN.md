# Mikrotek Manager — Simple Non-Technical Guide

This guide walks you through setting up **Mikrotek Manager** on your home MikroTik router and Android phone in under 5 minutes — including **built-in OpenVPN** so you can manage your router from anywhere without installing a second VPN app.

---

## What You Need
1. **An Android phone** running Android 8.0 or newer (fully compatible with Android 14 & 15).
2. **A MikroTik router** running **RouterOS 7.x** (tested live on **RouterOS 7.25.3** on **MikroTik hEX RB750Gr3**; compatible with any RouterOS 7.1+ model such as hEX, hAP ac2/ac3/ax2/ax3, RB4011, RB5009, L009, etc.).
   - *Note:* Routers on **RouterOS 6.45+** are also supported via **Native API (port 8728)** in the app's Settings, though RouterOS 7.x is recommended.

---

## Step 1: Download & Install the App
1. Open the **[Latest Release page](https://github.com/cairocoder/mikrotek-manager/releases/latest)**.
2. Download **`MikrotekManager-v1.2.1.apk`** on your Android phone.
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

## Step 4: Manage Your Router From Anywhere (Built-In OpenVPN!)

Starting in **v1.2.1**, **Mikrotek Manager** embeds a full native **OpenVPN 3** client (`VpnService`) directly inside the app — you do **not** need to install OpenVPN Connect or any second app!

Open **Settings → Built-in VPN (OpenVPN)** and pick whichever of the **3 setup modes** fits you best:

1. **Auto-Setup (Recommended — 1 Tap on Home Wi-Fi):**
   - Tap **Enable Remote Access (VPN) Automatically** while connected to your home Wi-Fi.
   - The app automatically enables MikroTik Cloud DDNS, configures OpenVPN over **TCP port 443** (works reliably on 4G/5G even on DPI-restricted networks like Egypt), creates a dedicated random PPP credential, and saves the configuration locally inside the app — **zero `.ovpn` files needed**.
   - If your MikroTik sits behind an ISP modem/router, the app displays a 1-line Port Forward hint (`TCP 443 -> <MikroTik WAN IP>`).
2. **Manual Setup:**
   - Enter just the essentials: Server Host / DDNS, Port (default `443`), Protocol (`TCP` / `UDP`), Username, Password, and an optional CA Certificate PEM.
3. **Import `.ovpn` Profile:**
   - Pick any existing `.ovpn` file from your phone and enter your VPN Username & Password.

### Smart Auto-Detect
- At home on Wi-Fi, the app connects directly over LAN (`192.168.88.1`).
- Away from home on 4G/5G, Auto-Detect sees LAN is unreachable and automatically starts the built-in OpenVPN tunnel to reach your router over `10.10.20.1` (split-tunneled so regular mobile traffic stays at full speed).
- You can also toggle VPN manually anytime from the top bar chip and inspect live logs via **VPN Log**.

---

## Troubleshooting & FAQ

### 1. How do I temporarily allow guests without approving each device?
Toggle **Default Block** off inside **Mikrotek Manager**. New devices will get internet access immediately, and you can turn Default Block back on anytime.

### 2. How do I reset a device's data usage counter?
Open the **Devices** tab → tap the device → tap **Reset Counters**.

### 3. Built-in VPN won't connect over 4G/5G — what should I check?
- Tap **VPN Log** in the top bar to see the live OpenVPN diagnostic log.
- Ensure TCP port `443` is forwarded on your ISP router to your MikroTik's WAN IP.
- Confirm you granted Android's one-time VPN permission prompt.

### 4. Does the app send my data to any cloud server?
No. All communication happens directly between your phone and your MikroTik router.
