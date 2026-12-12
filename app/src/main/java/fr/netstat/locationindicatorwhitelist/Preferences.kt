package fr.netstat.locationindicatorwhitelist

import android.content.SharedPreferences
import android.util.Log

class Preferences {
    companion object {
        private val TAG = Preferences::class.qualifiedName
        const val GROUP = "whitelist"
        private const val PREF_KEY_WHITELIST = "whitelist"

        private const val WHITELIST_DELIMITER = ";"

        fun getWhitelist(prefs: SharedPreferences): MutableSet<String> {
            val whitelistStr = prefs.getString(PREF_KEY_WHITELIST, null) ?: return mutableSetOf()
            return whitelistStr.split(WHITELIST_DELIMITER).filterNot { it.isEmpty() }.toMutableSet()
        }

        @Synchronized
        fun addToWhitelist(prefs: SharedPreferences, packageName: String) {
            Log.d(TAG, "adding $packageName to whitelist.")

            val whitelist = getWhitelist(prefs)
            whitelist.add(packageName)

            val prefsEditor = prefs.edit()
            prefsEditor.putString(PREF_KEY_WHITELIST, whitelist.joinToString(WHITELIST_DELIMITER))
            prefsEditor.apply()
        }

        @Synchronized
        fun removeFromWhitelist(prefs: SharedPreferences, packageName: String) {
            Log.d(TAG, "removing $packageName to whitelist.")

            val whitelist = getWhitelist(prefs)
            whitelist.remove(packageName)

            val prefsEditor = prefs.edit()
            prefsEditor.putString(PREF_KEY_WHITELIST, whitelist.joinToString(WHITELIST_DELIMITER))
            prefsEditor.apply()
        }
    }
}
