package fr.netstat.locationindicatorwhitelist

import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit

class Preferences {
    companion object {
        private val TAG = Preferences::class.qualifiedName
        const val GROUP = "whitelist"

        private const val WHITELIST_DELIMITER = ";"

        /** Returns the packages hidden from the indicator of [privacyType], a SystemUI `PrivacyType` name. */
        fun getWhitelist(prefs: SharedPreferences, privacyType: String): MutableSet<String> {
            val whitelistStr = prefs.getString(privacyType, null) ?: return mutableSetOf()
            return whitelistStr.split(WHITELIST_DELIMITER).filterNot { it.isEmpty() }.toMutableSet()
        }

        @Synchronized
        fun setWhitelisted(prefs: SharedPreferences, privacyType: String, packageName: String, whitelisted: Boolean) {
            Log.d(TAG, "setting $packageName whitelisted=$whitelisted for $privacyType.")

            val whitelist = getWhitelist(prefs, privacyType)
            if (whitelisted) {
                whitelist.add(packageName)
            } else {
                whitelist.remove(packageName)
            }

            prefs.edit { putString(privacyType, whitelist.joinToString(WHITELIST_DELIMITER)) }
        }
    }
}
