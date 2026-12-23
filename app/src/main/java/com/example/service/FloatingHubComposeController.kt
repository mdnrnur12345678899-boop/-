package com.example.service

import android.annotation.SuppressLint
import android.app.Application
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.zIndex
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.RcCreateFbApp
import com.example.data.AgentLockManager
import com.example.data.MusicPlayerEngine
import com.example.data.NoticeManager
import com.example.data.OtpManager
import com.example.ui.components.FloatingDialogHostState
import com.example.ui.components.FloatingDialogOverlayLayer
import com.example.ui.components.LocalFloatingDialogHost
import com.example.ui.components.LocalInFloatingOverlay
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.MainViewModel
import kotlin.math.abs

/**
 * Hosts the FULL RcCreateFbApp (ControlPanel + ModalNavigationDrawer + DrawerContent +
 * BackgroundActiveWebView + AndroidBridge/TwoFaBridge/BgCheckBridge/AutoPpBridge/AutoPageBridge +
 * ALL automation scripts + ALL in-overlay dialogs) inside a draggable, collapsible
 * TYPE_APPLICATION_OVERLAY floating window.
 *
 * When collapsed, the window switches to View.GONE and its lifecycle drops to STARTED (never DESTROYED),
 * keeping WebView sessions, automation timers, OTP sync, and menu state alive even if MainActivity is
 * swiped away from Recents.
 */
internal class FloatingHubComposeController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val overlayWindowType: () -> Int,
    private val onStateChanged: () -> Unit
) {

    private class OverlayOwner :
        LifecycleOwner,
        SavedStateRegistryOwner,
        ViewModelStoreOwner,
        OnBackPressedDispatcherOwner,
        ActivityResultRegistryOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()
        private var backDispatcher: OnBackPressedDispatcher = OnBackPressedDispatcher()

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        override val viewModelStore: ViewModelStore
            get() = store

        override val onBackPressedDispatcher: OnBackPressedDispatcher
            get() = backDispatcher

        override val activityResultRegistry: ActivityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                // System file/permission pickers require an Activity; guide the user cleanly without crashing.
            }
        }

        fun attachFallbackBackHandler(onFallbackBack: () -> Unit) {
            backDispatcher = OnBackPressedDispatcher(onFallbackBack)
        }

        fun init() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }

        fun setResumed(resumed: Boolean) {
            val target = if (resumed) Lifecycle.State.RESUMED else Lifecycle.State.STARTED
            if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED &&
                lifecycleRegistry.currentState != target
            ) {
                lifecycleRegistry.currentState = target
            }
        }

        fun destroy() {
            try {
                if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
                    lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
                }
            } catch (_: Throwable) {}
            try {
                store.clear()
            } catch (_: Throwable) {}
        }
    }

    private var rootView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var owner: OverlayOwner? = null
    private var hubViewModel: MainViewModel? = null
    private val dialogHost = FloatingDialogHostState()

    val isVisible: Boolean
        get() = rootView?.visibility == View.VISIBLE

    val isCreated: Boolean
        get() = rootView != null

    fun toggle() {
        if (isVisible) {
            hide()
        } else {
            show()
        }
    }

    fun show() {
        val existing = rootView
        if (existing != null) {
            existing.visibility = View.VISIBLE
            owner?.setResumed(true)
            hubViewModel?.syncFromPrefs()
            onStateChanged()
            return
        }
        createAndAttach()
        onStateChanged()
    }

    fun hide() {
        val existing = rootView ?: return
        if (existing.visibility != View.GONE) {
            existing.visibility = View.GONE
            owner?.setResumed(false)
            onStateChanged()
        }
    }

    fun destroy() {
        dialogHost.clear()
        val v = rootView
        rootView = null
        params = null
        val oldOwner = owner
        owner = null
        hubViewModel = null
        if (v != null) {
            try {
                windowManager.removeViewImmediate(v)
            } catch (_: Throwable) {
                try {
                    windowManager.removeView(v)
                } catch (_: Throwable) {}
            }
        }
        oldOwner?.destroy()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttach() {
        val app = context.applicationContext as Application
        MusicPlayerEngine.init(app)

        val overlayOwner = OverlayOwner()
        overlayOwner.attachFallbackBackHandler {
            hide()
        }
        overlayOwner.init()
        owner = overlayOwner

        val vm = ViewModelProvider(
            overlayOwner.viewModelStore,
            ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        )[MainViewModel::class.java]
        hubViewModel = vm
        val lockConfig = AgentLockManager.getConfig(app)
        vm.startAgentLockObserver(lockConfig.agentId, lockConfig.adminUid)

        // Register a top-priority back callback to dismiss in-overlay dialogs first
        overlayOwner.onBackPressedDispatcher.addCallback(
            overlayOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!dialogHost.dismissTop()) {
                        isEnabled = false
                        overlayOwner.onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        )

        val dm = context.resources.displayMetrics
        val screenW = dm.widthPixels.coerceAtLeast(dp(320))
        val screenH = dm.heightPixels.coerceAtLeast(dp(540))
        val panelW = (screenW * 0.95f).toInt().coerceAtMost(dp(480))
        val panelH = (screenH * 0.85f).toInt().coerceIn(dp(460), (screenH * 0.90f).toInt())

        val lp = WindowManager.LayoutParams(
            panelW,
            panelH,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenW - panelW) / 2).coerceAtLeast(0)
            y = ((screenH - panelH) / 2).coerceAtLeast(dp(12))
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        params = lp

        val root = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
                if (event?.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    if (dialogHost.dismissTop()) {
                        return true
                    }
                    overlayOwner.onBackPressedDispatcher.onBackPressed()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            isFocusableInTouchMode = true
            clipToOutline = true
            background = GradientDrawable().apply {
                cornerRadius = dpF(16f)
                setColor(0xFF0D0F14.toInt())
                setStroke(dp(1.5f), 0xFF0EA5E9.toInt())
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                elevation = dpF(16f)
            }
        }

        // Attach Jetpack owners on the root view before creating/attaching ComposeView
        root.setViewTreeLifecycleOwner(overlayOwner)
        root.setViewTreeSavedStateRegistryOwner(overlayOwner)
        root.setViewTreeViewModelStoreOwner(overlayOwner)

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Sleek compact draggable chrome bar so the user can move, expand to full app, or hide back to bubble
        val dragBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(4), dp(8), dp(4))
            setBackgroundColor(0xFF111827.toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(30)
            )
        }

        val dotAndTitle = TextView(context).apply {
            text = "●  RC TOOLS Hub  •  Drag"
            setTextColor(0xFF38BDF8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        dragBar.addView(dotAndTitle)

        val fullAppBtn = TextView(context).apply {
            text = "↗ Full"
            setTextColor(0xFFE2E8F0.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(2), dp(8), dp(2))
            background = GradientDrawable().apply {
                cornerRadius = dpF(6f)
                setColor(0xFF1E293B.toInt())
                setStroke(dp(0.8f), 0xFF475569.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(22)
            ).apply { marginEnd = dp(6) }
            setOnClickListener { openFullMainActivity() }
        }
        dragBar.addView(fullAppBtn)

        val collapseBtn = TextView(context).apply {
            text = "—"
            setTextColor(0xFFFCA5A5.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dpF(6f)
                setColor(0xFF3B1520.toInt())
                setStroke(dp(0.8f), 0xFFEF4444.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(22))
            setOnClickListener { hide() }
        }
        dragBar.addView(collapseBtn)

        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        var dragDownX = 0f
        var dragDownY = 0f
        var dragStartX = 0
        var dragStartY = 0
        var isDragging = false
        dragBar.setOnTouchListener { _, event ->
            val currentLp = params ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragDownX = event.rawX
                    dragDownY = event.rawY
                    dragStartX = currentLp.x
                    dragStartY = currentLp.y
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - dragDownX
                    val dy = event.rawY - dragDownY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val metrics = context.resources.displayMetrics
                        val maxX = (metrics.widthPixels - currentLp.width).coerceAtLeast(0)
                        val maxY = (metrics.heightPixels - currentLp.height).coerceAtLeast(0)
                        currentLp.x = (dragStartX + dx.toInt()).coerceIn(0, maxX)
                        currentLp.y = (dragStartY + dy.toInt()).coerceIn(0, maxY)
                        try {
                            windowManager.updateViewLayout(root, currentLp)
                        } catch (_: Throwable) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    isDragging = false
                    true
                }
                else -> false
            }
        }
        column.addView(dragBar)

        val composeView = ComposeView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(overlayOwner)
            setViewTreeSavedStateRegistryOwner(overlayOwner)
            setViewTreeViewModelStoreOwner(overlayOwner)
            setContent {
                val state by vm.uiState.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
                val otpHistory by OtpManager.records.collectAsStateWithLifecycle()
                val notices by NoticeManager.notices.collectAsStateWithLifecycle()
                val unreadNoticeCount by NoticeManager.unreadCount.collectAsStateWithLifecycle()
                val noticeError by NoticeManager.errorStatus.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalInFloatingOverlay provides true,
                    LocalFloatingDialogHost provides dialogHost,
                    LocalActivityResultRegistryOwner provides overlayOwner,
                    LocalOnBackPressedDispatcherOwner provides overlayOwner
                ) {
                    MyApplicationTheme(darkTheme = true) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            RcCreateFbApp(
                                viewModel = vm,
                                state = state,
                                otpHistory = otpHistory,
                                notices = notices,
                                unreadNoticeCount = unreadNoticeCount,
                                noticeError = noticeError,
                                onRequestFileChooser = { callback ->
                                    callback?.onReceiveValue(null)
                                    vm.showToast("↗ ফাইল পিকার ব্যবহার করতে 'Full' চাপুন")
                                    false
                                },
                                onExportCsv = { csvData, filePrefix ->
                                    exportCsvFromOverlay(csvData, filePrefix, vm)
                                },
                                onPickCustomPpFolder = {
                                    vm.showToast("↗ ফোল্ডার নির্বাচন করতে 'Full' চাপুন")
                                },
                                onPickMusicFiles = {
                                    vm.showToast("↗ মিউজিক ফাইল যোগ করতে 'Full' চাপুন")
                                }
                            )
                            FloatingDialogOverlayLayer(
                                host = dialogHost,
                                modifier = Modifier.zIndex(200f)
                            )
                        }
                    }
                }
            }
        }
        column.addView(composeView)
        root.addView(column)

        try {
            windowManager.addView(root, lp)
            rootView = root
            overlayOwner.setResumed(true)
        } catch (_: Throwable) {
            overlayOwner.destroy()
            owner = null
            hubViewModel = null
        }
    }

    private fun openFullMainActivity() {
        try {
            val launch = Intent(context, com.example.MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            }
            var launched = false
            try {
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                PendingIntent.getActivity(context, 4242, launch, flags).send()
                launched = true
            } catch (_: Throwable) {}
            if (!launched) {
                try {
                    context.startActivity(launch)
                    launched = true
                } catch (_: Throwable) {}
            }
            if (launched) {
                hide()
            }
        } catch (_: Throwable) {}
    }

    private fun exportCsvFromOverlay(csvData: String, filePrefix: String, vm: MainViewModel) {
        val safePrefix = filePrefix.ifBlank { "RC_ACCOUNTS" }
        val fileName = "${safePrefix}_${System.currentTimeMillis()}.csv"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/RCFILE")
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(csvData.toByteArray()) }
                    Toast.makeText(
                        context,
                        "🎉 ডাউনলোড সফল!\nপাথ: Downloads/RCFILE/$fileName",
                        Toast.LENGTH_LONG
                    ).show()
                    return
                }
            } catch (_: Throwable) {}
        }
        vm.showToast("↗ CSV সেভ করতে 'Full' চাপুন")
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics
    ).toInt()

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        context.resources.displayMetrics
    ).toInt()

    private fun dpF(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        context.resources.displayMetrics
    )
}
