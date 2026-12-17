package io.github.sirionero.mycar.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.sirionero.mycar.MyCarActivity
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R

/**
 * The icons myCar can have in the phone's launcher: each one an activity-alias of MyCarActivity in
 * the manifest ([alias]), with its own adaptive icon; Classic is the logo as it always was.
 */
internal enum class AppIcon(val alias: String, @DrawableRes val icon: Int, @StringRes val label: Int) {
    CLASSIC("IconClassic", R.mipmap.ic_launcher, R.string.app_icon_classic),
    BLACK_WHITE("IconBlackWhite", R.mipmap.ic_launcher_bw, R.string.app_icon_black_white),
    WHITE("IconWhite", R.mipmap.ic_launcher_white, R.string.app_icon_white),
    MONOKAI("IconMonokai", R.mipmap.ic_launcher_monokai, R.string.app_icon_monokai),
    ROGER("IconRoger", R.mipmap.ic_launcher_roger, R.string.app_icon_roger),
}

/** The rules, without Android: which aliases to turn on and off, and which icon the phone shows. */
internal object AppIconPlan {
    /** An alias's state as PackageManager keeps it: as the manifest says, or set on or off. */
    enum class State { AS_MANIFEST, ON, OFF }

    /** Only Classic is on in the manifest. */
    fun onInManifest(icon: AppIcon) = icon == AppIcon.CLASSIC

    /**
     * The states for [chosen], in the order to set them: the chosen one first, so the launcher never
     * has a moment without myCar. Each as the manifest has it where that's the state wanted, so a
     * later manifest stays the one that counts.
     */
    fun statesFor(chosen: AppIcon): List<Pair<AppIcon, State>> =
        (listOf(chosen) + AppIcon.entries.filter { it != chosen }).map { icon ->
            val on = icon == chosen
            icon to when {
                on == onInManifest(icon) -> State.AS_MANIFEST
                on -> State.ON
                else -> State.OFF
            }
        }

    /** Whether [icon] is in the launcher with [state]. */
    fun isOn(icon: AppIcon, state: State) = when (state) {
        State.ON -> true
        State.OFF -> false
        State.AS_MANIFEST -> onInManifest(icon)
    }

    /** The icon the launcher shows: the first one on (Classic if, somehow, none is). */
    fun current(states: Map<AppIcon, State>): AppIcon =
        AppIcon.entries.firstOrNull { isOn(it, states[it] ?: State.AS_MANIFEST) } ?: AppIcon.CLASSIC
}

/** The icon in the launcher, read from and set in PackageManager: the aliases are the setting. */
internal object AppIcons {
    private fun component(context: Context, icon: AppIcon) =
        ComponentName(context.packageName, MyCarActivity::class.java.name.substringBeforeLast('.') + "." + icon.alias)

    fun current(context: Context): AppIcon {
        val pm = context.packageManager
        return AppIconPlan.current(
            AppIcon.entries.associateWith { icon ->
                when (pm.getComponentEnabledSetting(component(context, icon))) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> AppIconPlan.State.ON
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> AppIconPlan.State.AS_MANIFEST
                    else -> AppIconPlan.State.OFF
                }
            },
        )
    }

    /**
     * [icon] in the launcher in place of the one there now. DONT_KILL_APP: myCar stays open (an alias
     * turned off doesn't close the screen it opened: Android closes the activities of a component
     * turned off, and MyCarActivity's is MyCarActivity's own name). The launcher may take a moment.
     */
    fun set(context: Context, icon: AppIcon) {
        val pm = context.packageManager
        for ((each, state) in AppIconPlan.statesFor(icon)) {
            pm.setComponentEnabledSetting(
                component(context, each),
                when (state) {
                    AppIconPlan.State.AS_MANIFEST -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                    AppIconPlan.State.ON -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    AppIconPlan.State.OFF -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                },
                PackageManager.DONT_KILL_APP,
            )
        }
        MyCarLog.i("app icon: ${icon.name.lowercase()}")
    }
}
