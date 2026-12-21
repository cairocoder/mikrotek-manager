package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.util.AppLanguage
import java.util.Locale

data class BlockableApp(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val domains: List<String>
) {
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

data class BlockableCategory(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val appIds: List<String>
) {
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelAr
}

object AppBlockCatalog {

    const val APP_BLOCK_PREFIX = "mikroguard:appblock:"
    const val QUIC_BLOCK_PREFIX = "mikroguard:quicblock:"

    val apps: List<BlockableApp> = listOf(
        BlockableApp(
            id = "youtube",
            labelAr = "يوتيوب",
            labelEn = "YouTube",
            domains = listOf("*youtube.com", "*googlevideo.com", "*ytimg.com", "*youtu.be")
        ),
        BlockableApp(
            id = "tiktok",
            labelAr = "تيك توك",
            labelEn = "TikTok",
            domains = listOf("*tiktok.com", "*tiktokv.com", "*tiktokcdn.com", "*musical.ly", "*byteoversea.com")
        ),
        BlockableApp(
            id = "facebook",
            labelAr = "فيسبوك",
            labelEn = "Facebook",
            domains = listOf("*facebook.com", "*fbcdn.net", "*fbsbx.com", "*messenger.com")
        ),
        BlockableApp(
            id = "instagram",
            labelAr = "إنستجرام",
            labelEn = "Instagram",
            domains = listOf("*instagram.com", "*cdninstagram.com")
        ),
        BlockableApp(
            id = "whatsapp",
            labelAr = "واتساب",
            labelEn = "WhatsApp",
            domains = listOf("*whatsapp.com", "*whatsapp.net")
        ),
        BlockableApp(
            id = "snapchat",
            labelAr = "سناب شات",
            labelEn = "Snapchat",
            domains = listOf("*snapchat.com", "*sc-cdn.net")
        ),
        BlockableApp(
            id = "netflix",
            labelAr = "نتفليكس",
            labelEn = "Netflix",
            domains = listOf("*netflix.com", "*nflxvideo.net", "*nflxso.net")
        ),
        BlockableApp(
            id = "roblox",
            labelAr = "روبلوكس",
            labelEn = "Roblox",
            domains = listOf("*roblox.com", "*rbxcdn.com")
        ),
        BlockableApp(
            id = "gaming",
            labelAr = "ألعاب",
            labelEn = "Gaming",
            domains = listOf("*pubgmobile.com", "*igamecj.com", "*epicgames.com", "*steampowered.com", "*steamcontent.com")
        )
    )

    val categories: List<BlockableCategory> = listOf(
        BlockableCategory(
            id = "social",
            labelAr = "سوشيال ميديا",
            labelEn = "Social Media",
            appIds = listOf("facebook", "instagram", "tiktok", "snapchat")
        ),
        BlockableCategory(
            id = "streaming",
            labelAr = "فيديو وبث",
            labelEn = "Streaming",
            appIds = listOf("youtube", "netflix", "tiktok")
        ),
        BlockableCategory(
            id = "gaming_cat",
            labelAr = "ألعاب",
            labelEn = "Gaming",
            appIds = listOf("roblox", "gaming")
        ),
        BlockableCategory(
            id = "chat",
            labelAr = "محادثات",
            labelEn = "Chat",
            appIds = listOf("whatsapp")
        )
    )

    private val appsById: Map<String, BlockableApp> = apps.associateBy { it.id }
    private val categoriesById: Map<String, BlockableCategory> = categories.associateBy { it.id }

    fun appById(id: String): BlockableApp? = appsById[id.trim().lowercase(Locale.US)]

    fun categoryById(id: String): BlockableCategory? = categoriesById[id.trim().lowercase(Locale.US)]

    fun normalizeMacUpper(mac: String): String =
        mac.trim().uppercase(Locale.US).replace("-", ":")

    fun appCommentTag(mac: String, appId: String): String =
        "$APP_BLOCK_PREFIX${normalizeMacUpper(mac)}:${appId.trim().lowercase(Locale.US)}"

    fun quicCommentTag(mac: String): String =
        "$QUIC_BLOCK_PREFIX${normalizeMacUpper(mac)}"

    fun appPrefixForMac(mac: String): String =
        "$APP_BLOCK_PREFIX${normalizeMacUpper(mac)}:"

    fun parseAppIdFromComment(comment: String, mac: String): String? {
        val prefix = appPrefixForMac(mac)
        if (!comment.startsWith(prefix, ignoreCase = true)) return null
        val appId = comment.substring(prefix.length).trim().lowercase(Locale.US)
        return appId.takeIf { it.isNotBlank() && appsById.containsKey(it) }
    }

    fun parseBlockedAppsForMac(mac: String, rules: List<FirewallRule>): Set<String> {
        if (mac.isBlank()) return emptySet()
        val result = LinkedHashSet<String>()
        for (rule in rules) {
            if (rule.disabled) continue
            val appId = parseAppIdFromComment(rule.comment, mac)
            if (appId != null) result.add(appId)
        }
        return result
    }

    fun hasQuicRuleForMac(mac: String, rules: List<FirewallRule>): Boolean {
        if (mac.isBlank()) return false
        val tag = quicCommentTag(mac)
        return rules.any { !it.disabled && it.comment.equals(tag, ignoreCase = true) }
    }

    fun isCategoryFullyBlocked(category: BlockableCategory, blockedApps: Set<String>): Boolean =
        category.appIds.isNotEmpty() && category.appIds.all { blockedApps.contains(it) }

    fun formatBlockedSummary(blockedApps: Set<String>, isArabic: Boolean): String {
        if (blockedApps.isEmpty()) return ""
        val ordered = apps.filter { blockedApps.contains(it.id) }
        val firstName = ordered.firstOrNull()?.labelEn ?: blockedApps.first()
        val extra = blockedApps.size - 1
        val prefix = if (isArabic) "محظور: " else "Blocked: "
        return if (extra > 0) "$prefix$firstName +$extra" else "$prefix$firstName"
    }

    /**
     * Finds the ideal firewall rule ID to pass as `place-before` when inserting app-block
     * and QUIC drop rules in `/ip/firewall/filter`, ensuring they run BEFORE general accept
     * rules (such as `approved_devices` / `MIKROTEK_APPROVED_ACCEPT`) while keeping
     * `established,related` and `fasttrack` rules untouched above them.
     */
    fun findPlaceBeforeRuleId(rules: List<FirewallRule>): String? {
        val forwardRules = rules.filter { it.chain.equals("forward", ignoreCase = true) && it.id.isNotBlank() }
        if (forwardRules.isEmpty()) return null

        // 1. Prefer placing directly before the approved/allowed devices accept rule
        val approvedAccept = forwardRules.firstOrNull { r ->
            r.action.equals("accept", ignoreCase = true) && (
                r.comment.contains("APPROVED", ignoreCase = true) ||
                    r.srcAddressList.equals(DeviceAggregator.LIST_APPROVED, ignoreCase = true) ||
                    r.srcAddressList.equals("allowed_devices", ignoreCase = true)
                )
        }
        if (approvedAccept != null) return approvedAccept.id

        // 2. Otherwise place before the first non-established/related/fasttrack/invalid accept rule
        val firstGeneralAccept = forwardRules.firstOrNull { r ->
            val state = r.connectionState.lowercase(Locale.US)
            val commentLower = r.comment.lowercase(Locale.US)
            val isEstRel = state.contains("established") || state.contains("related") ||
                commentLower.contains("established") || commentLower.contains("related")
            val isFasttrack = r.action.equals("fasttrack-connection", ignoreCase = true) ||
                commentLower.contains("fasttrack")
            val isMikroGuard = commentLower.startsWith("mikroguard:")
            r.action.equals("accept", ignoreCase = true) && !isEstRel && !isFasttrack && !isMikroGuard
        }
        if (firstGeneralAccept != null) return firstGeneralAccept.id

        // 3. Fallback: before MIKROTEK_DEFAULT_BLOCK if present
        val defaultBlock = forwardRules.firstOrNull {
            it.comment.contains(DeviceAggregator.DEFAULT_BLOCK_COMMENT, ignoreCase = true)
        }
        return defaultBlock?.id
    }
}
