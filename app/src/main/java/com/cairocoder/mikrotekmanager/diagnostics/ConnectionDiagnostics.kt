package com.cairocoder.mikrotekmanager.diagnostics

import com.cairocoder.mikrotekmanager.util.AppLanguage
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class StepStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED
}

data class ConnectionStep(
    val index: Int,
    val titleAr: String,
    val titleEn: String,
    val status: StepStatus = StepStatus.PENDING
) {
    fun title(lang: AppLanguage): String = if (lang == AppLanguage.EN) titleEn else titleAr
}

data class FriendlyConnectionError(
    val code: String,
    val failedStepIndex: Int,
    val titleAr: String,
    val titleEn: String,
    val messageAr: String,
    val messageEn: String,
    val tipAr: String,
    val tipEn: String,
    val rawDetail: String = ""
) {
    fun title(lang: AppLanguage): String = if (lang == AppLanguage.EN) titleEn else titleAr
    fun message(lang: AppLanguage): String = if (lang == AppLanguage.EN) messageEn else messageAr
    fun tip(lang: AppLanguage): String = if (lang == AppLanguage.EN) tipEn else tipAr

    fun formatForCopy(lang: AppLanguage): String = buildString {
        appendLine("[$code] ${title(lang)}")
        appendLine(message(lang))
        appendLine((if (lang == AppLanguage.EN) "Tip: " else "الحل المقترح: ") + tip(lang))
        if (rawDetail.isNotBlank()) {
            appendLine((if (lang == AppLanguage.EN) "Detail: " else "التفاصيل التقنية: ") + rawDetail)
        }
    }.trim()
}

object ConnectionErrorMapper {

    const val ERR_VPN_PERM = "ERR-VPN-PERM"
    const val ERR_VPN_CONFIG = "ERR-VPN-CONFIG"
    const val ERR_VPN_DNS = "ERR-VPN-DNS"
    const val ERR_VPN_PORT443 = "ERR-VPN-PORT443"
    const val ERR_VPN_CERT = "ERR-VPN-CERT"
    const val ERR_VPN_AUTH = "ERR-VPN-AUTH"
    const val ERR_VPN_TUN = "ERR-VPN-TUN"

    const val ERR_API_UNREACHABLE = "ERR-API-UNREACHABLE"
    const val ERR_API_TIMEOUT = "ERR-API-TIMEOUT"
    const val ERR_API_AUTH = "ERR-API-AUTH"
    const val ERR_API_REST_OFF = "ERR-API-REST-OFF"

    fun defaultVpnSteps(): List<ConnectionStep> = listOf(
        ConnectionStep(0, "التحقق من ملف وإعدادات الـ VPN", "Validate VPN profile & credentials"),
        ConnectionStep(1, "ترجمة العنوان والاتصال بسيرفر VPN (TCP 443)", "Resolve host & connect to server (TCP 443)"),
        ConnectionStep(2, "التحقق من شهادة الأمان وتسجيل الدخول", "Verify TLS certificate & authenticate"),
        ConnectionStep(3, "استلام عنوان IP وتفعيل نفق الـ VPN", "Receive VPN IP & activate tunnel (tun)")
    )

    fun defaultApiSteps(localHost: String = "192.168.88.1", vpnHost: String = "10.10.20.1"): List<ConnectionStep> = listOf(
        ConnectionStep(0, "فحص اتصال Wi-Fi البيت ($localHost)", "Check Home Wi-Fi / LAN route ($localHost)"),
        ConnectionStep(1, "فحص مسار الـ VPN ($vpnHost)", "Check VPN route ($vpnHost)"),
        ConnectionStep(2, "تسجيل دخول مستخدم الـ API وقراءة بيانات الراوتر", "Authenticate API user & verify RouterOS API")
    )

    fun advanceSteps(steps: List<ConnectionStep>, activeIndex: Int, failed: Boolean = false): List<ConnectionStep> {
        return steps.map { step ->
            val st = when {
                step.index < activeIndex -> StepStatus.DONE
                step.index == activeIndex -> if (failed) StepStatus.FAILED else StepStatus.RUNNING
                else -> StepStatus.PENDING
            }
            step.copy(status = st)
        }
    }

    fun markAllDone(steps: List<ConnectionStep>): List<ConnectionStep> =
        steps.map { it.copy(status = StepStatus.DONE) }

    fun mapVpnError(rawReason: String, eventName: String = ""): FriendlyConnectionError {
        val text = (eventName + " " + rawReason).lowercase()
        return when {
            text.contains("permission") || text.contains("revoke") || text.contains("صلاحية vpn") ->
                FriendlyConnectionError(
                    code = ERR_VPN_PERM,
                    failedStepIndex = 0,
                    titleAr = "لم يتم منح صلاحية VPN",
                    titleEn = "Android VPN Permission Denied",
                    messageAr = "رفض النظام أو المستخدم السماح للتطبيق بإنشاء اتصال VPN.",
                    messageEn = "Android did not grant permission to create a VPN tunnel.",
                    tipAr = "شغّل مفتاح VPN مرة أخرى واضغط «موافق / OK» على رسالة نظام الأندرويد.",
                    tipEn = "Toggle VPN ON again and tap OK on the Android VPN consent dialog.",
                    rawDetail = rawReason
                )

            !text.contains("tun") && (text.contains("config") || text.contains("parse") || text.contains("missing") || text.contains("ovpn") || text.contains("profile") || text.contains("فارغ") || (text.contains("remote") && text.contains("لا يحتوي"))) ->
                FriendlyConnectionError(
                    code = ERR_VPN_CONFIG,
                    failedStepIndex = 0,
                    titleAr = "إعدادات الـ VPN غير مكتملة أو غير صالحة",
                    titleEn = "Invalid or Missing VPN Configuration",
                    messageAr = "ملف إعدادات OpenVPN ناقص أو لا يحتوي على عنوان السيرفر المطلوب.",
                    messageEn = "The OpenVPN profile is missing required fields such as the server host.",
                    tipAr = "افتح الإعدادات وشغّل «الإعداد التلقائي» على Wi-Fi البيت، أو أعد استيراد ملف .ovpn صحيح.",
                    tipEn = "Open Settings and run 1-Tap Auto-Setup on Home Wi-Fi, or re-import a valid .ovpn file.",
                    rawDetail = rawReason
                )

            text.contains("resolve") || text.contains("dns") || text.contains("unknown host") || text.contains("nodename") || text.contains("nxdomain") ->
                FriendlyConnectionError(
                    code = ERR_VPN_DNS,
                    failedStepIndex = 1,
                    titleAr = "تعذر العثور على عنوان السيرفر (DNS)",
                    titleEn = "Cannot Resolve Server Hostname",
                    messageAr = "فشل الهاتف في ترجمة عنوان الـ DDNS أو السيرفر إلى عنوان IP.",
                    messageEn = "Your phone could not resolve the router's DDNS or server hostname.",
                    tipAr = "تأكد من وجود إنترنت على الهاتف، وتأكد أن MikroTik IP Cloud مفعّل على الراوتر.",
                    tipEn = "Check mobile internet connectivity and confirm MikroTik IP Cloud DDNS is enabled.",
                    rawDetail = rawReason
                )

            text.contains("cert") || text.contains("ssl") || text.contains("tls") || text.contains("x509") || text.contains("شهادة") ->
                FriendlyConnectionError(
                    code = ERR_VPN_CERT,
                    failedStepIndex = 2,
                    titleAr = "فشل التحقق من شهادة الأمان (TLS / CA)",
                    titleEn = "Certificate Verification Failed",
                    messageAr = "الشهادة المخزّنة في التطبيق لا تطابق شهادة سيرفر OpenVPN على الراوتر.",
                    messageEn = "The stored CA or client certificate does not match the MikroTik OpenVPN server.",
                    tipAr = "أعد تشغيل «الإعداد التلقائي» وأنت في البيت، أو أعد استيراد أحدث ملف .ovpn.",
                    tipEn = "Re-run Auto-Setup on Home Wi-Fi or re-import the latest .ovpn profile.",
                    rawDetail = rawReason
                )

            text.contains("auth_failed") || text.contains("auth failed") || text.contains("تسجيل الدخول") || text.contains("credentials") ->
                FriendlyConnectionError(
                    code = ERR_VPN_AUTH,
                    failedStepIndex = 2,
                    titleAr = "خطأ في اسم المستخدم أو كلمة مرور الـ VPN",
                    titleEn = "VPN Authentication Failed",
                    messageAr = "رفض سيرفر OpenVPN اسم المستخدم أو كلمة المرور.",
                    messageEn = "The MikroTik OpenVPN server rejected your VPN username or password.",
                    tipAr = "تأكد من إدخال بيانات مستخدم PPP OpenVPN (وليس مستخدم API الخاص بالراوتر).",
                    tipEn = "Double-check your OpenVPN PPP username & password (NOT your MikroTik API password).",
                    rawDetail = rawReason
                )

            text.contains("tun") || text.contains("route") || text.contains("establish") ->
                FriendlyConnectionError(
                    code = ERR_VPN_TUN,
                    failedStepIndex = 3,
                    titleAr = "فشل إنشاء نفق الشبكة (TUN)",
                    titleEn = "Tunnel / Route Setup Failed",
                    messageAr = "تعذر على نظام الأندرويد تفعيل واجهة الـ VPN أو تطبيق المسارات.",
                    messageEn = "Android failed to establish the VPN TUN interface or apply split-tunnel routes.",
                    tipAr = "أغلق أي تطبيق VPN آخر يعمل حاليًا على الهاتف ثم أعد المحاولة.",
                    tipEn = "Disconnect any other active VPN app on your phone and try again.",
                    rawDetail = rawReason
                )

            else ->
                FriendlyConnectionError(
                    code = ERR_VPN_PORT443,
                    failedStepIndex = 1,
                    titleAr = "تعذر الوصول إلى سيرفر VPN (بورت 443)",
                    titleEn = "Cannot Reach VPN Server (Port 443)",
                    messageAr = "انتهت مهلة الاتصال أو تم رفض الاتصال بسيرفر OpenVPN في البيت.",
                    messageEn = "Connection timed out or was refused while connecting to your home OpenVPN server.",
                    tipAr = "تأكد من فتح Port Forward لبورت TCP 443 -> عنوان WAN للمايكروتيك على راوتر الإنترنت (فودافون/WE)، وأن سيرفر OpenVPN شغال.",
                    tipEn = "Check Port Forward TCP 443 -> MikroTik WAN IP on your ISP router and ensure OpenVPN Server is enabled.",
                    rawDetail = rawReason
                )
        }
    }

    fun mapApiError(throwable: Throwable): FriendlyConnectionError {
        val raw = throwable.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            lower.contains("401") || lower.contains("unauthorized") || lower.contains("invalid user") || lower.contains("cannot log in") ->
                FriendlyConnectionError(
                    code = ERR_API_AUTH,
                    failedStepIndex = 2,
                    titleAr = "بيانات مستخدم الـ API غير صحيحة (401)",
                    titleEn = "API Authentication Failed (401)",
                    messageAr = "رفض الراوتر تسجيل الدخول باسم المستخدم أو كلمة المرور.",
                    messageEn = "RouterOS rejected the API username/password or blocked your subnet.",
                    tipAr = "تأكد من اسم المستخدم وكلمة المرور (mikrotek_app)، وتأكد أن حقل Allowed Address يسمح بشبكتك (192.168.88.0/24 و 10.10.20.0/24).",
                    tipEn = "Verify your API username/password and confirm Allowed Address includes your LAN & VPN subnets.",
                    rawDetail = raw
                )

            lower.contains("404") || lower.contains("not found") || lower.contains("rest") && lower.contains("disabled") ->
                FriendlyConnectionError(
                    code = ERR_API_REST_OFF,
                    failedStepIndex = 2,
                    titleAr = "خدمة REST API غير مفعّلة على الراوتر (404)",
                    titleEn = "RouterOS REST API Unavailable (404)",
                    messageAr = "الراوتر لا يستجيب لمسار /rest (قد يكون RouterOS v6 أو خدمة www معطّلة).",
                    messageEn = "The router did not respond on /rest (either RouterOS v6 or www service is disabled).",
                    tipAr = "فعّل خدمة www على RouterOS 7، أو اختر «Native API (بورت 8728)» من الإعدادات المتقدمة.",
                    tipEn = "Enable the www service on RouterOS 7, or switch to Native API (port 8728) in Advanced Settings.",
                    rawDetail = raw
                )

            throwable is SocketTimeoutException || lower.contains("timeout") || lower.contains("timed out") ->
                FriendlyConnectionError(
                    code = ERR_API_TIMEOUT,
                    failedStepIndex = 1,
                    titleAr = "انتهت مهلة الاتصال بالراوتر",
                    titleEn = "Router Connection Timed Out",
                    messageAr = "الراوتر لم يرد في الوقت المحدد على شبكة البيت أو الـ VPN.",
                    messageEn = "The router did not respond in time over Home Wi-Fi or VPN.",
                    tipAr = "إذا كنت بالبيت تأكد من اتصالك بـ Wi-Fi المايكروتيك (192.168.88.1). وإذا كنت خارج البيت شغّل مفتاح VPN أولاً.",
                    tipEn = "If at home, ensure you are on MikroTik Wi-Fi. If away, toggle Built-in VPN ON first.",
                    rawDetail = raw
                )

            throwable is ConnectException || throwable is NoRouteToHostException || throwable is UnknownHostException || lower.contains("failed to connect") || lower.contains("unreachable") ->
                FriendlyConnectionError(
                    code = ERR_API_UNREACHABLE,
                    failedStepIndex = 0,
                    titleAr = "تعذر الوصول إلى الراوتر",
                    titleEn = "Router Unreachable",
                    messageAr = "لا يوجد مسار حالي للوصول إلى عنوان الراوتر المحدد.",
                    messageEn = "Could not reach the configured router address on Wi-Fi or VPN.",
                    tipAr = "تأكد من عنوان الراوتر (الافتراضي 192.168.88.1)، أو شغّل الـ VPN المدمج عند استخدام الـ 4G/5G.",
                    tipEn = "Verify the router IP (default 192.168.88.1) or turn Built-in VPN ON when on 4G/5G.",
                    rawDetail = raw
                )

            else ->
                FriendlyConnectionError(
                    code = ERR_API_UNREACHABLE,
                    failedStepIndex = 2,
                    titleAr = "تعذر الاتصال بالراوتر",
                    titleEn = "Router Connection Failed",
                    messageAr = raw.ifBlank { "حدث خطأ غير متوقع أثناء الاتصال بالراوتر." },
                    messageEn = raw.ifBlank { "Unexpected error while connecting to the router." },
                    tipAr = "تحقق من اتصال Wi-Fi أو VPN وإعدادات الـ API ثم جرّب مرة أخرى.",
                    tipEn = "Check your Wi-Fi or VPN connection and API settings, then retry.",
                    rawDetail = raw
                )
        }
    }
}
