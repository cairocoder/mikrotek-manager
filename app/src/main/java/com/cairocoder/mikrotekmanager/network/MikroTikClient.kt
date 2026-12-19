package com.cairocoder.mikrotekmanager.network

import com.cairocoder.mikrotekmanager.model.AddressListEntry
import com.cairocoder.mikrotekmanager.model.DhcpLease
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.SimpleQueueEntry

interface MikroTikClient {
    suspend fun getRouterInfo(): RouterInfo
    suspend fun getDhcpLeases(): List<DhcpLease>
    suspend fun getAddressLists(): List<AddressListEntry>
    suspend fun getSimpleQueues(): List<SimpleQueueEntry>
    suspend fun getFirewallRules(): List<FirewallRule>

    suspend fun makeLeaseStatic(leaseId: String)
    suspend fun updateLeaseComment(leaseId: String, comment: String)

    suspend fun addAddressListEntry(list: String, address: String, comment: String)
    suspend fun removeAddressListEntry(entryId: String)

    suspend fun addSimpleQueue(name: String, target: String, maxLimit: String, comment: String)
    suspend fun updateSimpleQueue(queueId: String, maxLimit: String? = null, comment: String? = null)
    suspend fun resetSimpleQueueCounters(queueId: String)

    suspend fun setFirewallRuleDisabled(ruleId: String, disabled: Boolean)
}
