package com.midey.outreachlab.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.midey.outreachlab.MainActivity
import com.midey.outreachlab.R
import com.midey.outreachlab.accessibility.AutoClickEngine
import com.midey.outreachlab.accessibility.EnginePlayState
import com.midey.outreachlab.accessibility.EngineStatus
import com.midey.outreachlab.accessibility.GmailDetection
import com.midey.outreachlab.accessibility.PasteController
import com.midey.outreachlab.accessibility.PasteResult
import com.midey.outreachlab.data.AutoClickPrefs
import com.midey.outreachlab.data.FlowStepType
import kotlin.math.abs

class FloatingButtonService : Service() {

    private data class TargetMarkerHolder(
        val stepId: String,
        val clickOrdinal: Int,
        val view: View,
        val params: WindowManager.LayoutParams
    )

    private var windowManager: WindowManager? = null
    private var barView: View? = null
    private var barParams: WindowManager.LayoutParams? = null
    private val targetMarkers = mutableListOf<TargetMarkerHolder>()

    private var targetsVisible = false
    private var markerSizePx: Int = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    private val gmailListener: (Boolean) -> Unit = { isGmailActive ->
        updateAllOverlayVisibilities(isGmailActive)
    }

    private val engineListener: (EngineStatus) -> Unit = { status ->
        renderEngineStatus(status)
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        markerSizePx = (44 * resources.displayMetrics.density).toInt()
        createNotificationChannel()
        startForegroundCompat()

        if (!Settings.canDrawOverlays(this)) {
            AutoClickPrefs.setServiceEnabled(this, false)
            Toast.makeText(this, "Overlay permission required", Toast.LENGTH_SHORT).show()
            stopSelf()
            return
        }

        attachBarOverlay()
        GmailDetection.addListener(gmailListener)
        AutoClickEngine.addStatusListener(engineListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                AutoClickEngine.stop()
                AutoClickPrefs.setServiceEnabled(this, false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REFRESH, ACTION_SYNC -> {
                if (!Settings.canDrawOverlays(this)) {
                    AutoClickEngine.stop()
                    AutoClickPrefs.setServiceEnabled(this, false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (barView == null) {
                    attachBarOverlay()
                }
                syncFloatingMenuWithSavedConfig(showToast = intent?.action == ACTION_SYNC)
            }
            ACTION_RESET_POSITION -> {
                AutoClickPrefs.resetOverlayPosition(this)
                val (screenW, screenH) = currentScreenBounds()
                val marginPx = (12 * resources.displayMetrics.density).toInt()
                val lp = barParams
                val view = barView
                if (lp != null && view != null) {
                    val estW = view.width.takeIf { it > 0 } ?: markerSizePx
                    val estH = view.height.takeIf { it > 0 } ?: markerSizePx
                    lp.x = (screenW - estW - marginPx).coerceAtLeast(0)
                    lp.y = (screenH / 2 - estH / 2).coerceAtLeast(0)
                    runCatching { windowManager?.updateViewLayout(view, lp) }
                    view.visibility = View.VISIBLE
                }
            }
            ACTION_SHOW_TARGETS -> {
                targetsVisible = true
                rebuildTargetMarkersFromConfig()
                updateAllOverlayVisibilities(GmailDetection.isGmailActive)
                val count = targetMarkers.size
                val msg = if (count == 0) {
                    "No Click steps in flow chart — add one in Settings"
                } else {
                    "Drag target circle(s) 1..$count into place"
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val (maxW, maxH) = currentScreenBounds()
        barParams?.let { lp ->
            val v = barView ?: return@let
            val vw = v.width.takeIf { it > 0 } ?: markerSizePx
            val vh = v.height.takeIf { it > 0 } ?: markerSizePx
            lp.x = lp.x.coerceIn(0, (maxW - vw).coerceAtLeast(0))
            lp.y = lp.y.coerceIn(0, (maxH - vh).coerceAtLeast(0))
            runCatching { windowManager?.updateViewLayout(v, lp) }
        }
        if (targetsVisible) {
            rebuildTargetMarkersFromConfig()
        }
    }

    override fun onDestroy() {
        AutoClickEngine.stop()
        AutoClickEngine.removeStatusListener(engineListener)
        GmailDetection.removeListener(gmailListener)
        mainHandler.removeCallbacksAndMessages(null)
        detachView(barView)
        clearTargetMarkers()
        barView = null
        barParams = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun detachView(v: View?) {
        v?.let { runCatching { windowManager?.removeView(it) } }
    }

    private fun clearTargetMarkers() {
        targetMarkers.forEach { detachView(it.view) }
        targetMarkers.clear()
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Outreach Lab Floating Assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the one-tap paste and auto-clicker bar active."
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingButtonService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_paste)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Floating Paste & Auto-Clicker active")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun buildOverlayLayoutParams(width: Int, height: Int, x: Int, y: Int, touchable: Boolean = true): WindowManager.LayoutParams {
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!touchable) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return WindowManager.LayoutParams(width, height, windowType, flags, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
        }
    }

    @SuppressLint("InflateParams")
    private fun attachBarOverlay() {
        val view = LayoutInflater.from(this).inflate(R.layout.overlay_control_bar, null)
        val cfg = AutoClickPrefs.getAutoClickConfig(this)
        val (screenW, screenH) = currentScreenBounds()
        val density = resources.displayMetrics.density
        val estWidthPx = if (cfg.autoClickerBarEnabled && !cfg.barCollapsed) (276 * density).toInt() else (cfg.buttonSizeDp * density).toInt()
        val marginPx = (12 * density).toInt()
        val defX = (screenW - estWidthPx - marginPx).coerceAtLeast(0)
        val defY = (screenH / 2 - (cfg.buttonSizeDp * density).toInt() / 2).coerceAtLeast(0)
        val (savedX, savedY) = AutoClickPrefs.getOverlayPosition(this, defX, defY)

        val params = buildOverlayLayoutParams(
            width = WindowManager.LayoutParams.WRAP_CONTENT,
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            x = savedX.coerceIn(0, (screenW - estWidthPx).coerceAtLeast(0)),
            y = savedY.coerceIn(0, (screenH - (cfg.buttonSizeDp * density).toInt()).coerceAtLeast(0))
        )

        val btnPaste = view.findViewById<View>(R.id.btnFloatingPaste)
        val btnPlayPause = view.findViewById<ImageButton>(R.id.btnPlayPause)
        val btnStop = view.findViewById<ImageButton>(R.id.btnStop)
        val btnToggleTargets = view.findViewById<ImageButton>(R.id.btnToggleTargets)
        val btnSync = view.findViewById<ImageButton>(R.id.btnSync)
        val statusStack = view.findViewById<View>(R.id.statusStack)
        val dragHandle = view.findViewById<View>(R.id.tvDragHandle)

        attachBarChildTouch(
            child = btnPaste,
            rootView = view,
            params = params,
            onTap = {
                playTapFeedback(btnPaste)
                handleSinglePasteTap()
            },
            onLongPress = {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                playTapFeedback(btnPaste)
                toggleBarCollapsed()
            }
        )
        attachBarChildTouch(btnPlayPause, view, params, onTap = {
            playTapFeedback(btnPlayPause)
            handlePlayPauseTap()
        })
        attachBarChildTouch(btnStop, view, params, onTap = {
            playTapFeedback(btnStop)
            AutoClickEngine.stop("Stopped")
        })
        attachBarChildTouch(btnToggleTargets, view, params, onTap = {
            playTapFeedback(btnToggleTargets)
            toggleTargetsOverlay()
        })
        attachBarChildTouch(btnSync, view, params, onTap = {
            playTapFeedback(btnSync)
            syncFloatingMenuWithSavedConfig(showToast = true)
        })
        attachBarChildTouch(statusStack, view, params, onTap = {
            playTapFeedback(statusStack)
            syncFloatingMenuWithSavedConfig(showToast = true)
        })
        attachBarChildTouch(dragHandle, view, params, onTap = null)

        barView = view
        barParams = params
        applyCustomizationToBar()

        val shouldShow = AutoClickPrefs.isAlwaysShowOverlay(this) || GmailDetection.isGmailActive
        view.visibility = if (shouldShow) View.VISIBLE else View.GONE

        runCatching {
            windowManager?.addView(view, params)
        }.onFailure { err ->
            barView = null
            barParams = null
            AutoClickPrefs.setServiceEnabled(this, false)
            Toast.makeText(
                this,
                "Cannot display floating button (check 'Display pop-up window' permission): ${err.message}",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBarChildTouch(
        child: View,
        rootView: View,
        params: WindowManager.LayoutParams,
        onTap: (() -> Unit)?,
        onLongPress: (() -> Unit)? = null
    ) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        var longPressed = false
        var longPressRunnable: Runnable? = null

        child.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    longPressed = false
                    if (onLongPress != null) {
                        val r = Runnable {
                            if (!dragging) {
                                longPressed = true
                                onLongPress()
                            }
                        }
                        longPressRunnable = r
                        mainHandler.postDelayed(r, longPressTimeout)
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                        longPressRunnable?.let { mainHandler.removeCallbacks(it) }
                    }
                    if (dragging && !longPressed) {
                        val (maxW, maxH) = currentScreenBounds()
                        val vw = rootView.width.coerceAtLeast(markerSizePx)
                        val vh = rootView.height.coerceAtLeast(markerSizePx)
                        params.x = (startX + dx).coerceIn(0, (maxW - vw).coerceAtLeast(0))
                        params.y = (startY + dy).coerceIn(0, (maxH - vh).coerceAtLeast(0))
                        runCatching { windowManager?.updateViewLayout(rootView, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    longPressRunnable?.let { mainHandler.removeCallbacks(it) }
                    longPressRunnable = null
                    if (dragging) {
                        AutoClickPrefs.saveOverlayPosition(this, params.x, params.y)
                    } else if (!longPressed && event.actionMasked == MotionEvent.ACTION_UP) {
                        onTap?.invoke()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleBarCollapsed() {
        val cur = AutoClickPrefs.getAutoClickConfig(this)
        if (!cur.autoClickerBarEnabled) {
            Toast.makeText(this, "Enable Play/Pause bar in Settings to expand controls", Toast.LENGTH_SHORT).show()
            return
        }
        val next = cur.copy(barCollapsed = !cur.barCollapsed)
        AutoClickPrefs.saveAutoClickConfig(this, next)
        applyCustomizationToBar()
        val msg = if (next.barCollapsed) "Controls collapsed — long-press Paste circle to expand" else "Controls expanded"
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun applyCustomizationToBar() {
        val view = barView ?: return
        val cfg = AutoClickPrefs.getAutoClickConfig(this)
        val density = resources.displayMetrics.density
        val sizePx = (cfg.buttonSizeDp * density).toInt()

        val barRoot = view.findViewById<View>(R.id.barRoot)
        val btnPaste = view.findViewById<View>(R.id.btnFloatingPaste)
        val controls = view.findViewById<LinearLayout>(R.id.autoClickerControls)

        btnPaste.layoutParams = btnPaste.layoutParams.apply {
            width = sizePx
            height = sizePx
        }
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(cfg.buttonColor.fillHex))
            setStroke((1.5f * density).toInt().coerceAtLeast(2), Color.parseColor(cfg.buttonColor.strokeHex))
        }
        btnPaste.background = bg

        val showControls = cfg.autoClickerBarEnabled && !cfg.barCollapsed
        controls.visibility = if (showControls) View.VISIBLE else View.GONE
        if (showControls) {
            barRoot.setBackgroundResource(R.drawable.bar_pill_bg)
            val pad = (4 * density).toInt()
            barRoot.setPadding(pad, pad, pad, pad)
        } else {
            barRoot.background = null
            barRoot.setPadding(0, 0, 0, 0)
        }

        view.alpha = (cfg.buttonOpacityPercent / 100f).coerceIn(0.3f, 1.0f)
        updateDurationBadge(cfg.formatWaitSummary())
        barParams?.let { lp ->
            runCatching { windowManager?.updateViewLayout(view, lp) }
        }
    }

    private fun updateDurationBadge(waitSummary: String) {
        val tvDuration = barView?.findViewById<TextView>(R.id.tvDurationBadge) ?: return
        tvDuration.text = waitSummary
    }

    private fun syncFloatingMenuWithSavedConfig(showToast: Boolean) {
        val cfg = AutoClickEngine.syncSavedConfig(this)
        applyCustomizationToBar()
        if (targetsVisible) {
            rebuildTargetMarkersFromConfig()
        }
        renderEngineStatus(AutoClickEngine.status)
        if (showToast) {
            val repeats = if (cfg.repeatCount == 0) "∞" else "${cfg.repeatCount}x"
            Toast.makeText(this, "Synced menu: ${cfg.formatWaitSummary()} ($repeats)", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleTargetsOverlay() {
        targetsVisible = !targetsVisible
        if (targetsVisible) {
            rebuildTargetMarkersFromConfig()
            val count = targetMarkers.size
            if (count == 0) {
                Toast.makeText(this, "No Click steps in flow chart — add one in Settings", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Drag circle(s) 1..$count into place, then tap ▶ Play", Toast.LENGTH_SHORT).show()
            }
        }
        updateAllOverlayVisibilities(GmailDetection.isGmailActive)
    }

    @SuppressLint("InflateParams")
    private fun rebuildTargetMarkersFromConfig() {
        clearTargetMarkers()
        val cfg = AutoClickPrefs.getAutoClickConfig(this)
        val clickSteps = cfg.steps.filter { it.type == FlowStepType.CLICK }
        val (screenW, screenH) = currentScreenBounds()
        val isPlaying = AutoClickEngine.status.playState == EnginePlayState.PLAYING
        val density = resources.displayMetrics.density
        val colors = listOf("#0EA5E9", "#F59E0B", "#10B981", "#8B5CF6", "#EC4899")

        clickSteps.forEachIndexed { idx, step ->
            val ord = idx + 1
            val v = LayoutInflater.from(this).inflate(R.layout.overlay_target_marker, null)
            val strokeHex = colors[idx % colors.size]
            val ringBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#44" + strokeHex.removePrefix("#")))
                setStroke((2.5f * density).toInt().coerceAtLeast(3), Color.parseColor(strokeHex))
            }
            v.background = ringBg
            v.findViewById<TextView>(R.id.tvTargetNumber).text = ord.toString()

            val xPos = (step.x.toInt() - markerSizePx / 2).coerceIn(0, (screenW - markerSizePx).coerceAtLeast(0))
            val yPos = (step.y.toInt() - markerSizePx / 2).coerceIn(0, (screenH - markerSizePx).coerceAtLeast(0))
            val lp = buildOverlayLayoutParams(markerSizePx, markerSizePx, xPos, yPos, touchable = !isPlaying)
            attachTargetDrag(v, lp, step.id)

            targetMarkers.add(TargetMarkerHolder(step.id, ord, v, lp))
            runCatching { windowManager?.addView(v, lp) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTargetDrag(
        marker: View,
        params: WindowManager.LayoutParams,
        stepId: String
    ) {
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0

        marker.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val (maxW, maxH) = currentScreenBounds()
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    params.x = (startX + dx).coerceIn(0, (maxW - markerSizePx).coerceAtLeast(0))
                    params.y = (startY + dy).coerceIn(0, (maxH - markerSizePx).coerceAtLeast(0))
                    runCatching { windowManager?.updateViewLayout(v, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val loc = IntArray(2)
                    v.getLocationOnScreen(loc)
                    val halfW = if (v.width > 0) v.width / 2f else markerSizePx / 2f
                    val halfH = if (v.height > 0) v.height / 2f else markerSizePx / 2f
                    val centerX = loc[0] + halfW
                    val centerY = loc[1] + halfH
                    val cur = AutoClickPrefs.getAutoClickConfig(this)
                    val updatedSteps = cur.steps.map { s ->
                        if (s.id == stepId) s.copy(x = centerX, y = centerY) else s
                    }
                    AutoClickPrefs.saveAutoClickConfig(this, cur.copy(steps = updatedSteps))
                    true
                }
                else -> false
            }
        }
    }

    private fun updateAllOverlayVisibilities(gmailActive: Boolean) {
        if (!Settings.canDrawOverlays(this)) {
            AutoClickEngine.stop()
            AutoClickPrefs.setServiceEnabled(this, false)
            stopSelf()
            return
        }
        val showBase = AutoClickPrefs.isAlwaysShowOverlay(this) || gmailActive
        barView?.visibility = if (showBase) View.VISIBLE else View.GONE

        val isPlaying = AutoClickEngine.status.playState == EnginePlayState.PLAYING
        for (holder in targetMarkers) {
            updateMarkerWindowState(holder.view, holder.params, showBase && targetsVisible, isPlaying)
        }
    }

    private fun updateMarkerWindowState(
        view: View,
        params: WindowManager.LayoutParams,
        visible: Boolean,
        isPlaying: Boolean
    ) {
        view.visibility = if (visible) View.VISIBLE else View.GONE
        val desiredFlags = if (isPlaying) {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        }
        if (desiredFlags != params.flags) {
            params.flags = desiredFlags
            view.alpha = if (isPlaying) 0.45f else 1.0f
            runCatching { windowManager?.updateViewLayout(view, params) }
        } else {
            view.alpha = if (isPlaying) 0.45f else 1.0f
        }
    }

    private fun renderEngineStatus(status: EngineStatus) {
        val view = barView ?: return
        val btnPlayPause = view.findViewById<ImageButton>(R.id.btnPlayPause)
        val tvBadge = view.findViewById<TextView>(R.id.tvCycleBadge)
        val cfg = AutoClickPrefs.getAutoClickConfig(this)
        updateDurationBadge(cfg.formatWaitSummary())

        when (status.playState) {
            EnginePlayState.PLAYING -> {
                btnPlayPause.setImageResource(R.drawable.ic_pause)
                val tot = if (status.totalCycles == 0) "∞" else status.totalCycles.toString()
                tvBadge.text = "${status.currentCycle}/$tot"
                tvBadge.setTextColor(Color.parseColor("#38BDF8"))
            }
            EnginePlayState.PAUSED -> {
                btnPlayPause.setImageResource(R.drawable.ic_play)
                val tot = if (status.totalCycles == 0) "∞" else status.totalCycles.toString()
                tvBadge.text = "⏸ ${status.currentCycle}/$tot"
                tvBadge.setTextColor(Color.parseColor("#FBBF24"))
            }
            EnginePlayState.STOPPED -> {
                btnPlayPause.setImageResource(R.drawable.ic_play)
                val tot = if (status.totalCycles == 0) "∞" else status.totalCycles.toString()
                tvBadge.text = "0/$tot"
                tvBadge.setTextColor(Color.parseColor("#E2E8F0"))
            }
        }
        updateAllOverlayVisibilities(GmailDetection.isGmailActive)
    }

    private fun handleSinglePasteTap() {
        PasteController.performPasteAsync(this) { res ->
            when (res) {
                is PasteResult.Success -> Toast.makeText(this, "Pasted", Toast.LENGTH_SHORT).show()
                is PasteResult.Failure -> {
                    if (!res.reason.startsWith("Hold on")) {
                        Toast.makeText(this, res.reason, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun handlePlayPauseTap() {
        when (AutoClickEngine.status.playState) {
            EnginePlayState.PLAYING -> AutoClickEngine.pause()
            EnginePlayState.PAUSED, EnginePlayState.STOPPED -> {
                AutoClickEngine.startOrResume(this)
                if (AutoClickEngine.status.playState == EnginePlayState.STOPPED &&
                    AutoClickEngine.status.lastMessage.isNotBlank()
                ) {
                    Toast.makeText(this, AutoClickEngine.status.lastMessage, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun playTapFeedback(view: View) {
        view.animate()
            .scaleX(0.86f)
            .scaleY(0.86f)
            .setDuration(75L)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
            }
            .start()
    }

    private fun currentScreenBounds(): Pair<Int, Int> {
        val wm = windowManager ?: return 1080 to 2200
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }
    }

    companion object {
        private const val CHANNEL_ID = "outreach_floating_paste"
        private const val NOTIF_ID = 2505
        const val ACTION_STOP = "com.midey.outreachlab.ACTION_STOP_FLOATING"
        const val ACTION_REFRESH = "com.midey.outreachlab.ACTION_REFRESH_FLOATING"
        const val ACTION_SYNC = "com.midey.outreachlab.ACTION_SYNC_FLOATING"
        const val ACTION_RESET_POSITION = "com.midey.outreachlab.ACTION_RESET_FLOATING_POS"
        const val ACTION_SHOW_TARGETS = "com.midey.outreachlab.ACTION_SHOW_FLOATING_TARGETS"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, FloatingButtonService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun refresh(context: Context) {
            if (!isRunning) return
            context.startService(Intent(context, FloatingButtonService::class.java).setAction(ACTION_REFRESH))
        }

        fun sync(context: Context) {
            if (!isRunning) return
            context.startService(Intent(context, FloatingButtonService::class.java).setAction(ACTION_SYNC))
        }

        fun showTargetsOnScreen(context: Context) {
            val intent = Intent(context, FloatingButtonService::class.java).setAction(ACTION_SHOW_TARGETS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun resetPosition(context: Context) {
            AutoClickPrefs.resetOverlayPosition(context)
            if (isRunning) {
                context.startService(Intent(context, FloatingButtonService::class.java).setAction(ACTION_RESET_POSITION))
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingButtonService::class.java))
        }
    }
}
