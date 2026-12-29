package com.cairocoder.mikrotekmanager.data

/**
 * Resolves the effective cloud analytics server URL.
 *
 * A value saved in SettingsStore wins; otherwise the build-time default URL is used, then the
 * hardcoded fallback. Since v2.0.2 there is no build-time token at all: the app registers the
 * connected router automatically and stores the per-router token it receives.
 */
object CloudConfigDefaults {
    fun resolveUrl(savedUrl: String?, buildDefaultUrl: String?, fallbackUrl: String): String {
        val saved = savedUrl?.trim()?.trimEnd('/').orEmpty()
        if (saved.isNotEmpty()) return saved
        val buildDefault = buildDefaultUrl?.trim()?.trimEnd('/').orEmpty()
        if (buildDefault.isNotEmpty()) return buildDefault
        return fallbackUrl
    }
}
