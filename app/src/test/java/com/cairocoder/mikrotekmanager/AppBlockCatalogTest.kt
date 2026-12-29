package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.AppBlockCatalog
import com.cairocoder.mikrotekmanager.data.DeviceAggregator
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.network.DemoMikroTikClient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBlockCatalogTest {

    @Test
    fun catalogDefinesAllRequiredAppsAndCategories() {
        val expectedApps = listOf("youtube", "tiktok", "facebook", "instagram", "whatsapp", "snapchat", "netflix", "roblox", "gaming")
        expectedApps.forEach { id ->
            val app = AppBlockCatalog.appById(id)
            assertTrue("Missing app $id", app != null)
            assertTrue("App $id must have domains", app!!.domains.isNotEmpty())
            assertTrue("Domains must be single globs", app.domains.all { it.startsWith("*") && !it.contains(",") })
        }

        val expectedCats = listOf("social", "streaming", "gaming_cat", "chat")
        expectedCats.forEach { id ->
            val cat = AppBlockCatalog.categoryById(id)
            assertTrue("Missing category $id", cat != null)
            assertTrue(cat!!.appIds.all { AppBlockCatalog.appById(it) != null })
        }
    }

    @Test
    fun commentTagFormattingAndParsingWorkCleanly() {
        val mac = "aa-bb-cc-dd-ee-ff"
        val ytTag = AppBlockCatalog.appCommentTag(mac, "youtube")
        assertEquals("mikroguard:appblock:AA:BB:CC:DD:EE:FF:youtube", ytTag)
        assertEquals("mikroguard:quicblock:AA:BB:CC:DD:EE:FF", AppBlockCatalog.quicCommentTag(mac))

        val rules = listOf(
            FirewallRule("*1", "forward", "drop", ytTag, false),
            FirewallRule("*2", "forward", "drop", "mikroguard:appblock:AA:BB:CC:DD:EE:FF:tiktok", false),
            FirewallRule("*3", "forward", "drop", "mikroguard:appblock:AA:BB:CC:DD:EE:FF:facebook", true), // disabled
            FirewallRule("*4", "forward", "drop", "mikroguard:appblock:11:22:33:44:55:66:netflix", false), // different MAC
            FirewallRule("*5", "forward", "drop", "mikroguard:quicblock:AA:BB:CC:DD:EE:FF", false)
        )

        val blocked = AppBlockCatalog.parseBlockedAppsForMac(mac, rules)
        assertEquals(setOf("youtube", "tiktok"), blocked)
        assertTrue(AppBlockCatalog.hasQuicRuleForMac(mac, rules))
        assertEquals("محظور: YouTube +1", AppBlockCatalog.formatBlockedSummary(blocked, isArabic = true))
        assertEquals("Blocked: YouTube +1", AppBlockCatalog.formatBlockedSummary(blocked, isArabic = false))
    }

    @Test
    fun findPlaceBeforeRuleIdPlacesAtTopOfForwardBeforeFasttrackAndEstablished() {
        val rules = listOf(
            FirewallRule("*0", "input", "accept", "defconf: accept input", false),
            FirewallRule("*1", "forward", "fasttrack-connection", "defconf: fasttrack", false, connectionState = "established,related"),
            FirewallRule("*2", "forward", "accept", "established,related", false, connectionState = "established,related"),
            FirewallRule("*3", "forward", "drop", "MIKROTEK_REJECTED_DROP", false),
            FirewallRule("*4", "forward", "accept", "MIKROTEK_APPROVED_ACCEPT", false, srcAddressList = "approved_devices"),
            FirewallRule("*5", "forward", "drop", "MIKROTEK_DEFAULT_BLOCK", false)
        )
        assertEquals("*1", AppBlockCatalog.findPlaceBeforeRuleId(rules))
    }

    @Test
    fun appBlockAndQuicLifecycleWorksEndToEndWithDemoClient() = runTest {
        val demo = DemoMikroTikClient()
        val repo = MikroTikRepository(clientFactory = { _, _, _ -> demo })
        val settings = RouterSettings(demoMode = false, password = "test", localHost = "192.168.88.1")

        val snap0 = repo.fetchSnapshot(settings)
        val kidIpad = snap0.devices.first { it.ip == "192.168.88.13" }
        assertTrue(kidIpad.blockedApps.isEmpty())

        // Block YouTube
        repo.toggleDeviceAppBlock(settings, kidIpad, "youtube", block = true)
        val rulesAfterYt = demo.getFirewallRules()
        val ytRules = rulesAfterYt.filter { it.comment == AppBlockCatalog.appCommentTag(kidIpad.macAddress, "youtube") }
        assertEquals(AppBlockCatalog.appById("youtube")!!.domains.size, ytRules.size)
        assertTrue(AppBlockCatalog.hasQuicRuleForMac(kidIpad.macAddress, rulesAfterYt))

        // Verify rule placed before MIKROTEK_APPROVED_ACCEPT (*F3)
        val approvedIdx = rulesAfterYt.indexOfFirst { it.id == "*F3" }
        val firstYtIdx = rulesAfterYt.indexOfFirst { it.comment == AppBlockCatalog.appCommentTag(kidIpad.macAddress, "youtube") }
        assertTrue("App block rule must be before approved accept", firstYtIdx in 0 until approvedIdx)

        // Block Streaming category (YouTube + Netflix + TikTok)
        repo.toggleDeviceCategoryBlock(settings, kidIpad, "streaming", block = true)
        val snapAfterCat = repo.fetchSnapshot(settings)
        val kidAfterCat = snapAfterCat.devices.first { it.ip == "192.168.88.13" }
        assertEquals(setOf("youtube", "netflix", "tiktok"), kidAfterCat.blockedApps)

        // Unblock only YouTube -> QUIC must STILL remain because Netflix & TikTok are blocked
        repo.toggleDeviceAppBlock(settings, kidAfterCat, "youtube", block = false)
        assertTrue(AppBlockCatalog.hasQuicRuleForMac(kidIpad.macAddress, demo.getFirewallRules()))

        // Unblock entire Streaming category -> QUIC rule must be automatically removed!
        repo.toggleDeviceCategoryBlock(settings, kidAfterCat, "streaming", block = false)
        val rulesFinal = demo.getFirewallRules()
        assertFalse(AppBlockCatalog.hasQuicRuleForMac(kidIpad.macAddress, rulesFinal))
        assertTrue(AppBlockCatalog.parseBlockedAppsForMac(kidIpad.macAddress, rulesFinal).isEmpty())
    }

    @Test
    fun aggregatorPopulatesBlockedAppsFromFirewallRules() {
        val leases = listOf(DhcpLease("*1", "192.168.88.50", "CC:B1:1A:00:00:50", "Kids-Phone", "", "bound"))
        val lists = listOf(AddressListEntry("*A1", DeviceAggregator.LIST_APPROVED, "192.168.88.50"))
        val rules = listOf(
            FirewallRule("*R1", "forward", "drop", "mikroguard:appblock:CC:B1:1A:00:00:50:roblox", false),
            FirewallRule("*R2", "forward", "drop", "mikroguard:quicblock:CC:B1:1A:00:00:50", false)
        )
        val snap = DeviceAggregator.buildSnapshot(leases, lists, emptyList(), rules, ActiveRoute.LOCAL, "192.168.88.1")
        assertEquals(setOf("roblox"), snap.devices.first().blockedApps)
    }
}
