package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.DeviceType
import java.util.Locale

data class ModelMatch(
    val marketingName: String,
    val vendor: String,
    val deviceType: DeviceType,
    val isExactModel: Boolean
)

/**
 * Comprehensive offline device model-code decoder and smart hostname parser.
 * Decodes Apple hardware identifiers (e.g. iPhone17,2 -> iPhone 16 Pro Max),
 * Samsung SM-* codes (e.g. SM-A566B -> Samsung Galaxy A56 5G, SM-X810 -> Samsung Galaxy Tab S9+),
 * Xiaomi/Redmi/POCO, OPPO, Realme, Vivo, Huawei, Google Pixel, Smart TVs, consoles, IoT, and friendly hostnames.
 */
object DeviceModelCatalog {

    // Apple Hardware Identifiers (from mDNS _device-info._tcp model=, AirPlay, Companion Link)
    private val APPLE_MODELS: Map<String, Pair<String, DeviceType>> = mapOf(
        // iPhone 17 series (2025/2026)
        "IPHONE18,1" to ("iPhone 17 Pro" to DeviceType.PHONE),
        "IPHONE18,2" to ("iPhone 17 Pro Max" to DeviceType.PHONE),
        "IPHONE18,3" to ("iPhone 17" to DeviceType.PHONE),
        "IPHONE18,4" to ("iPhone 17 Air" to DeviceType.PHONE),
        // iPhone 16 series
        "IPHONE17,1" to ("iPhone 16 Pro" to DeviceType.PHONE),
        "IPHONE17,2" to ("iPhone 16 Pro Max" to DeviceType.PHONE),
        "IPHONE17,3" to ("iPhone 16" to DeviceType.PHONE),
        "IPHONE17,4" to ("iPhone 16 Plus" to DeviceType.PHONE),
        "IPHONE17,5" to ("iPhone 16e" to DeviceType.PHONE),
        // iPhone 15 series
        "IPHONE16,1" to ("iPhone 15 Pro" to DeviceType.PHONE),
        "IPHONE16,2" to ("iPhone 15 Pro Max" to DeviceType.PHONE),
        "IPHONE15,4" to ("iPhone 15" to DeviceType.PHONE),
        "IPHONE15,5" to ("iPhone 15 Plus" to DeviceType.PHONE),
        // iPhone 14 series
        "IPHONE15,2" to ("iPhone 14 Pro" to DeviceType.PHONE),
        "IPHONE15,3" to ("iPhone 14 Pro Max" to DeviceType.PHONE),
        "IPHONE14,7" to ("iPhone 14" to DeviceType.PHONE),
        "IPHONE14,8" to ("iPhone 14 Plus" to DeviceType.PHONE),
        // iPhone 13 & SE 3rd gen
        "IPHONE14,2" to ("iPhone 13 Pro" to DeviceType.PHONE),
        "IPHONE14,3" to ("iPhone 13 Pro Max" to DeviceType.PHONE),
        "IPHONE14,4" to ("iPhone 13 mini" to DeviceType.PHONE),
        "IPHONE14,5" to ("iPhone 13" to DeviceType.PHONE),
        "IPHONE14,6" to ("iPhone SE (3rd gen)" to DeviceType.PHONE),
        // iPhone 12 series
        "IPHONE13,1" to ("iPhone 12 mini" to DeviceType.PHONE),
        "IPHONE13,2" to ("iPhone 12" to DeviceType.PHONE),
        "IPHONE13,3" to ("iPhone 12 Pro" to DeviceType.PHONE),
        "IPHONE13,4" to ("iPhone 12 Pro Max" to DeviceType.PHONE),
        // iPhone 11 & SE 2nd gen
        "IPHONE12,1" to ("iPhone 11" to DeviceType.PHONE),
        "IPHONE12,3" to ("iPhone 11 Pro" to DeviceType.PHONE),
        "IPHONE12,5" to ("iPhone 11 Pro Max" to DeviceType.PHONE),
        "IPHONE12,8" to ("iPhone SE (2nd gen)" to DeviceType.PHONE),
        // iPads (M4 / Air / Pro / mini / Standard)
        "IPAD16,1" to ("iPad mini (A17 Pro)" to DeviceType.TABLET),
        "IPAD16,2" to ("iPad mini (A17 Pro)" to DeviceType.TABLET),
        "IPAD16,3" to ("iPad Pro 11\" (M4)" to DeviceType.TABLET),
        "IPAD16,4" to ("iPad Pro 11\" (M4)" to DeviceType.TABLET),
        "IPAD16,5" to ("iPad Pro 13\" (M4)" to DeviceType.TABLET),
        "IPAD16,6" to ("iPad Pro 13\" (M4)" to DeviceType.TABLET),
        "IPAD14,8" to ("iPad Air 11\" (M2)" to DeviceType.TABLET),
        "IPAD14,9" to ("iPad Air 11\" (M2)" to DeviceType.TABLET),
        "IPAD14,10" to ("iPad Air 13\" (M2)" to DeviceType.TABLET),
        "IPAD14,11" to ("iPad Air 13\" (M2)" to DeviceType.TABLET),
        "IPAD14,3" to ("iPad Pro 11\" (M2)" to DeviceType.TABLET),
        "IPAD14,4" to ("iPad Pro 11\" (M2)" to DeviceType.TABLET),
        "IPAD14,5" to ("iPad Pro 12.9\" (M2)" to DeviceType.TABLET),
        "IPAD14,6" to ("iPad Pro 12.9\" (M2)" to DeviceType.TABLET),
        "IPAD14,1" to ("iPad mini (6th gen)" to DeviceType.TABLET),
        "IPAD14,2" to ("iPad mini (6th gen)" to DeviceType.TABLET),
        "IPAD13,18" to ("iPad (10th gen)" to DeviceType.TABLET),
        "IPAD13,19" to ("iPad (10th gen)" to DeviceType.TABLET),
        "IPAD13,16" to ("iPad Air (5th gen)" to DeviceType.TABLET),
        "IPAD13,17" to ("iPad Air (5th gen)" to DeviceType.TABLET),
        "IPAD13,4" to ("iPad Pro 11\" (M1)" to DeviceType.TABLET),
        "IPAD13,5" to ("iPad Pro 11\" (M1)" to DeviceType.TABLET),
        "IPAD13,8" to ("iPad Pro 12.9\" (M1)" to DeviceType.TABLET),
        "IPAD13,9" to ("iPad Pro 12.9\" (M1)" to DeviceType.TABLET),
        "IPAD13,1" to ("iPad Air (4th gen)" to DeviceType.TABLET),
        "IPAD13,2" to ("iPad Air (4th gen)" to DeviceType.TABLET),
        "IPAD12,1" to ("iPad (9th gen)" to DeviceType.TABLET),
        "IPAD12,2" to ("iPad (9th gen)" to DeviceType.TABLET),
        // Apple Silicon Macs
        "MAC16,1" to ("MacBook Pro 14\" (M4)" to DeviceType.LAPTOP),
        "MAC16,5" to ("MacBook Pro 16\" (M4 Pro/Max)" to DeviceType.LAPTOP),
        "MAC16,6" to ("MacBook Pro 14\" (M4 Pro/Max)" to DeviceType.LAPTOP),
        "MAC16,7" to ("MacBook Pro 16\" (M4 Pro/Max)" to DeviceType.LAPTOP),
        "MAC16,8" to ("MacBook Pro 14\" (M4 Pro/Max)" to DeviceType.LAPTOP),
        "MAC16,10" to ("Mac mini (M4)" to DeviceType.LAPTOP),
        "MAC16,11" to ("Mac mini (M4 Pro)" to DeviceType.LAPTOP),
        "MAC15,3" to ("MacBook Pro 14\" (M3)" to DeviceType.LAPTOP),
        "MAC15,6" to ("MacBook Pro 14\" (M3 Pro)" to DeviceType.LAPTOP),
        "MAC15,7" to ("MacBook Pro 16\" (M3 Pro)" to DeviceType.LAPTOP),
        "MAC15,8" to ("MacBook Pro 14\" (M3 Max)" to DeviceType.LAPTOP),
        "MAC15,9" to ("MacBook Pro 16\" (M3 Max)" to DeviceType.LAPTOP),
        "MAC15,12" to ("MacBook Air 13\" (M3)" to DeviceType.LAPTOP),
        "MAC15,13" to ("MacBook Air 15\" (M3)" to DeviceType.LAPTOP),
        "MAC14,2" to ("MacBook Air 13\" (M2)" to DeviceType.LAPTOP),
        "MAC14,5" to ("MacBook Pro 14\" (M2 Max)" to DeviceType.LAPTOP),
        "MAC14,6" to ("MacBook Pro 16\" (M2 Max)" to DeviceType.LAPTOP),
        "MAC14,7" to ("MacBook Pro 13\" (M2)" to DeviceType.LAPTOP),
        "MAC14,9" to ("MacBook Pro 14\" (M2 Pro)" to DeviceType.LAPTOP),
        "MAC14,10" to ("MacBook Pro 16\" (M2 Pro)" to DeviceType.LAPTOP),
        "MAC14,15" to ("MacBook Air 15\" (M2)" to DeviceType.LAPTOP),
        // Apple TV & HomePod
        "APPLETV14,1" to ("Apple TV 4K (3rd gen)" to DeviceType.TV),
        "APPLETV11,1" to ("Apple TV 4K (2nd gen)" to DeviceType.TV),
        "APPLETV6,2" to ("Apple TV 4K" to DeviceType.TV),
        "APPLETV5,3" to ("Apple TV HD" to DeviceType.TV),
        "AUDIOACCESSORY6,1" to ("HomePod (2nd gen)" to DeviceType.IOT),
        "AUDIOACCESSORY5,1" to ("HomePod mini" to DeviceType.IOT),
        "AUDIOACCESSORY1,1" to ("HomePod" to DeviceType.IOT)
    )

    // Samsung SM-* base codes (6-7 chars before region suffix like B/E/U/W/N/F/DS)
    private val SAMSUNG_MODELS: Map<String, Pair<String, DeviceType>> = mapOf(
        // Galaxy A Series
        "SM-A566" to ("Samsung Galaxy A56 5G" to DeviceType.PHONE),
        "SM-A556" to ("Samsung Galaxy A55 5G" to DeviceType.PHONE),
        "SM-A546" to ("Samsung Galaxy A54 5G" to DeviceType.PHONE),
        "SM-A536" to ("Samsung Galaxy A53 5G" to DeviceType.PHONE),
        "SM-A528" to ("Samsung Galaxy A52s 5G" to DeviceType.PHONE),
        "SM-A525" to ("Samsung Galaxy A52" to DeviceType.PHONE),
        "SM-A736" to ("Samsung Galaxy A73 5G" to DeviceType.PHONE),
        "SM-A366" to ("Samsung Galaxy A36 5G" to DeviceType.PHONE),
        "SM-A356" to ("Samsung Galaxy A35 5G" to DeviceType.PHONE),
        "SM-A346" to ("Samsung Galaxy A34 5G" to DeviceType.PHONE),
        "SM-A336" to ("Samsung Galaxy A33 5G" to DeviceType.PHONE),
        "SM-A266" to ("Samsung Galaxy A26 5G" to DeviceType.PHONE),
        "SM-A256" to ("Samsung Galaxy A25 5G" to DeviceType.PHONE),
        "SM-A245" to ("Samsung Galaxy A24" to DeviceType.PHONE),
        "SM-A235" to ("Samsung Galaxy A23" to DeviceType.PHONE),
        "SM-A236" to ("Samsung Galaxy A23 5G" to DeviceType.PHONE),
        "SM-A166" to ("Samsung Galaxy A16 5G" to DeviceType.PHONE),
        "SM-A165" to ("Samsung Galaxy A16" to DeviceType.PHONE),
        "SM-A156" to ("Samsung Galaxy A15 5G" to DeviceType.PHONE),
        "SM-A155" to ("Samsung Galaxy A15" to DeviceType.PHONE),
        "SM-A145" to ("Samsung Galaxy A14" to DeviceType.PHONE),
        "SM-A146" to ("Samsung Galaxy A14 5G" to DeviceType.PHONE),
        "SM-A065" to ("Samsung Galaxy A06" to DeviceType.PHONE),
        "SM-A057" to ("Samsung Galaxy A05s" to DeviceType.PHONE),
        "SM-A055" to ("Samsung Galaxy A05" to DeviceType.PHONE),
        "SM-A047" to ("Samsung Galaxy A04s" to DeviceType.PHONE),
        "SM-A045" to ("Samsung Galaxy A04" to DeviceType.PHONE),
        // Galaxy M Series (very popular in Egypt/MENA)
        "SM-M556" to ("Samsung Galaxy M55 5G" to DeviceType.PHONE),
        "SM-M546" to ("Samsung Galaxy M54 5G" to DeviceType.PHONE),
        "SM-M356" to ("Samsung Galaxy M35 5G" to DeviceType.PHONE),
        "SM-M346" to ("Samsung Galaxy M34 5G" to DeviceType.PHONE),
        "SM-M336" to ("Samsung Galaxy M33 5G" to DeviceType.PHONE),
        "SM-M156" to ("Samsung Galaxy M15 5G" to DeviceType.PHONE),
        // Galaxy S Series
        "SM-S938" to ("Samsung Galaxy S25 Ultra" to DeviceType.PHONE),
        "SM-S936" to ("Samsung Galaxy S25+" to DeviceType.PHONE),
        "SM-S931" to ("Samsung Galaxy S25" to DeviceType.PHONE),
        "SM-S928" to ("Samsung Galaxy S24 Ultra" to DeviceType.PHONE),
        "SM-S926" to ("Samsung Galaxy S24+" to DeviceType.PHONE),
        "SM-S921" to ("Samsung Galaxy S24" to DeviceType.PHONE),
        "SM-S721" to ("Samsung Galaxy S24 FE" to DeviceType.PHONE),
        "SM-S918" to ("Samsung Galaxy S23 Ultra" to DeviceType.PHONE),
        "SM-S916" to ("Samsung Galaxy S23+" to DeviceType.PHONE),
        "SM-S911" to ("Samsung Galaxy S23" to DeviceType.PHONE),
        "SM-S711" to ("Samsung Galaxy S23 FE" to DeviceType.PHONE),
        "SM-S908" to ("Samsung Galaxy S22 Ultra" to DeviceType.PHONE),
        "SM-S906" to ("Samsung Galaxy S22+" to DeviceType.PHONE),
        "SM-S901" to ("Samsung Galaxy S22" to DeviceType.PHONE),
        "SM-G998" to ("Samsung Galaxy S21 Ultra" to DeviceType.PHONE),
        "SM-G996" to ("Samsung Galaxy S21+" to DeviceType.PHONE),
        "SM-G991" to ("Samsung Galaxy S21" to DeviceType.PHONE),
        "SM-G990" to ("Samsung Galaxy S21 FE" to DeviceType.PHONE),
        // Galaxy Z Fold & Flip
        "SM-F956" to ("Samsung Galaxy Z Fold6" to DeviceType.PHONE),
        "SM-F741" to ("Samsung Galaxy Z Flip6" to DeviceType.PHONE),
        "SM-F946" to ("Samsung Galaxy Z Fold5" to DeviceType.PHONE),
        "SM-F731" to ("Samsung Galaxy Z Flip5" to DeviceType.PHONE),
        "SM-F936" to ("Samsung Galaxy Z Fold4" to DeviceType.PHONE),
        "SM-F721" to ("Samsung Galaxy Z Flip4" to DeviceType.PHONE),
        // Galaxy Tab Series (TABLET!)
        "SM-X920" to ("Samsung Galaxy Tab S10 Ultra" to DeviceType.TABLET),
        "SM-X926" to ("Samsung Galaxy Tab S10 Ultra 5G" to DeviceType.TABLET),
        "SM-X820" to ("Samsung Galaxy Tab S10+" to DeviceType.TABLET),
        "SM-X826" to ("Samsung Galaxy Tab S10+ 5G" to DeviceType.TABLET),
        "SM-X910" to ("Samsung Galaxy Tab S9 Ultra" to DeviceType.TABLET),
        "SM-X916" to ("Samsung Galaxy Tab S9 Ultra 5G" to DeviceType.TABLET),
        "SM-X810" to ("Samsung Galaxy Tab S9+" to DeviceType.TABLET),
        "SM-X816" to ("Samsung Galaxy Tab S9+ 5G" to DeviceType.TABLET),
        "SM-X710" to ("Samsung Galaxy Tab S9" to DeviceType.TABLET),
        "SM-X716" to ("Samsung Galaxy Tab S9 5G" to DeviceType.TABLET),
        "SM-X610" to ("Samsung Galaxy Tab S9 FE+" to DeviceType.TABLET),
        "SM-X616" to ("Samsung Galaxy Tab S9 FE+ 5G" to DeviceType.TABLET),
        "SM-X510" to ("Samsung Galaxy Tab S9 FE" to DeviceType.TABLET),
        "SM-X516" to ("Samsung Galaxy Tab S9 FE 5G" to DeviceType.TABLET),
        "SM-X900" to ("Samsung Galaxy Tab S8 Ultra" to DeviceType.TABLET),
        "SM-X906" to ("Samsung Galaxy Tab S8 Ultra 5G" to DeviceType.TABLET),
        "SM-X800" to ("Samsung Galaxy Tab S8+" to DeviceType.TABLET),
        "SM-X806" to ("Samsung Galaxy Tab S8+ 5G" to DeviceType.TABLET),
        "SM-X700" to ("Samsung Galaxy Tab S8" to DeviceType.TABLET),
        "SM-X706" to ("Samsung Galaxy Tab S8 5G" to DeviceType.TABLET),
        "SM-X210" to ("Samsung Galaxy Tab A9+" to DeviceType.TABLET),
        "SM-X216" to ("Samsung Galaxy Tab A9+ 5G" to DeviceType.TABLET),
        "SM-X218" to ("Samsung Galaxy Tab A9+ 5G" to DeviceType.TABLET),
        "SM-X110" to ("Samsung Galaxy Tab A9" to DeviceType.TABLET),
        "SM-X115" to ("Samsung Galaxy Tab A9 LTE" to DeviceType.TABLET),
        "SM-X200" to ("Samsung Galaxy Tab A8" to DeviceType.TABLET),
        "SM-X205" to ("Samsung Galaxy Tab A8 LTE" to DeviceType.TABLET),
        "SM-T870" to ("Samsung Galaxy Tab S7" to DeviceType.TABLET),
        "SM-T875" to ("Samsung Galaxy Tab S7 LTE" to DeviceType.TABLET),
        "SM-T970" to ("Samsung Galaxy Tab S7+" to DeviceType.TABLET),
        "SM-T733" to ("Samsung Galaxy Tab S7 FE" to DeviceType.TABLET),
        "SM-T500" to ("Samsung Galaxy Tab A7" to DeviceType.TABLET),
        "SM-T505" to ("Samsung Galaxy Tab A7 LTE" to DeviceType.TABLET),
        "SM-T220" to ("Samsung Galaxy Tab A7 Lite" to DeviceType.TABLET),
        "SM-T225" to ("Samsung Galaxy Tab A7 Lite LTE" to DeviceType.TABLET),
        "SM-P610" to ("Samsung Galaxy Tab S6 Lite" to DeviceType.TABLET),
        "SM-P613" to ("Samsung Galaxy Tab S6 Lite" to DeviceType.TABLET),
        "SM-P619" to ("Samsung Galaxy Tab S6 Lite" to DeviceType.TABLET),
        "SM-P620" to ("Samsung Galaxy Tab S6 Lite (2024)" to DeviceType.TABLET),
        "SM-P625" to ("Samsung Galaxy Tab S6 Lite (2024)" to DeviceType.TABLET)
    )

    // Xiaomi / Redmi / POCO / OPPO / Realme / Vivo / Honor exact model codes
    private val OTHER_MODEL_CODES: Map<String, Triple<String, String, DeviceType>> = mapOf(
        // Xiaomi / Redmi / POCO
        "2311DRK48G" to Triple("POCO X6 Pro 5G", "Xiaomi", DeviceType.PHONE),
        "2312DRA50G" to Triple("Redmi Note 13 Pro 5G", "Xiaomi", DeviceType.PHONE),
        "23117RA68G" to Triple("Redmi Note 13 Pro", "Xiaomi", DeviceType.PHONE),
        "23129RAA4G" to Triple("Redmi Note 13", "Xiaomi", DeviceType.PHONE),
        "23124RA7EO" to Triple("Redmi Note 13", "Xiaomi", DeviceType.PHONE),
        "23090RA98G" to Triple("Redmi Note 13 Pro+ 5G", "Xiaomi", DeviceType.PHONE),
        "24090RA29G" to Triple("Redmi Note 14 Pro 5G", "Xiaomi", DeviceType.PHONE),
        "24117RN76G" to Triple("Redmi Note 14", "Xiaomi", DeviceType.PHONE),
        "24030PN60G" to Triple("Xiaomi 14 Ultra", "Xiaomi", DeviceType.PHONE),
        "23127PN0CG" to Triple("Xiaomi 14", "Xiaomi", DeviceType.PHONE),
        "24069PC21G" to Triple("POCO F6", "Xiaomi", DeviceType.PHONE),
        "23049PCD8G" to Triple("POCO F5", "Xiaomi", DeviceType.PHONE),
        "23122PCD1G" to Triple("POCO X6 5G", "Xiaomi", DeviceType.PHONE),
        "23124RN87G" to Triple("Redmi 13C", "Xiaomi", DeviceType.PHONE),
        "2404ARN45A" to Triple("Redmi 13", "Xiaomi", DeviceType.PHONE),
        "23073RPBFG" to Triple("Redmi Pad SE", "Xiaomi", DeviceType.TABLET),
        "2405CRPFDG" to Triple("Redmi Pad Pro", "Xiaomi", DeviceType.TABLET),
        "23043RP34G" to Triple("Xiaomi Pad 6", "Xiaomi", DeviceType.TABLET),
        // OPPO (CPH*)
        "CPH2581" to Triple("OPPO Reno11 F 5G", "OPPO", DeviceType.PHONE),
        "CPH2599" to Triple("OPPO Reno11 5G", "OPPO", DeviceType.PHONE),
        "CPH2625" to Triple("OPPO Reno12 5G", "OPPO", DeviceType.PHONE),
        "CPH2629" to Triple("OPPO Reno12 Pro 5G", "OPPO", DeviceType.PHONE),
        "CPH2525" to Triple("OPPO Reno10 5G", "OPPO", DeviceType.PHONE),
        "CPH2557" to Triple("OPPO A78", "OPPO", DeviceType.PHONE),
        "CPH2591" to Triple("OPPO A58", "OPPO", DeviceType.PHONE),
        "CPH2603" to Triple("OPPO A60", "OPPO", DeviceType.PHONE),
        // Realme (RMX*)
        "RMX3840" to Triple("Realme 12 Pro+ 5G", "Realme", DeviceType.PHONE),
        "RMX3842" to Triple("Realme 12 Pro 5G", "Realme", DeviceType.PHONE),
        "RMX3871" to Triple("Realme C67", "Realme", DeviceType.PHONE),
        "RMX3710" to Triple("Realme C55", "Realme", DeviceType.PHONE),
        "RMX3741" to Triple("Realme 11 Pro+ 5G", "Realme", DeviceType.PHONE),
        "RMX3851" to Triple("Realme GT 6", "Realme", DeviceType.PHONE),
        // Vivo (V2*)
        "V2322" to Triple("Vivo V30 Pro", "Vivo", DeviceType.PHONE),
        "V2318" to Triple("Vivo V30", "Vivo", DeviceType.PHONE),
        "V2250" to Triple("Vivo V29", "Vivo", DeviceType.PHONE),
        "V2338" to Triple("Vivo V40", "Vivo", DeviceType.PHONE)
    )

    private val APPLE_ID_REGEX = Regex("""(?i)\b((?:iPhone|iPad|MacBookPro|MacBookAir|Macmini|MacStudio|MacPro|iMac|Mac|AppleTV|AudioAccessory|Watch)\d+,\d+)\b""")
    private val SAMSUNG_SM_REGEX = Regex("""(?i)\b(SM-[A-Z]\d{3,4})[A-Z0-9/]*\b""")
    private val SAMSUNG_TV_REGEX = Regex("""(?i)\b(Q[NAE]|U[NEA])(\d{2})([A-Z0-9]{2,8})\b""")
    private val XIAOMI_CODE_REGEX = Regex("""(?i)\b(2[2-6]\d{2}[A-Z0-9]{5,7})\b""")
    private val OPPO_CODE_REGEX = Regex("""(?i)\b(CPH\d{4})\b""")
    private val REALME_CODE_REGEX = Regex("""(?i)\b(RMX\d{4})\b""")
    private val VIVO_CODE_REGEX = Regex("""(?i)\b(V2\d{3}[A-Z]?)\b""")
    private val RANDOM_ANDROID_REGEX = Regex("""(?i)^android[-_][0-9a-f]{6,}$""")
    private val RAW_MAC_REGEX = Regex("""^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$""")
    private val RAW_IP_REGEX = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    /**
     * Decodes a raw model code, mDNS model string, UPnP model name, or DHCP hostname.
     * Returns null if nothing meaningful can be extracted.
     */
    fun decodeAny(rawInput: String?): ModelMatch? {
        val cleaned = cleanNoise(rawInput ?: return null)
        if (cleaned.isBlank()) return null

        // 1. Apple hardware identifier (e.g. iPhone17,2 / iPad16,3 / MacBookPro18,3)
        decodeAppleIdentifier(cleaned)?.let { return it }

        // 2. Samsung SM-* model code (e.g. SM-A566B / SM-X810 / SM-S928B/DS)
        decodeSamsungCode(cleaned)?.let { return it }

        // 3. Other exact brand model codes (Xiaomi/Redmi/POCO, OPPO CPH*, Realme RMX*, Vivo V2*)
        decodeOtherModelCode(cleaned)?.let { return it }

        // 4. Samsung Smart TV code (e.g. QA55Q70C, UE50TU8000)
        decodeSamsungTvCode(cleaned)?.let { return it }

        // 5. Smart hostname / friendly marketing name patterns
        decodeFriendlyName(cleaned)?.let { return it }

        return null
    }

    /**
     * Extracts an uncatalogued raw model code (SM-*, CPH*, RMX*, V2*, Xiaomi 23xx/24xx) suitable for online lookup.
     */
    fun extractRawModelCode(rawInput: String?): String? {
        val s = rawInput?.trim().orEmpty()
        if (s.isBlank()) return null
        SAMSUNG_SM_REGEX.find(s)?.let { return it.value.uppercase(Locale.US) }
        OPPO_CODE_REGEX.find(s)?.let { return it.groupValues[1].uppercase(Locale.US) }
        REALME_CODE_REGEX.find(s)?.let { return it.groupValues[1].uppercase(Locale.US) }
        VIVO_CODE_REGEX.find(s)?.let { return it.groupValues[1].uppercase(Locale.US) }
        XIAOMI_CODE_REGEX.find(s)?.let { return it.groupValues[1].uppercase(Locale.US) }
        return null
    }

    fun decodeAppleIdentifier(input: String): ModelMatch? {
        val m = APPLE_ID_REGEX.find(input) ?: return null
        val id = m.groupValues[1].uppercase(Locale.US)
        APPLE_MODELS[id]?.let { (name, type) ->
            return ModelMatch(name, "Apple", type, isExactModel = true)
        }
        return when {
            id.startsWith("IPHONE") -> ModelMatch("iPhone", "Apple", DeviceType.PHONE, isExactModel = false)
            id.startsWith("IPAD") -> ModelMatch("iPad", "Apple", DeviceType.TABLET, isExactModel = false)
            id.startsWith("MACBOOKPRO") -> ModelMatch("MacBook Pro", "Apple", DeviceType.LAPTOP, isExactModel = true)
            id.startsWith("MACBOOKAIR") -> ModelMatch("MacBook Air", "Apple", DeviceType.LAPTOP, isExactModel = true)
            id.startsWith("IMAC") -> ModelMatch("iMac", "Apple", DeviceType.LAPTOP, isExactModel = true)
            id.startsWith("MACMINI") -> ModelMatch("Mac mini", "Apple", DeviceType.LAPTOP, isExactModel = true)
            id.startsWith("MACSTUDIO") -> ModelMatch("Mac Studio", "Apple", DeviceType.LAPTOP, isExactModel = true)
            id.startsWith("MAC") -> ModelMatch("Mac", "Apple", DeviceType.LAPTOP, isExactModel = false)
            id.startsWith("APPLETV") -> ModelMatch("Apple TV", "Apple", DeviceType.TV, isExactModel = true)
            id.startsWith("AUDIOACCESSORY") -> ModelMatch("HomePod", "Apple", DeviceType.IOT, isExactModel = true)
            id.startsWith("WATCH") -> ModelMatch("Apple Watch", "Apple", DeviceType.IOT, isExactModel = true)
            else -> null
        }
    }

    fun decodeSamsungCode(input: String): ModelMatch? {
        val m = SAMSUNG_SM_REGEX.find(input) ?: return null
        val base = m.groupValues[1].uppercase(Locale.US)
        SAMSUNG_MODELS[base]?.let { (name, type) ->
            return ModelMatch(name, "Samsung", type, isExactModel = true)
        }
        // Fallback prefix classification for unknown future SM-* models
        return when {
            base.startsWith("SM-X") || base.startsWith("SM-T") || base.startsWith("SM-P") ->
                ModelMatch("Samsung Galaxy Tab ($base)", "Samsung", DeviceType.TABLET, isExactModel = false)
            base.startsWith("SM-R") ->
                ModelMatch("Samsung Galaxy Watch ($base)", "Samsung", DeviceType.IOT, isExactModel = false)
            base.startsWith("SM-S") || base.startsWith("SM-A") || base.startsWith("SM-M") ||
                base.startsWith("SM-F") || base.startsWith("SM-G") || base.startsWith("SM-N") ||
                base.startsWith("SM-E") ->
                ModelMatch("Samsung Galaxy ($base)", "Samsung", DeviceType.PHONE, isExactModel = false)
            else -> null
        }
    }

    private fun decodeOtherModelCode(input: String): ModelMatch? {
        val upper = input.uppercase(Locale.US)
        for (regex in listOf(XIAOMI_CODE_REGEX, OPPO_CODE_REGEX, REALME_CODE_REGEX, VIVO_CODE_REGEX)) {
            val match = regex.find(upper) ?: continue
            val code = match.groupValues[1]
            OTHER_MODEL_CODES[code]?.let { (name, vendor, type) ->
                return ModelMatch(name, vendor, type, isExactModel = true)
            }
            // Fallback brand recognition even if exact code is newer than catalog
            return when {
                code.startsWith("CPH") -> ModelMatch("OPPO ($code)", "OPPO", DeviceType.PHONE, isExactModel = false)
                code.startsWith("RMX") -> ModelMatch("Realme ($code)", "Realme", DeviceType.PHONE, isExactModel = false)
                code.startsWith("V2") -> ModelMatch("Vivo ($code)", "Vivo", DeviceType.PHONE, isExactModel = false)
                else -> null
            }
        }
        return null
    }

    private fun decodeSamsungTvCode(input: String): ModelMatch? {
        val m = SAMSUNG_TV_REGEX.find(input) ?: return null
        val prefix = m.groupValues[1].uppercase(Locale.US)
        val inches = m.groupValues[2]
        val series = m.groupValues[3].uppercase(Locale.US)
        val panel = if (prefix.startsWith("Q")) "QLED" else "Smart"
        return ModelMatch("Samsung $inches\" $panel TV ($prefix$inches$series)", "Samsung", DeviceType.TV, isExactModel = true)
    }

    fun decodeFriendlyName(cleaned: String): ModelMatch? {
        val normalized = cleaned
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        val low = normalized.lowercase(Locale.US)

        // Samsung short marketing hostnames without the "Galaxy" word:
        // "A56", "A56-5G", "S24-Ultra", "Tab-S9", "Tab S9+", "Z-Fold6", "Z Flip5"
        decodeSamsungShortHostname(low)?.let { return it }

        // Samsung Galaxy Tab / Galaxy Phone / Samsung TV
        if (low.contains("galaxy tab")) {
            val title = titleCaseKeepingNumbers(normalized)
            val name = if (title.startsWith("Samsung", ignoreCase = true)) title else "Samsung $title"
            return ModelMatch(name, "Samsung", DeviceType.TABLET, isExactModel = true)
        }
        if (low.contains("galaxy") && !low.contains("watch") && !low.contains("buds")) {
            val title = titleCaseKeepingNumbers(normalized)
            val name = if (title.startsWith("Samsung", ignoreCase = true)) title else "Samsung $title"
            return ModelMatch(name, "Samsung", DeviceType.PHONE, isExactModel = true)
        }
        if ((low.contains("samsung") && (low.contains("tv") || low.contains("tizen") || low.contains("qled") || low.contains("oled"))) || low == "tizen") {
            return ModelMatch("Samsung Smart TV", "Samsung", DeviceType.TV, isExactModel = true)
        }

        // Apple friendly hostnames
        if (low.contains("iphone")) {
            val exact = Regex("""(?i)iphone\s*(1[1-8]|x[rs]?|se)(\s*(pro\s*max|pro|plus|mini|air|e))?""").find(normalized)
            return if (exact != null) {
                ModelMatch(formatAppleWords(exact.value), "Apple", DeviceType.PHONE, isExactModel = true)
            } else {
                ModelMatch(normalized, "Apple", DeviceType.PHONE, isExactModel = false)
            }
        }
        if (low.contains("ipad")) {
            return ModelMatch(formatAppleWords(normalized), "Apple", DeviceType.TABLET, isExactModel = low.contains("pro") || low.contains("air") || low.contains("mini"))
        }
        if (low.contains("macbook") || low.contains("imac") || low.contains("mac mini") || low.contains("mac studio")) {
            return ModelMatch(formatAppleWords(normalized), "Apple", DeviceType.LAPTOP, isExactModel = true)
        }
        if (low.contains("apple tv") || low.contains("appletv")) {
            return ModelMatch("Apple TV", "Apple", DeviceType.TV, isExactModel = true)
        }

        // Xiaomi / Redmi / POCO
        if (low.contains("xiaomi pad") || low.contains("redmi pad") || low.contains("mi pad")) {
            return ModelMatch(titleCaseKeepingNumbers(normalized), "Xiaomi", DeviceType.TABLET, isExactModel = true)
        }
        if (low.contains("redmi") || low.contains("poco") || low.contains("xiaomi") || low.startsWith("mi ")) {
            return ModelMatch(titleCaseKeepingNumbers(normalized), "Xiaomi", DeviceType.PHONE, isExactModel = true)
        }

        // Huawei / Honor
        if (low.contains("matepad") || low.contains("mediapad") || low.contains("honor pad")) {
            val vendor = if (low.contains("honor")) "Honor" else "Huawei"
            return ModelMatch(titleCaseKeepingNumbers(normalized), vendor, DeviceType.TABLET, isExactModel = true)
        }
        if (low.contains("honor") || low.contains("huawei")) {
            val vendor = if (low.contains("honor")) "Honor" else "Huawei"
            return ModelMatch(titleCaseKeepingNumbers(normalized), vendor, DeviceType.PHONE, isExactModel = true)
        }

        // OPPO / Realme / Vivo / OnePlus / Pixel
        if (low.contains("reno") || low.contains("oppo")) {
            val title = titleCaseKeepingNumbers(normalized)
            return ModelMatch(if (title.startsWith("OPPO", ignoreCase = true)) title else "OPPO $title", "OPPO", DeviceType.PHONE, isExactModel = true)
        }
        if (low.contains("realme")) {
            return ModelMatch(titleCaseKeepingNumbers(normalized), "Realme", DeviceType.PHONE, isExactModel = true)
        }
        if (low.contains("oneplus")) {
            return ModelMatch(titleCaseKeepingNumbers(normalized), "OnePlus", DeviceType.PHONE, isExactModel = true)
        }
        if (low.contains("pixel")) {
            val title = titleCaseKeepingNumbers(normalized)
            return ModelMatch(if (title.startsWith("Google", ignoreCase = true)) title else "Google $title", "Google", DeviceType.PHONE, isExactModel = true)
        }

        // Smart TVs
        if (low.contains("lgwebostv") || (low.contains("lg") && (low.contains("webos") || low.contains("tv")))) {
            return ModelMatch("LG WebOS TV", "LG", DeviceType.TV, isExactModel = true)
        }
        if (low.contains("bravia")) {
            return ModelMatch("Sony Bravia TV", "Sony", DeviceType.TV, isExactModel = true)
        }
        if (low.contains("chromecast")) {
            return ModelMatch(titleCaseKeepingNumbers(normalized), "Google", DeviceType.TV, isExactModel = true)
        }
        if (low.contains("firetv") || low.contains("fire tv") || low.contains("aft")) {
            return ModelMatch("Amazon Fire TV", "Amazon", DeviceType.TV, isExactModel = true)
        }
        if (low.contains("roku")) {
            return ModelMatch("Roku TV", "Roku", DeviceType.TV, isExactModel = true)
        }

        // Gaming Consoles
        if (low.contains("ps5") || low.contains("playstation 5") || low.contains("playstation5")) {
            return ModelMatch("PlayStation 5", "PlayStation", DeviceType.GAMING, isExactModel = true)
        }
        if (low.contains("ps4") || low.contains("playstation 4") || low.contains("playstation4")) {
            return ModelMatch("PlayStation 4", "PlayStation", DeviceType.GAMING, isExactModel = true)
        }
        if (low.contains("xbox")) {
            return ModelMatch(titleCaseKeepingNumbers(normalized), "Xbox", DeviceType.GAMING, isExactModel = true)
        }
        if (low.contains("nintendo") || low == "switch" || low.contains("nintendo switch")) {
            return ModelMatch("Nintendo Switch", "Nintendo", DeviceType.GAMING, isExactModel = true)
        }

        // Smart Home / Cameras / Printers
        if (low.contains("echo") || low.contains("alexa")) {
            return ModelMatch("Amazon Echo", "Amazon", DeviceType.IOT, isExactModel = true)
        }
        if (low.contains("nest")) {
            return ModelMatch(titleCaseKeepingNumbers(normalized), "Google", DeviceType.IOT, isExactModel = true)
        }
        if (low.contains("tapo")) {
            return ModelMatch(titleCaseKeepingNumbers(normalized), "TP-Link", DeviceType.IOT, isExactModel = true)
        }
        if (low.contains("hikvision") || low.contains("ezviz") || low.contains("ring")) {
            val vendor = when {
                low.contains("hikvision") -> "Hikvision"
                low.contains("ezviz") -> "EZVIZ"
                else -> "Ring"
            }
            return ModelMatch("$vendor Camera", vendor, DeviceType.IOT, isExactModel = true)
        }
        if (low.contains("laserjet") || low.contains("deskjet") || low.contains("officejet") || low.contains("envy") ||
            (low.contains("hp") && low.contains("print"))
        ) {
            return ModelMatch("HP Printer", "HP", DeviceType.IOT, isExactModel = true)
        }
        if (low.contains("canon") && (low.contains("print") || low.contains("pixma") || low.contains("mf"))) {
            return ModelMatch("Canon Printer", "Canon", DeviceType.IOT, isExactModel = true)
        }
        if (low.contains("epson") && (low.contains("print") || low.contains("ecotank") || low.contains("l3"))) {
            return ModelMatch("Epson Printer", "Epson", DeviceType.IOT, isExactModel = true)
        }

        // Windows PCs / Laptops
        if (low.startsWith("desktop ") || low.startsWith("laptop ")) {
            val label = if (low.startsWith("laptop ")) "Windows Laptop" else "Windows PC"
            return ModelMatch("$label ($cleaned)", "Microsoft", DeviceType.LAPTOP, isExactModel = false)
        }

        return null
    }

    private val SAMSUNG_SHORT_REGEX = Regex(
        """^(?:samsung\s+)?(?:(tab)\s*([as]\s*\d{1,2})(\s*(?:\+|plus|ultra|fe|lite))?|(z)\s*(fold|flip)\s*(\d)|([asm])\s*(\d{2})(\s*(?:ultra|plus|\+|fe|5g))*)$"""
    )

    fun decodeSamsungShortHostname(low: String): ModelMatch? {
        val m = SAMSUNG_SHORT_REGEX.matchEntire(low.trim()) ?: return null
        val g = m.groupValues
        if (g[1].isNotBlank()) {
            val series = g[2].replace(" ", "").uppercase(Locale.US)
            val suf = g[3].trim().lowercase(Locale.US)
            val suffix = when (suf) {
                "" -> ""
                "+", "plus" -> "+"
                else -> " " + when (suf) { "ultra" -> "Ultra"; "lite" -> "Lite"; else -> suf.uppercase(Locale.US) }
            }
            return ModelMatch("Samsung Galaxy Tab $series$suffix", "Samsung", DeviceType.TABLET, isExactModel = true)
        }
        if (g[4].isNotBlank()) {
            val kind = g[5].replaceFirstChar { it.uppercase(Locale.US) }
            return ModelMatch("Samsung Galaxy Z $kind" + g[6], "Samsung", DeviceType.PHONE, isExactModel = true)
        }
        val letter = g[7].uppercase(Locale.US)
        val num = g[8]
        val rest = low.trim().substringAfter(num, "").trim()
        val parts = rest.split(Regex("""\s+""")).filter { it.isNotBlank() }.map { t ->
            when (t) { "ultra" -> "Ultra"; "plus", "+" -> "+"; "fe" -> "FE"; "5g" -> "5G"; else -> t }
        }
        var name = "Samsung Galaxy $letter$num"
        for (part in parts) name += if (part == "+") "+" else " $part"
        return ModelMatch(name, "Samsung", DeviceType.PHONE, isExactModel = true)
    }

    fun cleanNoise(raw: String): String {
        var s = raw.trim()
        s = s.removeSuffix(".local.").removeSuffix(".local")
            .removeSuffix(".lan.").removeSuffix(".lan")
            .removeSuffix(".home.").removeSuffix(".home")
            .trim()
        if (s.isBlank()) return ""
        if (RANDOM_ANDROID_REGEX.matches(s) || RAW_MAC_REGEX.matches(s) || RAW_IP_REGEX.matches(s)) return ""
        return s
    }

    private fun titleCaseKeepingNumbers(input: String): String {
        return input.split(" ").filter { it.isNotBlank() }.joinToString(" ") { token ->
            when (token.uppercase(Locale.US)) {
                "5G", "4G", "LTE", "TV", "OLED", "QLED", "FE", "SE", "PC", "HP", "LG", "OPPO", "POCO", "PRO", "MAX", "PLUS", "ULTRA" ->
                    when (token.uppercase(Locale.US)) {
                        "PRO" -> "Pro"
                        "MAX" -> "Max"
                        "PLUS" -> "Plus"
                        "ULTRA" -> "Ultra"
                        else -> token.uppercase(Locale.US)
                    }
                else -> token.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
        }
    }

    private fun formatAppleWords(input: String): String {
        return input.split(" ").filter { it.isNotBlank() }.joinToString(" ") { token ->
            when (token.lowercase(Locale.US)) {
                "iphone" -> "iPhone"
                "ipad" -> "iPad"
                "imac" -> "iMac"
                "macbook" -> "MacBook"
                "macbookpro" -> "MacBook Pro"
                "macbookair" -> "MacBook Air"
                "pro" -> "Pro"
                "max" -> "Max"
                "plus" -> "Plus"
                "mini" -> "mini"
                "air" -> "Air"
                "se" -> "SE"
                "16e" -> "16e"
                else -> token.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
        }
    }
}
