/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import java.util.UUID
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.action.TabListAction
import mozilla.components.browser.state.selector.findTab
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.TabSessionState
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store

class PrivateTabIsolationMiddleware : Middleware<BrowserState, BrowserAction> {
    override fun invoke(
        store: Store<BrowserState, BrowserAction>,
        next: (BrowserAction) -> Unit,
        action: BrowserAction,
    ) {
        val rewritten =
            when (action) {
                is TabListAction.AddTabAction -> {
                    val tab = isolate(store, action.tab, siblings = emptyList())
                    if (tab === action.tab) action else action.copy(tab = tab)
                }
                is TabListAction.AddMultipleTabsAction -> {
                    val isolated = mutableListOf<TabSessionState>()
                    var changed = false
                    for (tab in action.tabs) {
                        val result = isolate(store, tab, siblings = isolated)
                        if (result !== tab) changed = true
                        isolated.add(result)
                    }
                    if (changed) action.copy(tabs = isolated) else action
                }
                else -> action
            }
        next(rewritten)
    }

    private fun isolate(
        store: Store<BrowserState, BrowserAction>,
        tab: TabSessionState,
        siblings: List<TabSessionState>,
    ): TabSessionState {
        if (!tab.content.private || !tab.contextId.isNullOrEmpty()) {
            return tab
        }
        val parentContextId =
            tab.parentId?.let { parentId ->
                siblings.firstOrNull { it.id == parentId }?.contextId
                    ?: store.state.findTab(parentId)?.contextId
            }
        return tab.copy(contextId = parentContextId ?: UUID.randomUUID().toString())
    }
}
