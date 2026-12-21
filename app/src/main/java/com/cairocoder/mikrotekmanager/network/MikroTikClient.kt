package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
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

    suspend fun addAddressListEntry(list: String, address: String, comment: String)
    suspend fun addAddressListEntryWithTimeout(list: String, address: String, comment: String, timeout: String) {
        addAddressListEntry(list, address, comment)
    }
    suspend fun removeAddressListEntry(entryId: String)

    suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String)
    suspend fun updateSimpleQueue(queueId: String, maxLimit: String? = null, comment: String? = null)
    suspend fun resetSimpleQueueCounters(queueId: String)

    suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean)
    suspend fun addFirewallFilterRule(chain: String, action: String, srcMacAddress: String, time: String, comment: String) {}
    suspend fun removeFirewallFilterRule(ruleId: String) {}
    suspend fun addTlsAppBlockRule(srcAddress: String, tlsHost: String, comment: String, placeBeforeId: String? = null) {}
    suspend fun addQuicDropRule(srcAddress: String, comment: String, placeBeforeId: String? = null) {}
    suspend fun addDotDropRule(srcAddress: String, comment: String, placeBeforeId: String? = null) {}
    suspend fun addSafeDnsNatRule(srcAddress: String, protocol: String, toAddress: String, comment: String) {}
    suspend fun removeNatRule(ruleId: String) {}
    suspend fun rebootRouter() {}
    suspend fun ensureQuotaEnforcerScheduler(name: String, interval: String, scriptSource: String) {}

    suspend fun getSystemScriptSource(name: String): String? = null
    suspend fun upsertSystemScript(name: String, source: String, comment: String = "") {}
    suspend fun hasSystemScheduler(name: String): Boolean = false
    suspend fun ensureSystemScheduler(name: String, interval: String, onEvent: String, comment: String) {}
}
