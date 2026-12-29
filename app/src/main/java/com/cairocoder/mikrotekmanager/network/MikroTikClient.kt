package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.DnsCacheEntry
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.NatRule
import com.cairocoder.mikrotekmanager.model.NeighborEntry
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry

interface MikroTikClient {
    suspend fun getRouterInfo(): RouterInfo
    suspend fun getDhcpLeases(): List<DhcpLease>
    suspend fun getAddressLists(): List<AddressListEntry>
    suspend fun getSimpleQueues(): List<SimpleQueueEntry>
    suspend fun getFirewallRules(): List<FirewallRule>
    suspend fun getNeighbors(): List<NeighborEntry> = emptyList()
    suspend fun getNatRules(): List<NatRule> = emptyList()
    suspend fun getRouterHealth(): Pair<Int?, String> = null to ""

    suspend fun makeLeaseStatic(leaseId: String)
    suspend fun updateLeaseComment(leaseId: String, comment: String)
    suspend fun setLeaseBlockAccess(leaseId: String, blockAccess: Boolean) {}

    suspend fun addAddressListEntry(list: String, address: String, comment: String)
    suspend fun addAddressListEntryWithTimeout(list: String, address: String, comment: String, timeout: String) {
        addAddressListEntry(list, address, comment)
    }
    suspend fun removeAddressListEntry(entryId: String)

    suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String)
    suspend fun updateSimpleQueue(queueId: String, maxLimit: String? = null, comment: String? = null)
    suspend fun resetSimpleQueueCounters(queueId: String)

    suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean)
    suspend fun addFirewallFilterRule(
        chain: String,
        action: String,
        srcMacAddress: String,
        time: String,
        comment: String,
        placeBeforeId: String? = null
    ) {}
    suspend fun removeFirewallFilterRule(ruleId: String) {}
    suspend fun getFirewallRawRules(): List<FirewallRule> = emptyList()
    suspend fun addFirewallRawDropAddressListRule(
        chain: String,
        listField: String,
        listName: String,
        comment: String,
        placeBeforeId: String? = null
    ) {}
    suspend fun addFirewallFilterDropAddressListRule(
        listField: String,
        listName: String,
        comment: String,
        placeBeforeId: String? = null
    ) {}
    suspend fun removeFirewallRawRule(ruleId: String) {}
    suspend fun addFirewallRawDropMacRule(
        chain: String,
        srcMacAddress: String,
        comment: String,
        placeBeforeId: String? = null
    ) {}
    suspend fun getIpv6FirewallRawRules(): List<FirewallRule> = emptyList()
    suspend fun addIpv6FirewallRawDropMacRule(
        chain: String,
        srcMacAddress: String,
        comment: String,
        placeBeforeId: String? = null
    ) {}
    suspend fun removeIpv6FirewallRawRule(ruleId: String) {}
    suspend fun removeFirewallConnectionsForIp(ip: String): Int = 0
    suspend fun removeIpv6FirewallConnectionsForIp(ip: String): Int = 0
    suspend fun addTlsAppBlockRule(srcAddress: String, tlsHost: String, comment: String, placeBeforeId: String? = null) {}
    suspend fun addQuicDropRule(srcAddress: String, comment: String, placeBeforeId: String? = null) {}
    suspend fun addDotDropRule(srcAddress: String, comment: String, placeBeforeId: String? = null) {}
    suspend fun addSafeDnsNatRule(srcAddress: String, protocol: String, toAddress: String, comment: String) {}

    /**
     * Router-wide Safe DNS dstnat rule (v1.9.3): matches a whole LAN subnet as src-address and
     * excludes traffic already destined to the Safe DNS resolver (dst-address=!<resolver>) so it never loops.
     */
    suspend fun addHomeWideSafeDnsNatRule(
        srcSubnet: String,
        protocol: String,
        toAddress: String,
        comment: String,
        dstAddressNot: String = "!$toAddress"
    ) {
        addSafeDnsNatRule(srcSubnet, protocol, toAddress, comment)
    }
    suspend fun removeNatRule(ruleId: String) {}
    suspend fun rebootRouter() {}
    suspend fun ensureQuotaEnforcerScheduler(name: String, interval: String, scriptSource: String) {}

    suspend fun getSystemScriptSource(name: String): String? = null
    suspend fun upsertSystemScript(name: String, source: String, comment: String = "") {}
    suspend fun hasSystemScheduler(name: String): Boolean = false
    suspend fun ensureSystemScheduler(name: String, interval: String, onEvent: String, comment: String) {}

    // Deep Traffic Analytics (v2.0.0) — MikroTik Traffic Flow (NetFlow v9) & DNS Cache
    suspend fun getTrafficFlowConfig(): Map<String, String> = emptyMap()
    suspend fun setTrafficFlowConfig(
        enabled: Boolean,
        interfaces: String = "all",
        activeTimeout: String = "1m",
        inactiveTimeout: String = "15s",
        cacheEntries: String = "4k"
    ) {}
    suspend fun getTrafficFlowTargets(): List<Map<String, String>> = emptyList()
    suspend fun addTrafficFlowTarget(dstAddress: String, port: Int, version: String = "9") {}
    suspend fun updateTrafficFlowTarget(
        targetId: String,
        dstAddress: String,
        port: Int,
        version: String = "9",
        disabled: Boolean = false
    ) {}
    suspend fun removeTrafficFlowTarget(targetId: String) {}
    suspend fun getDnsCacheEntries(): List<DnsCacheEntry> = emptyList()

    // v2.0.2: stable hardware identity used for zero-config cloud auto-registration
    suspend fun getRouterHardwareIdentity(): com.cairocoder.mikrotekmanager.model.RouterHardwareIdentity =
        com.cairocoder.mikrotekmanager.model.RouterHardwareIdentity()
}
