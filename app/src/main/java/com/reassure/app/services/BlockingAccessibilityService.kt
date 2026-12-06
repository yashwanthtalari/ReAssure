package com.reassure.app.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.reassure.app.data.Prefs
import com.reassure.app.data.SessionManager
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.ui.blocking.BlockingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Observes window changes and blocks restricted apps (and, when the user turns
 * it on, short-form feeds) during an active focus session.
 *
 * The short-form check is a best-effort accessibility heuristic; the app-level
 * block is the reliable path.
 */
class BlockingAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dao by lazy { DatabaseProvider.get(this).dao() }
    private val prefs by lazy { Prefs(this) }
    private var lastBlockMs = 0L
    private var blockInFlight = false

    companion object {
        const val EXTRA_PACKAGE = "pkg"
        const val EXTRA_REASON = "reason"
        private const val THROTTLE_MS = 2500L
        private val IGNORED_PACKAGES = setOf(
            "com.android.systemui",
            "android",
            "com.android.settings"
        )
        private val REEL_PACKAGES = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.snapchat.android",
            "com.facebook.katana"
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg in IGNORED_PACKAGES) return
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val session = SessionManager.current()
        if (!session.running || session.paused) return
        if (blockInFlight) return
        val now = System.currentTimeMillis()
        if (now - lastBlockMs < THROTTLE_MS) return

        blockInFlight = true
        scope.launch {
            try {
                val blocked = dao.blockedApps().first()
                    .filter { it.blocked }
                    .map { it.packageName }
                    .toSet()
                val blockShorts = prefs.blockShorts.first()

                var reason: String? = null
                if (pkg in blocked) {
                    reason = if (session.strict) {
                        "Strict mode is active"
                    } else {
                        "App blocked during your focus session"
                    }
                } else if (blockShorts && pkg in REEL_PACKAGES && detectShortForm(pkg, rootInActiveWindow)) {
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
            } finally {
                blockInFlight = false
            }
        }
    }

    private fun detectShortForm(pkg: String, root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val keywords = when (pkg) {
            "com.instagram.android" -> listOf("reel", "reels")
            "com.google.android.youtube" -> listOf("shorts")
            "com.snapchat.android" -> listOf("spotlight")
            "com.facebook.katana" -> listOf("reel", "reels")
            else -> emptyList()
        }
        if (keywords.isEmpty()) return false
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collect(root, nodes, depth = 0)
        val ids = nodes.mapNotNull { it.viewIdResourceName }.joinToString(" ").lowercase()
        // View IDs are far less noisy than free text: a "Shorts" shelf on the
        // YouTube home screen will not match, but the Shorts player will.
        return keywords.any { ids.contains(it) }
    }

    private fun collect(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (node == null || depth > 12 || out.size > 500) return
        out.add(node)
        for (i in 0 until node.childCount) collect(node.getChild(i), out, depth + 1)
    }

    private fun launchBlocking(reason: String, pkg: String) {
        val intent = Intent(this, BlockingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_PACKAGE, pkg)
            putExtra(EXTRA_REASON, reason)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // Some OEMs block background activity starts; the app-level block
            // still applies on the next foreground transition.
        }
    }

    override fun onInterrupt() {}
}
