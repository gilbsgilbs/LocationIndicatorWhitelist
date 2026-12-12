package fr.netstat.locationindicatorwhitelist

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

class IndicatorWhitelistHook : XposedModule() {
    companion object {
        private const val TAG = "IndicatorsWhitelist"

        /** Maps app op names to the SystemUI `PrivacyType` name of the indicator they trigger. */
        private val OP_PRIVACY_TYPES = mapOf(
            AppOpsManager.OPSTR_COARSE_LOCATION to "TYPE_LOCATION",
            AppOpsManager.OPSTR_FINE_LOCATION to "TYPE_LOCATION",
            AppOpsManager.OPSTR_MONITOR_HIGH_POWER_LOCATION to "TYPE_LOCATION",
            AppOpsManager.OPSTR_CAMERA to "TYPE_CAMERA",
            "android:phone_call_camera" to "TYPE_CAMERA",
            AppOpsManager.OPSTR_RECORD_AUDIO to "TYPE_MICROPHONE",
            "android:phone_call_microphone" to "TYPE_MICROPHONE",
            "android:receive_ambient_trigger_audio" to "TYPE_MICROPHONE",
            "android:receive_explicit_user_interaction_audio" to "TYPE_MICROPHONE",
            "android:receive_sandbox_trigger_audio" to "TYPE_MICROPHONE",
        )
    }

    private fun logDebug(msg: String) {
        if (BuildConfig.DEBUG) {
            log(Log.DEBUG, TAG, msg)
        }
    }

    @SuppressLint("PrivateApi")
    override fun onPackageReady(param: PackageReadyParam) {
        if (param.packageName != "com.android.systemui" || !param.isFirstPackage) {
            return
        }

        val prefs = getRemotePreferences(Preferences.GROUP)
        val classLoader = param.classLoader
        val opToPublicName = AppOpsManager::class.java.getMethod("opToPublicName", Int::class.javaPrimitiveType)
        val appOpItem = classLoader.loadClass("com.android.systemui.appops.AppOpItem")
        val codeField = appOpItem.getDeclaredField("mCode").apply { isAccessible = true }
        val packageNameField = appOpItem.getDeclaredField("mPackageName").apply { isAccessible = true }
        val getActiveAppOps = classLoader.loadClass("com.android.systemui.appops.AppOpsControllerImpl")
            .getDeclaredMethod("getActiveAppOps", Boolean::class.javaPrimitiveType) // showPaused

        hook(getActiveAppOps).intercept { chain ->
            (chain.proceed() as List<*>).filterNot { item ->
                val privacyType = OP_PRIVACY_TYPES[opToPublicName.invoke(null, codeField.getInt(item))]
                    ?: return@filterNot false
                val packageName = packageNameField.get(item) as String
                val isWhitelisted = Preferences.getWhitelist(prefs, privacyType).contains(packageName)
                logDebug("$packageName is active for $privacyType, whitelisted: $isWhitelisted.")
                isWhitelisted
            }
        }
        log(Log.INFO, TAG, "Hooked AppOpsControllerImpl.getActiveAppOps().")
    }
}
