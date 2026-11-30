package com.chiezy.filemanager.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Dynamically switches the home screen launcher icon between the standard Filate icon
 * and the Pro-badged icon when the user has an active subscription.
 */
object AppIconManager {

    private const val ALIAS_DEFAULT = "com.chiezy.filemanager.LauncherDefault"
    private const val ALIAS_PRO = "com.chiezy.filemanager.LauncherPro"

    fun syncProIcon(context: Context, isPro: Boolean) {
        try {
            val pm = context.packageManager
            val defaultComponent = ComponentName(context, ALIAS_DEFAULT)
            val proComponent = ComponentName(context, ALIAS_PRO)

            val desiredDefaultState = if (isPro) {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
            val desiredProState = if (isPro) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }

            val currentDefaultState = pm.getComponentEnabledSetting(defaultComponent)
            val currentProState = pm.getComponentEnabledSetting(proComponent)

            val defaultMatches = currentDefaultState == desiredDefaultState ||
                (!isPro && currentDefaultState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            val proMatches = currentProState == desiredProState ||
                (!isPro && currentProState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)

            if (defaultMatches && proMatches) return

            if (isPro) {
                pm.setComponentEnabledSetting(
                    proComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    defaultComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            } else {
                pm.setComponentEnabledSetting(
                    defaultComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    proComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } catch (e: Exception) {
            AppLogger.w("AppIconManager", "Failed to sync Pro launcher icon", e)
        }
    }
}
