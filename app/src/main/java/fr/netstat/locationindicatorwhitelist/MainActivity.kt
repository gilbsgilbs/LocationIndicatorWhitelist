package fr.netstat.locationindicatorwhitelist

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.SearchView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import io.github.libxposed.service.XposedService

private data class Pkg(val packageName: String, val appName: String) {
    override fun toString() = if (appName == packageName) appName else "$appName ($packageName)"
}

class MainActivity : AppCompatActivity() {
    companion object {
        private val TAG = MainActivity::class.qualifiedName
    }

    private var currentSearch = ""
    private var prefs: SharedPreferences? = null

    @SuppressLint("QueryPermissionsNeeded")
    private fun getInstalledPackagesInfo(flags: Long = 0) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getInstalledPackages(
                PackageManager.PackageInfoFlags.of(flags),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstalledPackages(flags.toInt())
        }

    private fun getApplicationInfo(packageName: String, flags: Long = 0) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(flags),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, flags.toInt())
        }

    private fun getInstalledPackages(flags: Long = 0) =
        getInstalledPackagesInfo(flags).map { packageInfo ->
            val packageName = packageInfo.packageName
            val appInfo = getApplicationInfo(packageName)
            val appName = packageManager.getApplicationLabel(appInfo) as String
            Pkg(packageName, appName)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main_activity)
    }

    override fun onStart() {
        super.onStart()
        App.onServiceChanged = { service -> runOnUiThread { onServiceChanged(service) } }
        onServiceChanged(App.service)
    }

    override fun onStop() {
        App.onServiceChanged = null
        super.onStop()
    }

    private fun onServiceChanged(service: XposedService?) {
        prefs = service?.getRemotePreferences(Preferences.GROUP)
        updatePackagesListView()
    }

    private fun updatePackagesListView() {
        val prefs = prefs
        val listView = findViewById<ListView>(R.id.packages_list_view)
        findViewById<TextView>(R.id.service_unavailable).isVisible = prefs == null
        listView.isVisible = prefs != null
        if (prefs == null) {
            return
        }

        val whitelist = Preferences.getWhitelist(prefs)
        Log.d(TAG, "whitelist: ${whitelist.joinToString()}")

        val currentSearch = currentSearch.lowercase()
        val packageList =
            getInstalledPackages()
                .filter { pkg ->
                    Log.d(TAG, "current search: $currentSearch")
                    currentSearch == "" ||
                        pkg.appName.lowercase().contains(currentSearch) ||
                        pkg.packageName.lowercase().contains(currentSearch)
                }
                .sortedWith(
                    compareBy(
                        { !whitelist.contains(it.packageName) },
                        { it.appName },
                        { it.packageName },
                    ),
                )
        val adapter =
            ArrayAdapter(
                this,
                android.R.layout.simple_list_item_multiple_choice,
                packageList,
            )
        listView.adapter = adapter
        listView.choiceMode = ListView.CHOICE_MODE_MULTIPLE
        for (idx in 0 until adapter.count) {
            val item = adapter.getItem(idx)
            listView.setItemChecked(idx, whitelist.contains(item!!.packageName))
        }
        listView.setOnItemClickListener { _, _, position, _ ->
            val packageName = adapter.getItem(position)!!.packageName
            if (listView.isItemChecked(position)) {
                Preferences.addToWhitelist(prefs, packageName)
            } else {
                Preferences.removeFromWhitelist(prefs, packageName)
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.options_menu, menu)

        val searchItem: MenuItem = menu.findItem(R.id.search)
        val searchView: SearchView = searchItem.actionView as SearchView
        searchView.maxWidth = Integer.MAX_VALUE
        searchView.isFocusable = true
        searchView.isIconifiedByDefault = true
        searchView.setOnQueryTextFocusChangeListener { view, hasFocus ->
            if (hasFocus) {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(view.findFocus(), 0)
            }
        }
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = true
            override fun onQueryTextChange(newText: String?): Boolean {
                currentSearch = newText ?: ""
                updatePackagesListView()
                return true
            }
        })
        searchView.requestFocus()
        searchView.requestFocusFromTouch()

        return true
    }
}
