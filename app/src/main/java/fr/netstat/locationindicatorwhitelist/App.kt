package fr.netstat.locationindicatorwhitelist

import android.app.Application
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

class App : Application(), XposedServiceHelper.OnServiceListener {
    companion object {
        @Volatile
        var service: XposedService? = null
            private set

        /** Called on a binder thread when [service] changes. */
        @Volatile
        var onServiceChanged: ((XposedService?) -> Unit)? = null
    }

    override fun onCreate() {
        super.onCreate()
        XposedServiceHelper.registerListener(this)
    }

    override fun onServiceBind(service: XposedService) {
        Companion.service = service
        onServiceChanged?.invoke(service)
    }

    override fun onServiceDied(service: XposedService) {
        Companion.service = null
        onServiceChanged?.invoke(null)
    }
}
