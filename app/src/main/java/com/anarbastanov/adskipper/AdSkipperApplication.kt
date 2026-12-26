package com.anarbastanov.adskipper

import android.app.Application
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class AdSkipperApplication : Application() {

    private val scope = MainScope()

    val updates by lazy {
        Updates(
            installed = checkNotNull(Version.parse(BuildConfig.VERSION_NAME)),
            history = AppSettings(this),
            findLatest = GitHubReleases()::latestVersion,
            notifyUser = UpdateNotifier(this)::notify,
        )
    }

    override fun onCreate() {
        super.onCreate()
        UpdateJobService.setEnabled(this, AppSettings(this)[Option.CHECK_FOR_UPDATES])
    }

    fun checkForUpdates() {
        scope.launch { updates.check(automatic = false) }
    }
}
