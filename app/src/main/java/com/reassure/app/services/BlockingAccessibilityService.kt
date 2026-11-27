package com.reassure.app.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.reassure.app.data.SessionManager
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.ui.blocking.BlockingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Observes window changes and detects when a restricted app or restricted content
 * (Reels / Shorts / Spotlight) becomes visible during an active focus session.
 *
 * This is an architectural hypothesis of how ReGain-like apps implement blocking;
 * it relies on the public AccessibilityService contract and is fragile to UI changes.
 */
class BlockingAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dao by lazy { DatabaseProvider.get(this).dao() }
    private var lastPackage: String? = null
    private var lastBlockMs = 0L

    companion object {
        const val EXTRA_PACKAGE = "pkg"
        const val EXTRA_REASON = "reason"
        private val REEL_PACKAGES = setOf(
            "com.instagram.android", "com.google.android.youtube",
            "com.snapchat.android", "com.facebook.katana"
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) lastPackage = pkg

        val s = SessionManager.current()
        if (!s.running || s.paused) return
        if (System.currentTimeMillis() - lastBlockMs < 2500) return

        scope.launch {
            val blocked = dao.blockedApps().first().filter { it.blocked }.map { it.packageName }
            var reason: String? = null

            if (pkg in blocked) reason = "App blocked during your focus session"
            if (s.strict && pkg in blocked) reason = "Strict mode is active"

            if (REEL_PACKAGES.contains(pkg) && detectShortForm(pkg, rootInActiveWindow)) {
                reason = when (pkg) {
                    "com.google.android.youtube" -> "Shorts are blocked during focus"
                    "com.snapchat.android" -> "Spotlight is blocked during focus"
                    else -> "Reels are blocked during focus"
                }
            }

            if (reason != null) {
                lastBlockMs = System.currentTimeMillis()
                launchBlocking(reason, pkg)
            }
        }
    }

    private fun detectShortForm(pkg: String, root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val keywords = when (pkg) {
            "com.instagram.android" -> listOf("reel", "reels")
            "com.google.android.youtube" -> listOf("shorts", "short")
            "com.snapchat.android" -> listOf("spotlight")
            "com.facebook.katana" -> listOf("reel", "reels")
            else -> emptyList()
        }
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collect(root, nodes, depth = 0)
        val text = nodes.mapNotNull { it.text?.toString() }.joinToString(" ").lowercase()
        val ids = nodes.mapNotNull { it.viewIdResourceName }.joinToString(" ").lowercase()
        return keywords.any { text.contains(it) || ids.contains(it) }
    }

    private fun collect(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (node == null || depth > 12 || out.size > 500) return
        out.add(node)
        for (i in 0 until node.childCount) collect(node.getChild(i), out, depth + 1)
    }

    private fun launchBlocking(reason: String, pkg: String) {
        val i = Intent(this, BlockingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(EXTRA_PACKAGE, pkg)
            putExtra(EXTRA_REASON, reason)
        }
        try { startActivity(i) } catch (_: Exception) {}
    }

    override fun onInterrupt() {}
}