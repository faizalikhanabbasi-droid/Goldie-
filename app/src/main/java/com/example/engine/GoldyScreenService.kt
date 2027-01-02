package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

data class ScreenElement(
    val index: Int,
    val label: String,
    val viewId: String,
    val className: String,
    val bounds: Rect,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isFocused: Boolean
) {
    fun shortLine(): String = buildString {
        append("[$index] ")
        if (label.isNotBlank()) append("\"$label\" ")
        if (viewId.isNotBlank()) append("id=$viewId ")
        append("(${bounds.centerX()},${bounds.centerY()})")
        val flags = buildList {
            if (isClickable) add("click")
            if (isEditable) add("input")
            if (isFocused) add("focused")
        }
        if (flags.isNotEmpty()) append(" [${flags.joinToString(",")}]")
    }
}

data class ScreenSnapshot(
    val packageName: String,
    val elements: List<ScreenElement>,
    val hasLoadingSpinner: Boolean,
    val hasPermissionDialog: Boolean,
    val hasKeyboardVisible: Boolean,
    val isLocked: Boolean,
    val widthPx: Int,
    val heightPx: Int
) {
    fun toPromptTree(maxLines: Int = 55): String = buildString {
        appendLine("PACKAGE: $packageName")
        appendLine("SCREEN: ${widthPx}x${heightPx} | spinner=$hasLoadingSpinner | permission_popup=$hasPermissionDialog | keyboard=$hasKeyboardVisible")
        elements.take(maxLines).forEach { appendLine(it.shortLine()) }
    }
}

/**
 * Optional, user-enabled AccessibilityService allowing Goldy to observe the active
 * UI accessibility tree (excluding password values), optionally capture an on-demand
 * screenshot (API 30+), and execute single-step touch gestures & navigation actions.
 */
class GoldyScreenService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // On-demand observation only; we do not store background screen events.
    }

    override fun onInterrupt() {
        // Notify agent cancellation hook when interrupted by the OS.
        onUserInterruptListener?.invoke()
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun isDeviceLocked(): Boolean {
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isKeyguardLocked == true
    }

    fun readVisibleScreenText(maxChars: Int = 1200): String {
        val root = rootInActiveWindow ?: return ""
        val sb = StringBuilder()
        collectText(root, sb, maxChars)
        return sb.toString().trim()
    }

    fun observeScreenSnapshot(maxElements: Int = 65): ScreenSnapshot {
        val metrics = resources.displayMetrics
        val root = rootInActiveWindow
        val pkg = root?.packageName?.toString().orEmpty().ifBlank { "unknown" }
        val elements = mutableListOf<ScreenElement>()
        var hasSpinner = false

        if (root != null) {
            collectElements(root, elements, maxElements) { node ->
                val cls = node.className?.toString().orEmpty()
                if (cls.contains("ProgressBar", ignoreCase = true) || cls.contains("CircularProgress", ignoreCase = true)) {
                    hasSpinner = true
                }
            }
        }

        val combinedText = elements.joinToString(" ") { it.label.lowercase() }
        val hasPermissionPopup = pkg.contains("permissioncontroller", ignoreCase = true) ||
            pkg.contains("packageinstaller", ignoreCase = true) ||
            (combinedText.contains("allow") && (combinedText.contains("while using") || combinedText.contains("only this time") || combinedText.contains("don't allow")))

        val hasKeyboard = runCatching {
            windows?.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } == true
        }.getOrDefault(false)

        return ScreenSnapshot(
            packageName = pkg,
            elements = elements,
            hasLoadingSpinner = hasSpinner,
            hasPermissionDialog = hasPermissionPopup,
            hasKeyboardVisible = hasKeyboard,
            isLocked = isDeviceLocked(),
            widthPx = metrics.widthPixels,
            heightPx = metrics.heightPixels
        )
    }

    private fun collectElements(
        node: AccessibilityNodeInfo?,
        out: MutableList<ScreenElement>,
        maxElements: Int,
        onNodeVisit: (AccessibilityNodeInfo) -> Unit
    ) {
        if (node == null || out.size >= maxElements) return
        if (!node.isVisibleToUser) return
        onNodeVisit(node)

        val rect = Rect()
        node.getBoundsInScreen(rect)
        val rawText = if (node.isPassword) "" else node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val label = when {
            rawText.isNotEmpty() -> rawText
            desc.isNotEmpty() -> desc
            else -> ""
        }
        val viewId = node.viewIdResourceName?.substringAfter(":id/")?.trim().orEmpty()
        val cls = node.className?.toString()?.substringAfterLast('.').orEmpty()

        val meaningful = rect.width() > 4 && rect.height() > 4 &&
            (label.isNotEmpty() || node.isClickable || node.isEditable || (viewId.isNotEmpty() && node.isFocusable))
        if (meaningful) {
            out.add(
                ScreenElement(
                    index = out.size + 1,
                    label = label.take(64),
                    viewId = viewId.take(40),
                    className = cls,
                    bounds = rect,
                    isClickable = node.isClickable,
                    isEditable = node.isEditable,
                    isFocused = node.isFocused
                )
            )
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxElements) break
            collectElements(node.getChild(i), out, maxElements, onNodeVisit)
        }
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: StringBuilder, maxChars: Int) {
        if (node == null || out.length >= maxChars) return
        val text = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()
        val value = when {
            !text.isNullOrEmpty() -> text
            !desc.isNullOrEmpty() -> desc
            else -> null
        }
        if (value != null && !node.isPassword) {
            if (out.isNotEmpty()) out.append(" • ")
            out.append(value)
        }
        for (i in 0 until node.childCount) {
            if (out.length >= maxChars) break
            collectText(node.getChild(i), out, maxChars)
        }
    }

    data class ScreenshotCaptureResult(
        val bitmap: Bitmap?,
        val errorCode: Int = 0
    )

    suspend fun captureScreenshotBitmap(): Bitmap? = captureScreenshotWithStatus().bitmap

    suspend fun captureScreenshotWithStatus(): ScreenshotCaptureResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return ScreenshotCaptureResult(null, -1)
        }
        return suspendCancellableCoroutine { cont ->
            try {
                takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(screenshot: ScreenshotResult) {
                            val bmp = runCatching {
                                val hw = Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                                screenshot.hardwareBuffer.close()
                                val soft = hw?.copy(Bitmap.Config.ARGB_8888, false)
                                hw?.recycle()
                                if (soft != null) {
                                    val maxW = 720
                                    if (soft.width > maxW) {
                                        val ratio = maxW.toFloat() / soft.width
                                        val scaled = Bitmap.createScaledBitmap(
                                            soft,
                                            maxW,
                                            (soft.height * ratio).toInt().coerceAtLeast(1),
                                            true
                                        )
                                        soft.recycle()
                                        scaled
                                    } else {
                                        soft
                                    }
                                } else {
                                    null
                                }
                            }.getOrNull()
                            if (cont.isActive) cont.resume(ScreenshotCaptureResult(bmp, 0))
                        }

                        override fun onFailure(errorCode: Int) {
                            // Do not crash or cancel continuous session on ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT (3)
                            if (cont.isActive) cont.resume(ScreenshotCaptureResult(null, errorCode))
                        }
                    }
                )
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(ScreenshotCaptureResult(null, -2))
            }
        }
    }

    fun tapElementByLabelOrId(target: String): Boolean {
        val clean = target.trim()
        if (clean.isEmpty()) return false
        val root = rootInActiveWindow ?: return false
        val matchedNode = findMatchingNode(root, clean) ?: return false
        val clickable = generateSequence(matchedNode) { it.parent }.take(5).firstOrNull { it.isClickable }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        val rect = Rect()
        matchedNode.getBoundsInScreen(rect)
        return if (rect.width() > 0 && rect.height() > 0) {
            tapCoordinates(rect.centerX().toFloat(), rect.centerY().toFloat())
        } else {
            false
        }
    }

    private fun findMatchingNode(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null) return null
        val q = query.lowercase()
        val text = if (!node.isPassword) node.text?.toString()?.trim().orEmpty() else ""
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val viewId = node.viewIdResourceName?.substringAfter(":id/")?.trim().orEmpty()
        if (viewId.equals(query, ignoreCase = true) ||
            text.equals(query, ignoreCase = true) ||
            desc.equals(query, ignoreCase = true)
        ) {
            return node
        }
        for (i in 0 until node.childCount) {
            findMatchingNode(node.getChild(i), query)?.let { return it }
        }
        // Secondary partial match if exact wasn't found at this subtree
        if (text.lowercase().contains(q) || desc.lowercase().contains(q) || viewId.lowercase().contains(q)) {
            return node
        }
        return null
    }

    fun tapCoordinates(x: Float, y: Float): Boolean {
        val safeX = x.coerceIn(1f, (resources.displayMetrics.widthPixels - 1).toFloat())
        val safeY = y.coerceIn(1f, (resources.displayMetrics.heightPixels - 1).toFloat())
        val path = Path().apply { moveTo(safeX, safeY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun longPressCoordinates(x: Float, y: Float): Boolean {
        val safeX = x.coerceIn(1f, (resources.displayMetrics.widthPixels - 1).toFloat())
        val safeY = y.coerceIn(1f, (resources.displayMetrics.heightPixels - 1).toFloat())
        val path = Path().apply { moveTo(safeX, safeY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 620))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun swipeDirection(direction: String, durationMs: Long = 320L): Boolean {
        val metrics = resources.displayMetrics
        val cx = metrics.widthPixels / 2f
        val cy = metrics.heightPixels / 2f
        val (sx, sy, ex, ey) = when (direction.trim().lowercase()) {
            "up", "scroll_down" -> listOf(cx, metrics.heightPixels * 0.78f, cx, metrics.heightPixels * 0.22f)
            "down", "scroll_up" -> listOf(cx, metrics.heightPixels * 0.22f, cx, metrics.heightPixels * 0.78f)
            "left" -> listOf(metrics.widthPixels * 0.85f, cy, metrics.widthPixels * 0.15f, cy)
            "right" -> listOf(metrics.widthPixels * 0.15f, cy, metrics.widthPixels * 0.85f, cy)
            else -> return false
        }
        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun scrollAccessibleNode(scrollDown: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val action = if (scrollDown) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        fun find(node: AccessibilityNodeInfo?): Boolean {
            if (node == null) return false
            if (node.isScrollable && node.performAction(action)) return true
            for (i in 0 until node.childCount) {
                if (find(node.getChild(i))) return true
            }
            return false
        }
        return runCatching { find(root) }.getOrDefault(false)
    }

    fun typeIntoFocusedField(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findEditableNode(root) ?: return false
        target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isFocused) return node
        for (i in 0 until node.childCount) {
            findEditableNode(node.getChild(i))?.let {
                if (it.isFocused) return it
            }
        }
        if (node.isEditable && !node.isPassword) return node
        for (i in 0 until node.childCount) {
            findEditableNode(node.getChild(i))?.let { return it }
        }
        return null
    }

    /** Real multi-swipe scrolling with Accessibility node-scroll fallback for any app. */
    fun performScroll(scrollDown: Boolean, times: Int = 3): Boolean {
        val count = times.coerceIn(1, 6)
        val nodeScrolled = runCatching { scrollAccessibleNode(scrollDown) }.getOrDefault(false)
        val direction = if (scrollDown) "up" else "down"
        var first = false
        for (i in 0 until count) {
            if (i == 0) {
                first = swipeDirection(direction)
            } else {
                Handler(Looper.getMainLooper()).postDelayed({
                    runCatching { swipeDirection(direction) }
                }, i * 260L)
            }
        }
        return nodeScrolled || first
    }

    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun openRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)
    fun openNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
    fun openQuickSettings(): Boolean = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

    fun lockScreen(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    fun takeScreenshot(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            false
        }
    }

    companion object {
        @Volatile
        var instance: GoldyScreenService? = null
            private set

        @Volatile
        var onUserInterruptListener: (() -> Unit)? = null

        val isConnected: Boolean
            get() = instance != null
    }
}
