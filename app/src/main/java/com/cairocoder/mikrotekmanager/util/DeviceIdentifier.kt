package com.cairocoder.mikrotekmanager.util

import com.cairocoder.mikrotekmanager.data.DeviceModelCatalog
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import java.util.Locale

data class VendorInfo(
    val vendorName: String,
    val defaultType: DeviceType
)

data class DeviceIdentity(
    val displayName: String,
    val vendorName: String,
    val osHint: String,
    val deviceType: DeviceType,
    val isRandomizedMac: Boolean,
    val recommendedNameAr: String? = null,
    val recommendedNameEn: String? = null,
    val recommendationReason: String? = null,
    val neighborHint: String = "",
    val exactModel: String = "",
    val discoverySource: String = ""
)

object DeviceIdentifier {

    private val MAC_LIKE_REGEX = Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$|^[0-9A-Fa-f]{12}$")

    /**
     * Curated offline IEEE OUI database (220+ top real-world consumer/home MAC prefixes).
     */
    private val OUI_MAP: Map<String, VendorInfo> = mapOf(
        // Samsung (Phones / Tablets / TVs)
        "CC:B1:1A" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:12:47" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:15:99" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:16:32" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:17:D5" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:1A:8A" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:1D:25" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:21:19" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:23:39" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:24:54" to VendorInfo("Samsung", DeviceType.PHONE),
        "00:26:37" to VendorInfo("Samsung", DeviceType.PHONE),
        "08:08:C2" to VendorInfo("Samsung", DeviceType.PHONE),
        "08:D4:2B" to VendorInfo("Samsung", DeviceType.PHONE),
        "10:1D:C0" to VendorInfo("Samsung", DeviceType.PHONE),
        "14:49:E0" to VendorInfo("Samsung", DeviceType.PHONE),
        "18:3A:2D" to VendorInfo("Samsung", DeviceType.PHONE),
        "24:4B:81" to VendorInfo("Samsung", DeviceType.PHONE),
        "28:98:7B" to VendorInfo("Samsung", DeviceType.PHONE),
        "30:CD:A7" to VendorInfo("Samsung", DeviceType.PHONE),
        "34:23:BA" to VendorInfo("Samsung", DeviceType.PHONE),
        "38:01:97" to VendorInfo("Samsung", DeviceType.PHONE),
        "3C:5A:37" to VendorInfo("Samsung", DeviceType.PHONE),
        "40:0E:85" to VendorInfo("Samsung", DeviceType.PHONE),
        "44:4E:1A" to VendorInfo("Samsung", DeviceType.PHONE),
        "48:44:F7" to VendorInfo("Samsung", DeviceType.PHONE),
        "50:01:BB" to VendorInfo("Samsung", DeviceType.PHONE),
        "54:88:0E" to VendorInfo("Samsung", DeviceType.PHONE),
        "5C:0A:5B" to VendorInfo("Samsung", DeviceType.PHONE),
        "60:AF:6D" to VendorInfo("Samsung", DeviceType.PHONE),
        "68:EB:AE" to VendorInfo("Samsung", DeviceType.PHONE),
        "78:47:1D" to VendorInfo("Samsung", DeviceType.PHONE),
        "84:25:DB" to VendorInfo("Samsung", DeviceType.PHONE),
        "88:32:9B" to VendorInfo("Samsung", DeviceType.PHONE),
        "90:18:7C" to VendorInfo("Samsung", DeviceType.PHONE),
        "94:35:0A" to VendorInfo("Samsung", DeviceType.PHONE),
        "A0:07:98" to VendorInfo("Samsung", DeviceType.PHONE),
        "AC:36:13" to VendorInfo("Samsung", DeviceType.PHONE),
        "B4:07:F9" to VendorInfo("Samsung", DeviceType.PHONE),
        "BC:14:85" to VendorInfo("Samsung", DeviceType.PHONE),
        "C0:BD:D1" to VendorInfo("Samsung", DeviceType.PHONE),
        "D0:22:BE" to VendorInfo("Samsung", DeviceType.PHONE),
        "D8:90:E8" to VendorInfo("Samsung", DeviceType.PHONE),
        "E4:92:FB" to VendorInfo("Samsung", DeviceType.PHONE),
        "EC:1F:72" to VendorInfo("Samsung", DeviceType.PHONE),
        "F0:25:B7" to VendorInfo("Samsung", DeviceType.PHONE),
        "F4:09:D8" to VendorInfo("Samsung", DeviceType.PHONE),
        "FC:A1:3E" to VendorInfo("Samsung", DeviceType.PHONE),

        // Apple (iPhone / iPad / Mac / AppleTV)
        "00:03:93" to VendorInfo("Apple", DeviceType.PHONE),
        "00:17:F2" to VendorInfo("Apple", DeviceType.PHONE),
        "00:1B:63" to VendorInfo("Apple", DeviceType.LAPTOP),
        "00:1E:C2" to VendorInfo("Apple", DeviceType.LAPTOP),
        "00:23:DF" to VendorInfo("Apple", DeviceType.PHONE),
        "00:25:00" to VendorInfo("Apple", DeviceType.LAPTOP),
        "00:26:BB" to VendorInfo("Apple", DeviceType.PHONE),
        "04:0C:CE" to VendorInfo("Apple", DeviceType.PHONE),
        "04:15:52" to VendorInfo("Apple", DeviceType.PHONE),
        "0C:3E:9F" to VendorInfo("Apple", DeviceType.PHONE),
        "10:DD:B1" to VendorInfo("Apple", DeviceType.LAPTOP),
        "14:10:9F" to VendorInfo("Apple", DeviceType.PHONE),
        "18:E7:F4" to VendorInfo("Apple", DeviceType.PHONE),
        "1C:AB:A7" to VendorInfo("Apple", DeviceType.PHONE),
        "20:C9:D0" to VendorInfo("Apple", DeviceType.LAPTOP),
        "24:A0:74" to VendorInfo("Apple", DeviceType.PHONE),
        "28:CF:E9" to VendorInfo("Apple", DeviceType.PHONE),
        "2C:F0:EE" to VendorInfo("Apple", DeviceType.PHONE),
        "34:36:3B" to VendorInfo("Apple", DeviceType.LAPTOP),
        "38:C9:86" to VendorInfo("Apple", DeviceType.LAPTOP),
        "3C:15:C2" to VendorInfo("Apple", DeviceType.LAPTOP),
        "40:33:1A" to VendorInfo("Apple", DeviceType.PHONE),
        "44:D8:84" to VendorInfo("Apple", DeviceType.PHONE),
        "48:60:BC" to VendorInfo("Apple", DeviceType.PHONE),
        "54:26:96" to VendorInfo("Apple", DeviceType.PHONE),
        "5C:95:AE" to VendorInfo("Apple", DeviceType.PHONE),
        "60:03:08" to VendorInfo("Apple", DeviceType.LAPTOP),
        "68:96:7B" to VendorInfo("Apple", DeviceType.PHONE),
        "70:56:81" to VendorInfo("Apple", DeviceType.PHONE),
        "78:31:C1" to VendorInfo("Apple", DeviceType.LAPTOP),
        "80:E6:50" to VendorInfo("Apple", DeviceType.LAPTOP),
        "88:63:DF" to VendorInfo("Apple", DeviceType.PHONE),
        "90:8D:6C" to VendorInfo("Apple", DeviceType.PHONE),
        "98:01:A7" to VendorInfo("Apple", DeviceType.LAPTOP),
        "A4:5E:60" to VendorInfo("Apple", DeviceType.LAPTOP),
        "AC:BC:32" to VendorInfo("Apple", DeviceType.LAPTOP),
        "B8:E8:56" to VendorInfo("Apple", DeviceType.LAPTOP),
        "C8:2A:14" to VendorInfo("Apple", DeviceType.LAPTOP),
        "D0:25:98" to VendorInfo("Apple", DeviceType.PHONE),
        "D8:BB:C1" to VendorInfo("Apple", DeviceType.PHONE),
        "DC:2B:2A" to VendorInfo("Apple", DeviceType.PHONE),
        "E0:AC:CB" to VendorInfo("Apple", DeviceType.PHONE),
        "F0:18:98" to VendorInfo("Apple", DeviceType.LAPTOP),
        "F0:99:B6" to VendorInfo("Apple", DeviceType.PHONE),
        "F4:5C:89" to VendorInfo("Apple", DeviceType.LAPTOP),
        "FC:25:3F" to VendorInfo("Apple", DeviceType.PHONE),

        // Huawei & Honor
        "00:1E:10" to VendorInfo("Huawei", DeviceType.PHONE),
        "00:25:9E" to VendorInfo("Huawei", DeviceType.PHONE),
        "04:BD:70" to VendorInfo("Huawei", DeviceType.PHONE),
        "08:19:A6" to VendorInfo("Huawei", DeviceType.PHONE),
        "10:47:80" to VendorInfo("Huawei", DeviceType.PHONE),
        "18:C5:8A" to VendorInfo("Huawei", DeviceType.PHONE),
        "20:A6:80" to VendorInfo("Huawei", DeviceType.PHONE),
        "28:31:52" to VendorInfo("Huawei", DeviceType.PHONE),
        "34:6B:D3" to VendorInfo("Huawei", DeviceType.PHONE),
        "48:46:FB" to VendorInfo("Huawei", DeviceType.PHONE),
        "54:89:98" to VendorInfo("Huawei", DeviceType.PHONE),
        "60:DE:44" to VendorInfo("Huawei", DeviceType.PHONE),
        "70:72:3C" to VendorInfo("Huawei", DeviceType.PHONE),
        "80:B6:86" to VendorInfo("Huawei", DeviceType.PHONE),
        "88:E3:AB" to VendorInfo("Huawei", DeviceType.PHONE),
        "9C:28:EF" to VendorInfo("Huawei", DeviceType.PHONE),
        "AC:E2:15" to VendorInfo("Huawei", DeviceType.PHONE),
        "BC:76:70" to VendorInfo("Huawei", DeviceType.PHONE),
        "C8:D1:5E" to VendorInfo("Huawei", DeviceType.PHONE),
        "D4:6A:A8" to VendorInfo("Huawei", DeviceType.PHONE),
        "E0:24:7F" to VendorInfo("Huawei", DeviceType.PHONE),
        "F4:55:9C" to VendorInfo("Huawei", DeviceType.PHONE),
        "2C:AB:00" to VendorInfo("Honor", DeviceType.PHONE),
        "4C:1F:CC" to VendorInfo("Honor", DeviceType.PHONE),
        "84:A8:E4" to VendorInfo("Honor", DeviceType.PHONE),
        "E8:65:D4" to VendorInfo("Honor", DeviceType.PHONE),

        // Xiaomi / Redmi / Poco
        "0C:1D:AF" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "14:F6:5A" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "20:82:C0" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "28:6C:07" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "34:80:B3" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "38:A4:ED" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "50:8F:4C" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "58:44:98" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "64:09:80" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "64:B4:73" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "74:23:44" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "78:02:F8" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "7C:1D:D9" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "8C:BE:BE" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "98:FA:E3" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "A4:77:33" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "B0:E2:35" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "C4:0B:CB" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "D4:97:0B" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "F0:B4:29" to VendorInfo("Xiaomi", DeviceType.PHONE),
        "F8:A4:5F" to VendorInfo("Xiaomi", DeviceType.PHONE),

        // Oppo / Realme / OnePlus / Vivo
        "1C:77:F6" to VendorInfo("Oppo", DeviceType.PHONE),
        "2C:5B:B8" to VendorInfo("Oppo", DeviceType.PHONE),
        "5C:51:88" to VendorInfo("Oppo", DeviceType.PHONE),
        "8C:0E:E3" to VendorInfo("Oppo", DeviceType.PHONE),
        "A4:3B:FA" to VendorInfo("Oppo", DeviceType.PHONE),
        "BC:3A:EA" to VendorInfo("Oppo", DeviceType.PHONE),
        "E8:BB:A8" to VendorInfo("Oppo", DeviceType.PHONE),
        "94:65:2D" to VendorInfo("OnePlus", DeviceType.PHONE),
        "AC:37:43" to VendorInfo("OnePlus", DeviceType.PHONE),
        "C0:EE:FB" to VendorInfo("OnePlus", DeviceType.PHONE),
        "18:59:36" to VendorInfo("Vivo", DeviceType.PHONE),
        "44:91:60" to VendorInfo("Vivo", DeviceType.PHONE),
        "98:E7:F5" to VendorInfo("Realme", DeviceType.PHONE),

        // Google / Pixel / Nest / Chromecast
        "3C:5A:B4" to VendorInfo("Google", DeviceType.PHONE),
        "54:60:09" to VendorInfo("Google", DeviceType.TV),
        "6C:AD:F8" to VendorInfo("Google", DeviceType.TV),
        "94:EB:2C" to VendorInfo("Google", DeviceType.PHONE),
        "D8:6C:63" to VendorInfo("Google", DeviceType.IOT),
        "F4:F5:D8" to VendorInfo("Google", DeviceType.IOT),
        "F4:F5:E8" to VendorInfo("Google", DeviceType.IOT),

        // Nokia / Motorola
        "00:1B:AF" to VendorInfo("Nokia", DeviceType.PHONE),
        "40:78:6A" to VendorInfo("Motorola", DeviceType.PHONE),
        "60:BE:B5" to VendorInfo("Motorola", DeviceType.PHONE),
        "90:68:C3" to VendorInfo("Motorola", DeviceType.PHONE),

        // Laptops / PCs: Intel, Dell, HP, Lenovo, Asus, Acer, Microsoft
        "00:1B:21" to VendorInfo("Intel", DeviceType.LAPTOP),
        "00:21:6A" to VendorInfo("Intel", DeviceType.LAPTOP),
        "34:02:86" to VendorInfo("Intel", DeviceType.LAPTOP),
        "48:51:B7" to VendorInfo("Intel", DeviceType.LAPTOP),
        "5C:51:4F" to VendorInfo("Intel", DeviceType.LAPTOP),
        "7C:7A:91" to VendorInfo("Intel", DeviceType.LAPTOP),
        "8C:8D:28" to VendorInfo("Intel", DeviceType.LAPTOP),
        "A4:4C:C8" to VendorInfo("Dell", DeviceType.LAPTOP),
        "00:14:22" to VendorInfo("Dell", DeviceType.LAPTOP),
        "18:03:73" to VendorInfo("Dell", DeviceType.LAPTOP),
        "B8:AC:6F" to VendorInfo("Dell", DeviceType.LAPTOP),
        "F8:B1:56" to VendorInfo("Dell", DeviceType.LAPTOP),
        "00:1A:4B" to VendorInfo("HP", DeviceType.LAPTOP),
        "3C:D9:2B" to VendorInfo("HP", DeviceType.LAPTOP),
        "6C:C2:17" to VendorInfo("HP", DeviceType.LAPTOP),
        "94:57:A5" to VendorInfo("HP", DeviceType.LAPTOP),
        "D0:BF:9C" to VendorInfo("HP", DeviceType.LAPTOP),
        "00:21:86" to VendorInfo("Lenovo", DeviceType.LAPTOP),
        "28:D2:44" to VendorInfo("Lenovo", DeviceType.LAPTOP),
        "54:EE:75" to VendorInfo("Lenovo", DeviceType.LAPTOP),
        "70:5A:0F" to VendorInfo("Lenovo", DeviceType.LAPTOP),
        "98:FA:9B" to VendorInfo("Lenovo", DeviceType.LAPTOP),
        "00:1F:C6" to VendorInfo("Asus", DeviceType.LAPTOP),
        "1C:87:2C" to VendorInfo("Asus", DeviceType.LAPTOP),
        "2C:FD:A1" to VendorInfo("Asus", DeviceType.LAPTOP),
        "AC:9E:17" to VendorInfo("Asus", DeviceType.LAPTOP),
        "00:16:D4" to VendorInfo("Acer", DeviceType.LAPTOP),
        "20:6A:8A" to VendorInfo("Acer", DeviceType.LAPTOP),
        "C0:18:85" to VendorInfo("Acer", DeviceType.LAPTOP),
        "00:50:F2" to VendorInfo("Microsoft", DeviceType.LAPTOP),
        "28:18:78" to VendorInfo("Microsoft", DeviceType.GAMING),
        "7C:1E:52" to VendorInfo("Microsoft", DeviceType.LAPTOP),
        "C8:3F:26" to VendorInfo("Xbox", DeviceType.GAMING),

        // Gaming: Sony / PlayStation / Nintendo
        "00:04:1F" to VendorInfo("PlayStation", DeviceType.GAMING),
        "00:13:15" to VendorInfo("PlayStation", DeviceType.GAMING),
        "00:1D:0D" to VendorInfo("PlayStation", DeviceType.GAMING),
        "00:24:8D" to VendorInfo("Sony", DeviceType.GAMING),
        "28:0D:FC" to VendorInfo("PlayStation", DeviceType.GAMING),
        "70:9E:29" to VendorInfo("PlayStation", DeviceType.GAMING),
        "A8:E3:EE" to VendorInfo("PlayStation", DeviceType.GAMING),
        "BC:60:A7" to VendorInfo("PlayStation", DeviceType.GAMING),
        "C8:63:F1" to VendorInfo("PlayStation", DeviceType.GAMING),
        "F8:46:1C" to VendorInfo("PlayStation", DeviceType.GAMING),
        "00:1B:EA" to VendorInfo("Nintendo", DeviceType.GAMING),
        "34:AF:2C" to VendorInfo("Nintendo", DeviceType.GAMING),
        "58:BD:A3" to VendorInfo("Nintendo", DeviceType.GAMING),
        "7C:BB:8A" to VendorInfo("Nintendo", DeviceType.GAMING),
        "98:B6:E9" to VendorInfo("Nintendo", DeviceType.GAMING),

        // TVs: LG, Hisense, TCL, Roku, Amazon FireTV/Echo
        "00:1C:62" to VendorInfo("LG TV", DeviceType.TV),
        "00:E0:91" to VendorInfo("LG TV", DeviceType.TV),
        "10:68:3F" to VendorInfo("LG", DeviceType.TV),
        "20:3D:BD" to VendorInfo("LG TV", DeviceType.TV),
        "3C:BD:D8" to VendorInfo("LG TV", DeviceType.TV),
        "58:A2:B5" to VendorInfo("LG TV", DeviceType.TV),
        "64:99:5D" to VendorInfo("LG TV", DeviceType.TV),
        "78:5D:C8" to VendorInfo("LG TV", DeviceType.TV),
        "A8:23:FE" to VendorInfo("LG TV", DeviceType.TV),
        "C4:36:6C" to VendorInfo("LG TV", DeviceType.TV),
        "00:1A:6B" to VendorInfo("Hisense TV", DeviceType.TV),
        "2C:26:17" to VendorInfo("Hisense TV", DeviceType.TV),
        "38:78:62" to VendorInfo("TCL TV", DeviceType.TV),
        "68:9E:19" to VendorInfo("TCL TV", DeviceType.TV),
        "B8:3E:59" to VendorInfo("Roku", DeviceType.TV),
        "DC:3A:5E" to VendorInfo("Roku", DeviceType.TV),
        "0C:47:C9" to VendorInfo("Amazon", DeviceType.IOT),
        "44:65:0D" to VendorInfo("Amazon", DeviceType.IOT),
        "74:C2:46" to VendorInfo("Amazon", DeviceType.TV),
        "FC:65:DE" to VendorInfo("Amazon", DeviceType.IOT),

        // Cameras & Smart Home IoT: Hikvision / EZVIZ, Espressif, Tuya, Shelly, Sonoff
        "C0:E7:BF" to VendorInfo("EZVIZ", DeviceType.IOT),
        "44:19:B6" to VendorInfo("Hikvision", DeviceType.IOT),
        "4C:BD:8F" to VendorInfo("Hikvision", DeviceType.IOT),
        "54:C4:15" to VendorInfo("Hikvision", DeviceType.IOT),
        "80:7C:62" to VendorInfo("Hikvision", DeviceType.IOT),
        "A4:14:37" to VendorInfo("Hikvision", DeviceType.IOT),
        "BC:AD:28" to VendorInfo("Hikvision", DeviceType.IOT),
        "C0:56:E3" to VendorInfo("Hikvision", DeviceType.IOT),
        "E0:50:8B" to VendorInfo("Dahua", DeviceType.IOT),
        "18:FE:34" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "24:0A:C4" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "24:6F:28" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "30:AE:A4" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "3C:71:BF" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "5C:CF:7F" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "84:CC:A8" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "A4:CF:12" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "BC:DD:C2" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "CC:50:E3" to VendorInfo("Espressif IoT", DeviceType.IOT),
        "D8:F1:5B" to VendorInfo("Tuya Smart", DeviceType.IOT),
        "50:8A:06" to VendorInfo("Tuya Smart", DeviceType.IOT),
        "10:D5:61" to VendorInfo("Tuya Smart", DeviceType.IOT),
        "E8:DB:84" to VendorInfo("Shelly", DeviceType.IOT),
        "80:64:6F" to VendorInfo("Shelly", DeviceType.IOT),
        "DC:4F:22" to VendorInfo("Sonoff", DeviceType.IOT),

        // Networking: TP-Link, Ubiquiti, MikroTik, D-Link, Netgear
        "00:5F:67" to VendorInfo("TP-Link", DeviceType.IOT),
        "14:CC:20" to VendorInfo("TP-Link", DeviceType.IOT),
        "18:A6:F7" to VendorInfo("TP-Link", DeviceType.IOT),
        "30:B5:C2" to VendorInfo("TP-Link", DeviceType.IOT),
        "50:C7:BF" to VendorInfo("TP-Link", DeviceType.IOT),
        "60:E3:27" to VendorInfo("TP-Link", DeviceType.IOT),
        "98:DA:C4" to VendorInfo("TP-Link", DeviceType.IOT),
        "B0:BE:76" to VendorInfo("TP-Link", DeviceType.IOT),
        "C0:25:E9" to VendorInfo("TP-Link", DeviceType.IOT),
        "E8:94:F6" to VendorInfo("TP-Link", DeviceType.IOT),
        "F4:F2:6D" to VendorInfo("TP-Link", DeviceType.IOT),
        "00:15:6D" to VendorInfo("Ubiquiti", DeviceType.IOT),
        "18:E8:29" to VendorInfo("Ubiquiti", DeviceType.IOT),
        "24:A4:3C" to VendorInfo("Ubiquiti", DeviceType.IOT),
        "78:8A:20" to VendorInfo("Ubiquiti", DeviceType.IOT),
        "F0:9F:C2" to VendorInfo("Ubiquiti", DeviceType.IOT),
        "00:0C:42" to VendorInfo("MikroTik", DeviceType.IOT),
        "48:8F:5A" to VendorInfo("MikroTik", DeviceType.IOT),
        "4C:5E:0C" to VendorInfo("MikroTik", DeviceType.IOT),
        "64:D1:54" to VendorInfo("MikroTik", DeviceType.IOT),
        "74:4D:28" to VendorInfo("MikroTik", DeviceType.IOT),
        "B8:69:F4" to VendorInfo("MikroTik", DeviceType.IOT),
        "CC:2D:E0" to VendorInfo("MikroTik", DeviceType.IOT),
        "D4:01:C3" to VendorInfo("MikroTik", DeviceType.IOT),
        "E4:8D:8C" to VendorInfo("MikroTik", DeviceType.IOT),
        "00:17:9A" to VendorInfo("D-Link", DeviceType.IOT),
        "1C:7E:E5" to VendorInfo("D-Link", DeviceType.IOT),
        "28:10:7B" to VendorInfo("D-Link", DeviceType.IOT),
        "00:14:6C" to VendorInfo("Netgear", DeviceType.IOT),
        "20:4E:7F" to VendorInfo("Netgear", DeviceType.IOT),
        "A0:04:60" to VendorInfo("Netgear", DeviceType.IOT),

        // Printers: Canon, Epson, Brother
        "00:1E:8F" to VendorInfo("Canon Printer", DeviceType.IOT),
        "18:0C:AC" to VendorInfo("Canon Printer", DeviceType.IOT),
        "00:26:AB" to VendorInfo("Epson Printer", DeviceType.IOT),
        "44:D2:44" to VendorInfo("Epson Printer", DeviceType.IOT),
        "00:1B:A9" to VendorInfo("Brother Printer", DeviceType.IOT),
        "30:05:5C" to VendorInfo("Brother Printer", DeviceType.IOT)
    )

    fun normalizeMac(mac: String?): String {
        val cleaned = mac.orEmpty().trim().uppercase(Locale.US).replace("-", ":")
        return cleaned
    }

    fun isRandomizedMac(mac: String?): Boolean {
        val norm = normalizeMac(mac)
        val firstHex = norm.substringBefore(":").take(2)
        val firstByte = firstHex.toIntOrNull(16) ?: return false
        // Locally Administered Bit (0x02) set AND Unicast Bit (0x01) clear
        return (firstByte and 0x02) != 0 && (firstByte and 0x01) == 0
    }

    fun lookupVendor(mac: String?): VendorInfo? {
        val norm = normalizeMac(mac)
        if (norm.length < 8) return null
        val prefix = norm.substring(0, 8)
        return OUI_MAP[prefix]
    }

    fun isGenericHostName(hostName: String?): Boolean {
        val s = hostName?.trim().orEmpty()
        if (s.isEmpty()) return true
        val lower = s.lowercase(Locale.US)
        if (lower == "localhost" || lower == "unknown" || lower == "*" || lower == "none" || lower == "android" || lower == "dhcp") {
            return true
        }
        return MAC_LIKE_REGEX.matches(s)
    }

    fun parseClassIdHint(classId: String?): Pair<String, DeviceType?> {
        val raw = classId?.trim().orEmpty()
        if (raw.isEmpty()) return "" to null
        val lower = raw.lowercase(Locale.US)
        return when {
            lower.startsWith("android-dhcp") -> "Android" to DeviceType.PHONE
            lower.contains("msft 5.0") || lower.contains("msft") -> "Windows" to DeviceType.LAPTOP
            lower.contains("iphone") || lower.contains("ipad") -> "iOS" to DeviceType.PHONE
            lower.contains("macos") || lower.contains("darwin") -> "macOS" to DeviceType.LAPTOP
            lower.contains("playstation") || lower.contains("ps5") || lower.contains("ps4") -> "PlayStation" to DeviceType.GAMING
            lower.contains("xbox") -> "Xbox" to DeviceType.GAMING
            lower.contains("udhcp") || lower.contains("espressif") -> "IoT" to DeviceType.IOT
            lower.contains("dhcpcd") -> "Linux" to null
            else -> "" to null
        }
    }

    fun classifyVendor(rawVendor: String?): VendorInfo? {
        val raw = rawVendor?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase(Locale.US)
        return when {
            lower.contains("apple") -> VendorInfo("Apple", DeviceType.PHONE)
            lower.contains("samsung") -> VendorInfo("Samsung", DeviceType.PHONE)
            lower.contains("xiaomi") || lower.contains("redmi") || lower.contains("poco") -> VendorInfo("Xiaomi", DeviceType.PHONE)
            lower.contains("realme") -> VendorInfo("Realme", DeviceType.PHONE)
            lower.contains("vivo") -> VendorInfo("Vivo", DeviceType.PHONE)
            lower.contains("oppo") || lower.contains("guangdong oppo") -> VendorInfo("OPPO", DeviceType.PHONE)
            lower.contains("oneplus") -> VendorInfo("OnePlus", DeviceType.PHONE)
            lower.contains("honor") -> VendorInfo("Honor", DeviceType.PHONE)
            lower.contains("huawei") -> VendorInfo("Huawei", DeviceType.PHONE)
            lower.contains("tecno") || lower.contains("transsion") -> VendorInfo("Tecno", DeviceType.PHONE)
            lower.contains("infinix") -> VendorInfo("Infinix", DeviceType.PHONE)
            lower.contains("motorola") -> VendorInfo("Motorola", DeviceType.PHONE)
            lower.contains("nokia") || lower.contains("hmd global") -> VendorInfo("Nokia", DeviceType.PHONE)
            lower.contains("google") -> VendorInfo("Google", DeviceType.PHONE)
            lower.contains("sony interactive") || lower.contains("playstation") -> VendorInfo("PlayStation", DeviceType.GAMING)
            lower.contains("nintendo") -> VendorInfo("Nintendo", DeviceType.GAMING)
            lower.contains("xbox") -> VendorInfo("Xbox", DeviceType.GAMING)
            lower.contains("sony") -> VendorInfo("Sony", DeviceType.TV)
            lower.contains("lg electronics") || lower == "lg" || lower.startsWith("lg ") -> VendorInfo("LG", DeviceType.TV)
            lower.contains("hisense") -> VendorInfo("Hisense TV", DeviceType.TV)
            lower.contains("tcl") -> VendorInfo("TCL TV", DeviceType.TV)
            lower.contains("roku") -> VendorInfo("Roku", DeviceType.TV)
            lower.contains("amazon") -> VendorInfo("Amazon", DeviceType.IOT)
            lower.contains("espressif") -> VendorInfo("Espressif", DeviceType.IOT)
            lower.contains("tuya") -> VendorInfo("Tuya", DeviceType.IOT)
            lower.contains("shelly") || lower.contains("allterco") -> VendorInfo("Shelly", DeviceType.IOT)
            lower.contains("sonoff") || lower.contains("itead") -> VendorInfo("Sonoff", DeviceType.IOT)
            lower.contains("hikvision") || lower.contains("hangzhou hikvision") -> VendorInfo("Hikvision", DeviceType.IOT)
            lower.contains("dahua") -> VendorInfo("Dahua", DeviceType.IOT)
            lower.contains("ezviz") -> VendorInfo("EZVIZ", DeviceType.IOT)
            lower.contains("reolink") -> VendorInfo("Reolink", DeviceType.IOT)
            lower.contains("tp-link") || lower.contains("tplink") -> VendorInfo("TP-Link", DeviceType.IOT)
            lower.contains("ubiquiti") -> VendorInfo("Ubiquiti", DeviceType.IOT)
            lower.contains("mikrotik") || lower.contains("routerboard") -> VendorInfo("MikroTik", DeviceType.IOT)
            lower.contains("d-link") || lower.contains("dlink") -> VendorInfo("D-Link", DeviceType.IOT)
            lower.contains("netgear") -> VendorInfo("Netgear", DeviceType.IOT)
            lower.contains("tenda") -> VendorInfo("Tenda", DeviceType.IOT)
            lower.contains("mercusys") -> VendorInfo("Mercusys", DeviceType.IOT)
            lower.contains("ring ") || lower == "ring" -> VendorInfo("Ring", DeviceType.IOT)
            lower.contains("philips") || lower.contains("signify") -> VendorInfo("Philips Hue", DeviceType.IOT)
            lower.contains("raspberry pi") -> VendorInfo("Raspberry Pi", DeviceType.IOT)
            lower.contains("canon") -> VendorInfo("Canon Printer", DeviceType.IOT)
            lower.contains("epson") || lower.contains("seiko epson") -> VendorInfo("Epson Printer", DeviceType.IOT)
            lower.contains("brother") -> VendorInfo("Brother Printer", DeviceType.IOT)
            lower.contains("intel") -> VendorInfo("Intel", DeviceType.LAPTOP)
            lower.contains("dell") -> VendorInfo("Dell", DeviceType.LAPTOP)
            lower.contains("hewlett") || lower == "hp" || lower.startsWith("hp ") -> VendorInfo("HP", DeviceType.LAPTOP)
            lower.contains("lenovo") -> VendorInfo("Lenovo", DeviceType.LAPTOP)
            lower.contains("asustek") || lower.contains("asus") -> VendorInfo("ASUS", DeviceType.LAPTOP)
            lower.contains("acer") -> VendorInfo("Acer", DeviceType.LAPTOP)
            lower.contains("microsoft") -> VendorInfo("Microsoft", DeviceType.LAPTOP)
            lower.contains("realtek") -> VendorInfo("Realtek", DeviceType.LAPTOP)
            lower.contains("mediatek") -> VendorInfo("MediaTek", DeviceType.PHONE)
            lower.contains("hon hai") || lower.contains("foxconn") -> VendorInfo("Foxconn", DeviceType.LAPTOP)
            lower.contains("azurewave") -> VendorInfo("AzureWave", DeviceType.LAPTOP)
            lower.contains("liteon") || lower.contains("lite-on") -> VendorInfo("Lite-On", DeviceType.LAPTOP)
            else -> {
                val cleaned = raw
                    .replace(Regex("""(?i),?\s*(co\.?\s*,?\s*ltd\.?|inc\.?|corp\.?|corporation|limited|llc|gmbh|s\.a\.|technologies|technology|electronics|communications)\b.*"""), "")
                    .trim()
                    .take(28)
                    .ifBlank { raw.take(28) }
                VendorInfo(cleaned, DeviceType.OTHER)
            }
        }
    }

    private fun buildNeighborHint(neighbor: NeighborEntry?): String {
        if (neighbor == null) return ""
        val id = neighbor.identity.trim()
        val plat = neighbor.platform.trim()
        val board = neighbor.board.trim()
        return when {
            plat.isNotBlank() && id.isNotBlank() && !id.contains(plat, ignoreCase = true) -> "$plat $id"
            id.isNotBlank() -> id
            plat.isNotBlank() && board.isNotBlank() -> "$plat $board"
            plat.isNotBlank() -> plat
            board.isNotBlank() -> board
            else -> ""
        }
    }

    private fun buildRecommendation(
        vendor: VendorInfo?,
        osHint: String,
        resolvedType: DeviceType,
        randomized: Boolean,
        hasRealHost: Boolean,
        neighborHint: String,
        exactModel: String = "",
        discoverySource: String = ""
    ): Triple<String?, String?, String?> {
        if (exactModel.isNotBlank()) {
            return Triple(exactModel, exactModel, discoverySource.ifBlank { "Model" })
        }
        if (neighborHint.isNotBlank()) {
            return Triple(neighborHint, neighborHint, "Neighbor")
        }
        if (vendor != null) {
            val v = vendor.vendorName
            val (ar, en) = when (resolvedType) {
                DeviceType.PHONE -> "موبايل $v" to "$v Phone"
                DeviceType.TABLET -> "تابلت $v" to "$v Tablet"
                DeviceType.LAPTOP -> "لابتوب $v" to "$v Laptop"
                DeviceType.TV -> "تلفزيون $v" to "$v TV"
                DeviceType.GAMING -> "جهاز ألعاب $v" to "$v Gaming"
                DeviceType.IOT -> "جهاز ذكي $v" to "$v Smart IoT"
                DeviceType.OTHER -> "جهاز $v" to "$v Device"
            }
            return Triple(ar, en, "OUI")
        }
        if (randomized) {
            return when (osHint) {
                "Android" -> Triple(
                    "موبايل أندرويد (Private Wi-Fi)",
                    "Android Phone (Private Wi-Fi)",
                    "DHCP + Private Wi-Fi"
                )
                "Windows" -> Triple(
                    "كمبيوتر ويندوز",
                    "Windows PC",
                    "DHCP + Private Wi-Fi"
                )
                "iOS" -> Triple(
                    "آيفون / آيباد (Private Wi-Fi)",
                    "iPhone / iPad (Private Wi-Fi)",
                    "DHCP + Private Wi-Fi"
                )
                "macOS" -> Triple(
                    "ماك بوك / ماك",
                    "MacBook / Mac",
                    "DHCP + Private Wi-Fi"
                )
                else -> if (!hasRealHost) {
                    Triple(
                        "آيفون / جهاز أبل غالباً",
                        "Likely iPhone / Apple",
                        "Private Wi-Fi Heuristic"
                    )
                } else {
                    Triple(null, null, null)
                }
            }
        }
        return when (osHint) {
            "Android" -> Triple("موبايل أندرويد", "Android Phone", "DHCP class-id")
            "Windows" -> Triple("كمبيوتر ويندوز", "Windows PC", "DHCP class-id")
            "iOS" -> Triple("آيفون / آيباد", "iPhone / iPad", "DHCP class-id")
            "macOS" -> Triple("ماك بوك / ماك", "MacBook / Mac", "DHCP class-id")
            "PlayStation" -> Triple("بلايستيشن", "PlayStation", "DHCP class-id")
            "Xbox" -> Triple("إكس بوكس", "Xbox", "DHCP class-id")
            "IoT" -> Triple("جهاز ذكي IoT", "Smart IoT Device", "DHCP class-id")
            else -> Triple(null, null, null)
        }
    }

    fun identify(
        mac: String?,
        hostName: String?,
        classId: String?,
        nickname: String?,
        savedType: DeviceType? = null,
        ip: String = "",
        onlineVendorName: String? = null,
        neighbor: NeighborEntry? = null,
        knownExactModel: String? = null,
        knownDiscoverySource: String? = null
    ): DeviceIdentity {
        val normMac = normalizeMac(mac)
        val randomized = isRandomizedMac(normMac)
        val offlineVendor = if (randomized) null else lookupVendor(normMac)
        val onlineVendor = if (randomized || offlineVendor != null) null else classifyVendor(onlineVendorName)
        val (osHint, classType) = parseClassIdHint(classId)
        val neighborHint = buildNeighborHint(neighbor)

        val cleanNick = nickname?.trim().orEmpty()
        val cleanHost = hostName?.trim().orEmpty()
        val hasRealHost = !isGenericHostName(cleanHost)

        // Decode exact model from DHCP hostname / neighbor / known persistent store
        val hostModelMatch = DeviceModelCatalog.decodeAny(cleanHost)
            ?: DeviceModelCatalog.decodeAny(neighborHint)
        val cleanKnownModel = knownExactModel?.trim().orEmpty()
        val resolvedExactModel = when {
            cleanKnownModel.isNotBlank() -> cleanKnownModel
            hostModelMatch != null && hostModelMatch.isExactModel -> hostModelMatch.marketingName
            else -> ""
        }
        val resolvedDiscoverySource = when {
            cleanKnownModel.isNotBlank() -> knownDiscoverySource?.trim().orEmpty().ifBlank { "Saved" }
            hostModelMatch != null && hostModelMatch.isExactModel -> "DHCP Model"
            offlineVendor != null || onlineVendor != null -> "OUI"
            else -> ""
        }

        val modelVendor = hostModelMatch?.vendor?.takeIf { it.isNotBlank() }?.let { classifyVendor(it) }
        val vendor = offlineVendor ?: onlineVendor ?: modelVendor

        val resolvedName = when {
            cleanNick.isNotBlank() -> cleanNick
            resolvedExactModel.isNotBlank() -> resolvedExactModel
            hasRealHost -> cleanHost
            neighborHint.isNotBlank() -> neighborHint
            vendor != null && osHint.isNotBlank() -> "${vendor.vendorName} ($osHint)"
            vendor != null -> "${vendor.vendorName} Device"
            randomized && osHint.isNotBlank() -> "$osHint (Private Wi-Fi)"
            randomized -> "Private Wi-Fi Mobile"
            osHint.isNotBlank() -> "$osHint Device"
            ip.isNotBlank() -> "Device ($ip)"
            else -> "Unknown Device"
        }

        val hostGuessed = DeviceType.guessFromName("$cleanNick $cleanHost $resolvedExactModel $neighborHint")
        val neighborType = if (neighborHint.isNotBlank() &&
            (neighbor?.platform.orEmpty().contains("mikrotik", ignoreCase = true) ||
                neighbor?.platform.orEmpty().contains("ubiquiti", ignoreCase = true) ||
                neighbor?.platform.orEmpty().contains("cisco", ignoreCase = true))
        ) DeviceType.IOT else null

        val resolvedType = savedType
            ?: hostModelMatch?.deviceType?.takeIf { it != DeviceType.OTHER }
            ?: (if (hostGuessed != DeviceType.OTHER) hostGuessed else null)
            ?: classType
            ?: neighborType
            ?: vendor?.defaultType
            ?: (if (randomized) DeviceType.PHONE else DeviceType.OTHER)

        val (recAr, recEn, recReason) = buildRecommendation(
            vendor = vendor,
            osHint = osHint,
            resolvedType = resolvedType,
            randomized = randomized,
            hasRealHost = hasRealHost,
            neighborHint = neighborHint,
            exactModel = resolvedExactModel,
            discoverySource = resolvedDiscoverySource
        )

        return DeviceIdentity(
            displayName = resolvedName,
            vendorName = vendor?.vendorName.orEmpty(),
            osHint = osHint,
            deviceType = resolvedType,
            isRandomizedMac = randomized,
            recommendedNameAr = recAr,
            recommendedNameEn = recEn,
            recommendationReason = recReason,
            neighborHint = neighborHint,
            exactModel = resolvedExactModel,
            discoverySource = resolvedDiscoverySource
        )
    }

    fun localizedFallbackName(identity: DeviceIdentity, lang: AppLanguage): String {
        if (identity.isRandomizedMac && identity.displayName == "Private Wi-Fi Mobile") {
            return if (lang == AppLanguage.AR) "موبايل بـ MAC عشوائي (Private Wi-Fi)" else "Mobile (Private Wi-Fi)"
        }
        return identity.displayName
    }
}
