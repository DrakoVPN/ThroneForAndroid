package io.nekohasekai.sagernet.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.Logs

enum class AppIcon(
    val value: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val preview: Int,
    val aliasClassName: String,
) {
    GRAPHITE("graphite", R.string.app_icon_graphite, R.drawable.ic_app_icon_graphite, "io.nekohasekai.sagernet.ui.MainActivityGraphite"),
    GREEN("green", R.string.app_icon_green, R.drawable.ic_app_icon_green, "io.nekohasekai.sagernet.ui.MainActivityGreen"),
    NAVY("navy", R.string.app_icon_navy, R.drawable.ic_app_icon_navy, "io.nekohasekai.sagernet.ui.MainActivityNavy"),
    RED("red", R.string.app_icon_red, R.drawable.ic_app_icon_red, "io.nekohasekai.sagernet.ui.MainActivityRed"),
    TEAL("teal", R.string.app_icon_teal, R.drawable.ic_app_icon_teal, "io.nekohasekai.sagernet.ui.MainActivityTeal"),
    VIOLET("violet", R.string.app_icon_violet, R.drawable.ic_app_icon_violet, "io.nekohasekai.sagernet.ui.MainActivityViolet");

    companion object {
        fun fromValue(value: String?): AppIcon = entries.firstOrNull { it.value == value } ?: GRAPHITE
    }
}

object AppIconManager {

    fun sync(context: Context) = apply(context, DataStore.appIcon)

    fun apply(context: Context, value: String?) {
        val selected = AppIcon.fromValue(value)
        val packageManager = context.packageManager
        setEnabled(context, packageManager, selected, true)
        for (icon in AppIcon.entries) {
            if (icon != selected) setEnabled(context, packageManager, icon, false)
        }
    }

    private fun setEnabled(
        context: Context,
        packageManager: PackageManager,
        icon: AppIcon,
        enabled: Boolean,
    ) {
        val component = ComponentName(context.packageName, icon.aliasClassName)
        try {
            val state = packageManager.getComponentEnabledSetting(component)
            val isEnabled = when (state) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.GRAPHITE
                else -> false
            }
            if (isEnabled == enabled) return
            packageManager.setComponentEnabledSetting(
                component,
                if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        } catch (e: RuntimeException) {
            Logs.w(e)
        }
    }
}
