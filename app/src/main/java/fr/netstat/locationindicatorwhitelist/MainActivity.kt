package fr.netstat.locationindicatorwhitelist

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.google.android.material.tabs.TabLayout
import io.github.libxposed.service.XposedService
import kotlin.concurrent.thread

private data class Pkg(val packageName: String, val appName: String) {
    override fun toString() = if (appName == packageName) appName else "$appName ($packageName)"
}

private enum class Indicator(val privacyType: String, val label: Int) {
    LOCATION("TYPE_LOCATION", R.string.indicator_location),
    CAMERA("TYPE_CAMERA", R.string.indicator_camera),
    MICROPHONE("TYPE_MICROPHONE", R.string.indicator_microphone),
}

class MainActivity : AppCompatActivity() {
    companion object {
        private val TAG = MainActivity::class.qualifiedName
    }

    private var currentSearch = ""
    private var indicator = Indicator.LOCATION
    private var prefs: SharedPreferences? = null
    private var packages: List<Pkg>? = null

    @SuppressLint("QueryPermissionsNeeded")
    private fun loadInstalledPackages() =
        packageManager.getInstalledPackages(PackageManager.PackageInfoFlags.of(0)).map { packageInfo ->
            val appName = packageInfo.applicationInfo?.loadLabel(packageManager)?.toString()
            Pkg(packageInfo.packageName, appName ?: packageInfo.packageName)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main_activity)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        thread {
            val loaded = loadInstalledPackages()
            runOnUiThread {
                packages = loaded
                updatePackagesListView()
            }
        }

        val tabs = findViewById<TabLayout>(R.id.indicator_tabs)
        for (indicator in Indicator.entries) {
            tabs.addTab(tabs.newTab().setText(indicator.label))
        }
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                indicator = Indicator.entries[tab.position]
                updatePackagesListView()
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}

            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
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
        findViewById<TabLayout>(R.id.indicator_tabs).isVisible = prefs != null
        listView.isVisible = prefs != null
        val packages = packages
        if (prefs == null || packages == null) {
            return
        }

        val whitelist = Preferences.getWhitelist(prefs, indicator.privacyType)
        Log.d(TAG, "whitelist: ${whitelist.joinToString()}")

        val currentSearch = currentSearch.lowercase()
        val packageList =
            packages
                .filter { pkg ->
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
            Preferences.setWhitelisted(prefs, indicator.privacyType, packageName, listView.isItemChecked(position))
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
