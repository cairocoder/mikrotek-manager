# ==============================================================================
# Mikrotek Manager - RouterOS v7 Setup Script
# Repository: https://github.com/cairocoder/mikrotek-manager
# Compatible with: MikroTik RouterOS 7.1+ (tested live on RouterOS 7.25.3)
# Features:
#   - Dedicated API user for the Mikrotek Manager Android app
#   - Default-Block Wi-Fi/LAN whitelist (new devices wait for your 1-tap Approve)
#   - Automatic per-device Simple Queues for real-time speed & total usage tracking
#   - Optional OpenVPN over TCP 443 remote access section (commented below)
# ==============================================================================
# BEFORE RUNNING:
#   1. Replace "CHANGE_ME_STRONG_PASSWORD" below with your own strong password.
#   2. Adjust lanSubnet if your home LAN is not 192.168.88.0/24.
#   3. Make sure your router has LAN and WAN interface lists (default on MikroTik).
#   4. Connect your own phone/laptop to the network FIRST so step [4/6]
#      automatically approves your device and you are NOT locked out!
#   5. Paste into WinBox -> New Terminal (or WebFig -> Terminal).
# ==============================================================================

:local apiUser "mikrotek_app"
:local apiPass "CHANGE_ME_STRONG_PASSWORD"
:local lanSubnet "192.168.88.0/24"
:local vpnSubnet "10.10.20.0/24"

:put ">>> [1/6] Creating/updating dedicated API user ($apiUser)..."
:if ([:len [/user find name=$apiUser]] = 0) do={
    /user add name=$apiUser password=$apiPass group=full comment="Mikrotek Manager Android App"
} else={
    /user set [find name=$apiUser] password=$apiPass group=full comment="Mikrotek Manager Android App"
}

:put ">>> [2/6] Enabling REST API (www, port 80) and Native API (api, port 8728) on LAN + VPN only..."
/ip service set www disabled=no port=80 address="$lanSubnet,$vpnSubnet"
/ip service set api disabled=no port=8728 address="$lanSubnet,$vpnSubnet"

:put ">>> [3/6] Disabling FastTrack so Simple Queues accurately track per-device usage..."
# NOTE: FastTrack bypasses Simple Queues in RouterOS. Disabling it allows
# accurate real-time speed & total byte counters per device. On typical home
# connections (up to ~300 Mbps on hEX RB750Gr3 / hAP ax2 / etc.), CPU impact is minimal.
:foreach ft in=[/ip firewall filter find action=fasttrack-connection] do={
    /ip firewall filter set $ft disabled=yes comment="Disabled by Mikrotek Manager for per-device queue accounting"
}

:put ">>> [4/6] Auto-approving currently active DHCP leases so your own device is NOT locked out..."
:foreach lease in=[/ip dhcp-server lease find status=bound disabled=no] do={
    :local ip [/ip dhcp-server lease get $lease address]
    :local mac [/ip dhcp-server lease get $lease mac-address]
    :local host [/ip dhcp-server lease get $lease host-name]
    :local dyn [/ip dhcp-server lease get $lease dynamic]
    :local label $host
    :if ([:len $label] = 0) do={ :set label $ip }

    # Make current active leases static so each device keeps its IP
    :if ($dyn = true) do={
        /ip dhcp-server lease make-static $lease
    }

    # Add to approved_devices whitelist if not already listed
    :if ([:len [/ip firewall address-list find list=approved_devices address=$ip]] = 0) do={
        /ip firewall address-list add list=approved_devices address=$ip comment="$mac | $label"
    }

    # Ensure a Simple Queue exists for per-device usage tracking
    :local qName ("dev-" . $ip)
    :if ([:len [/queue simple find target="$ip/32"]] = 0) do={
        /queue simple add name=$qName target="$ip/32" max-limit=0/0 comment="$mac | $label"
    }
}

:put ">>> [5/6] Installing safe Default-Block firewall rules (forward chain only)..."
# Remove previous Mikrotek Manager rules for clean idempotent re-runs
/ip firewall filter remove [find comment~"^MIKROTEK_"]

# Ensure LAN / WAN interface lists exist before adding rules
:if ([:len [/interface list find name=LAN]] > 0 && [:len [/interface list find name=WAN]] > 0) do={
    # Rules are placed at the top of the forward chain in this exact order:
    #   1. Accept established,related,untracked connections
    #   2. Drop explicitly rejected devices (address-list: rejected_devices)
    #   3. Accept approved devices (address-list: approved_devices)
    #   4. Drop all other unapproved LAN -> WAN traffic (toggleable from the Android app)
    /ip firewall filter add chain=forward in-interface-list=LAN out-interface-list=WAN \
        action=drop comment="MIKROTEK_DEFAULT_BLOCK" place-before=0
    /ip firewall filter add chain=forward in-interface-list=LAN out-interface-list=WAN \
        src-address-list=approved_devices action=accept comment="MIKROTEK_APPROVED_ACCEPT" place-before=0
    /ip firewall filter add chain=forward in-interface-list=LAN out-interface-list=WAN \
        src-address-list=rejected_devices action=drop comment="MIKROTEK_REJECTED_DROP" place-before=0
    /ip firewall filter add chain=forward connection-state=established,related,untracked \
        action=accept comment="MIKROTEK_EST_REL" place-before=0
} else={
    :put "WARNING: Interface lists LAN/WAN not found. Add them under /interface/list and re-run."
}

:put ">>> [6/6] Installing DHCP lease-script for automatic per-device Simple Queue creation..."
:local leaseScript ":if (\$leaseBound = 1) do={ :local qName (\"dev-\" . \$leaseActIP); :if ([:len [/queue simple find target=(\$leaseActIP . \"/32\")]] = 0) do={ /queue simple add name=\$qName target=(\$leaseActIP . \"/32\") max-limit=0/0 comment=(\$leaseActMAC . \" | \" . \$leaseActIP) } }"
:foreach srv in=[/ip dhcp-server find disabled=no] do={
    /ip dhcp-server set $srv lease-script=$leaseScript
}

:put "=========================================================================="
:put "MIKROTEK MANAGER SETUP COMPLETE!"
:put "  API User : $apiUser"
:put "  LAN Host : 192.168.88.1 (Port 80 - REST API v7)"
:put "  VPN Host : 10.10.20.1 (if OpenVPN remote access is enabled)"
:put "Open the Mikrotek Manager Android app -> Settings -> enter your password."
:put "=========================================================================="

# ==============================================================================
# OPTIONAL: Remote Access via OpenVPN over TCP 443
# ==============================================================================
# Why OpenVPN over TCP 443?
# In some countries (including Egypt), mobile networks use Deep Packet Inspection
# (DPI) to block WireGuard UDP traffic. Running OpenVPN on TCP port 443 looks
# like regular HTTPS traffic and works reliably over 4G/5G mobile data.
#
# Uncomment and customize the block below ONLY if you want remote access from
# outside your home network (also forward TCP port 443 on your ISP modem to your
# MikroTik WAN IP, and enable /ip cloud set ddns-enabled=yes).
# ==============================================================================
#
# # 1. Create self-signed CA & server certificate
# /certificate add name=ovpn-ca common-name=mikrotik-ovpn-ca key-size=2048 days-valid=3650 key-usage=crl-sign,key-cert-sign
# /certificate sign ovpn-ca
# /certificate add name=ovpn-server common-name=mikrotik-ovpn-server key-size=2048 days-valid=3650 key-usage=digital-signature,key-encipherment,tls-server
# /certificate sign ovpn-server ca=ovpn-ca
#
# # 2. Create VPN IP pool & PPP profile (10.10.20.0/24)
# /ip pool add name=ovpn-pool ranges=10.10.20.2-10.10.20.20
# /ppp profile add name=ovpn-profile local-address=10.10.20.1 remote-address=ovpn-pool change-tcp-mss=yes
#
# # 3. Create VPN login user (change the password!)
# /ppp secret add name=my_vpn_user password="CHANGE_ME_VPN_PASSWORD" service=ovpn profile=ovpn-profile
#
# # 4. Enable OpenVPN server on TCP 443 with AES-256-GCM
# /interface ovpn-server server set enabled=yes port=443 mode=ip protocol=tcp \
#     default-profile=ovpn-profile certificate=ovpn-server require-client-certificate=no \
#     auth=sha256 cipher=aes256-gcm
#
# # 5. Allow OpenVPN TCP 443 + management access from VPN subnet
# /ip firewall filter add chain=input protocol=tcp dst-port=443 action=accept comment="MIKROTEK_OVPN_TCP443" place-before=0
# /ip firewall filter add chain=input src-address=10.10.20.0/24 action=accept comment="MIKROTEK_OVPN_ADMIN" place-before=0
# /ip firewall filter add chain=forward src-address=10.10.20.0/24 action=accept comment="MIKROTEK_OVPN_LAN" place-before=0
#
# # 6. Enable MikroTik Cloud DDNS so you have a permanent hostname
# /ip cloud set ddns-enabled=yes ddns-update-interval=5m
# # Run '/ip cloud print' to get your dns-name, and export ovpn-ca for your .ovpn profile.
