package fr.netstat.locationindicatorwhitelist

import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

class IndicatorWhitelistHook : XposedModule() {
    companion object {
        private const val TAG = "LocationIndicatorWhitelist"
    }

    private fun logDebug(msg: String) {
        if (BuildConfig.DEBUG) {
            log(Log.DEBUG, TAG, msg)
        }
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (param.packageName != "com.android.systemui" || !param.isFirstPackage) {
            return
        }

        val prefs = getRemotePreferences(Preferences.GROUP)
        val classLoader = param.classLoader
        val packageNameField = classLoader.loadClass("com.android.systemui.appops.AppOpItem")
            .getDeclaredField("mPackageName")
            .apply { isAccessible = true }
        val getActiveAppOps = classLoader.loadClass("com.android.systemui.appops.AppOpsControllerImpl")
            .getDeclaredMethod("getActiveAppOps", Boolean::class.javaPrimitiveType) // showPaused

        hook(getActiveAppOps).intercept { chain ->
            val whitelist = Preferences.getWhitelist(prefs)
            logDebug("whitelist: ${whitelist.joinToString()}.")
            (chain.proceed() as List<*>).filterNot { appOpItem ->
                val packageName = packageNameField.get(appOpItem) as String
                val isWhitelisted = whitelist.contains(packageName)
                logDebug("$packageName is active.")
                if (isWhitelisted) {
                    logDebug("$packageName is whitelisted, filtering it out.")
                }
                isWhitelisted
            }
        }
    }
}
