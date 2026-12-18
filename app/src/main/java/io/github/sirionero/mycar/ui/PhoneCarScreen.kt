package io.github.sirionero.mycar.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.mycar.Insets
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.ScreenProjector
import io.github.sirionero.mycar.SessionStatus
import io.github.sirionero.mycar.TouchPoint
import io.github.sirionero.mycar.car.CarEnvironment
import io.github.sirionero.mycar.car.CarServices
import io.github.sirionero.mycar.car.CarUi

/**
 * The car screen on the whole phone, to use myCar from the phone itself (as Gearslip could): always
 * landscape, the system bars hidden, the car UI made at the phone's own size and density so it fills
 * the screen with no black bands. Unlike [CarPreviewScreen] it draws straight into a SurfaceView, so
 * nothing is copied through the CPU per frame. Like the preview it's a second car UI: a car arriving
 * ends it, and so does leaving the phone screen. Back, or the corner button, leaves.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun PhoneCarScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context.activity()
    val view = LocalView.current
    val projector = remember { ScreenProjector(context) }

    val status by SessionStatus.state.collectAsStateWithLifecycle()
    val live = status.phase == SessionStatus.Phase.CONNECTING || status.phase == SessionStatus.Phase.PROJECTING
    LaunchedEffect(live) { if (live) onBack() }
    LifecycleStartEffect(Unit) {
        onStopOrDispose { if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) onBack() }
    }
    BackHandler(onBack = onBack)

    DisposableEffect(activity) {
        val before = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val bars = activity?.let {
            WindowInsetsControllerCompat(it.window, it.window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        view.keepScreenOn = true
        // The last car's margins and size don't apply to the phone: none here, theirs back after.
        val insetsBefore = CarEnvironment.insets.value
        val frameBefore = CarEnvironment.frame.value
        CarEnvironment.setInsets(Insets.NONE)
        CarEnvironment.start(context)
        CarServices.phonePreview = true
        onDispose {
            projector.stop()
            CarServices.phonePreview = false
            CarEnvironment.setInsets(insetsBefore)
            CarEnvironment.setDisplay(frameBefore.width, frameBefore.height, frameBefore.densityDpi)
            view.keepScreenOn = false
            bars?.show(WindowInsetsCompat.Type.systemBars())
            if (before != null) activity.requestedOrientation = before
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        private var running = 0 to 0

                        override fun surfaceCreated(holder: SurfaceHolder) = Unit

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            // Only landscape: the rotation is still on its way when the surface first comes portrait.
                            if (width <= height || running == width to height) return
                            running = width to height
                            val dpi = ctx.resources.displayMetrics.densityDpi
                            MyCarLog.i("phone screen: the car UI at ${width}x$height @ ${dpi}dpi")
                            CarEnvironment.setDisplay(width, height, dpi)
                            projector.start(holder.surface, width, height, dpi, name = "mycar-phone") { CarUi() }
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            running = 0 to 0
                            projector.stop()
                        }
                    })
                    setOnTouchListener { _, event ->
                        projector.dispatchTouch(
                            event.actionMasked.toCarAction(),
                            event.actionIndex,
                            List(event.pointerCount) { i -> TouchPoint(event.getPointerId(i), event.getX(i), event.getY(i)) },
                        )
                        true
                    }
                }
            },
        )
        // The surface takes every touch, so leaving needs a button of its own besides Back.
        FilledTonalIconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
        ) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.preview_leave))
        }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private fun Int.toCarAction(): Int = when (this) {
    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE,
    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL,
    MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP,
    -> this
    else -> MotionEvent.ACTION_CANCEL
}
