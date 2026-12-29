package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.RouterApiBadgeStatus
import com.cairocoder.mikrotekmanager.model.RouterInfo

/**
 * Pure UI policy keeping Settings -> Router Connection status and default accordion state
 * strictly in sync with the top header badge ("Router Ready").
 */
object RouterConnectionUiPolicy {

    fun isConnected(
        badgeStatus: RouterApiBadgeStatus,
        activeRoute: ActiveRoute,
        routerInfo: RouterInfo?
    ): Boolean {
        if (badgeStatus == RouterApiBadgeStatus.READY || badgeStatus == RouterApiBadgeStatus.DEMO) {
            return true
        }
        if (activeRoute != ActiveRoute.DISCONNECTED) {
            return true
        }
        return routerInfo != null
    }

    fun shouldStartExpanded(
        badgeStatus: RouterApiBadgeStatus,
        activeRoute: ActiveRoute,
        routerInfo: RouterInfo?
    ): Boolean = !isConnected(badgeStatus, activeRoute, routerInfo)
}
