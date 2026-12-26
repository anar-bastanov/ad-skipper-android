package com.anarbastanov.adskipper

import androidx.annotation.MainThread
import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class UpdateError(@StringRes val message: Int) {
    OFFLINE(R.string.update_error_offline),
    RATE_LIMITED(R.string.update_error_rate_limited),
    BAD_ANSWER(R.string.update_error_bad_answer),
}

class UpdateException(val error: UpdateError, cause: Throwable? = null) :
    Exception(error.name, cause)

data class UpdateStatus(
    val newVersion: Version?,
    val lastCheck: Long?,
    val isChecking: Boolean = false,
    val error: UpdateError? = null,
) {
    val isLatest = lastCheck != null && newVersion == null && !isChecking && error == null
}

interface UpdateHistory {
    var latestVersion: Version?
    var lastUpdateCheck: Long?
    var announcedVersion: Version?
}

@MainThread
class Updates(
    private val installed: Version,
    private val history: UpdateHistory,
    private val findLatest: suspend () -> Version,
    private val notifyUser: (Version) -> Boolean,
) {
    private val mutableStatus = MutableStateFlow(statusFromHistory())
    val status: StateFlow<UpdateStatus> = mutableStatus.asStateFlow()

    private var requestedByUser = false

    /**
     * Looks for a newer version and returns whether that worked.
     *
     * An [automatic] check fails silently and announces each version with new features once. A check
     * by the user only reports to [status], even if it joins an automatic one that is still running.
     */
    suspend fun check(automatic: Boolean): Boolean {
        if (!automatic) requestedByUser = true
        if (status.value.isChecking) return false
        mutableStatus.value = status.value.copy(isChecking = true, error = null)

        var error: UpdateError? = null
        try {
            record(findLatest())
        } catch (e: UpdateException) {
            error = e.error
        } finally {
            mutableStatus.value = statusFromHistory().copy(error = error.takeIf { requestedByUser })
            requestedByUser = false
        }
        return error == null
    }

    private fun record(latest: Version) {
        history.latestVersion = latest
        history.lastUpdateCheck = System.currentTimeMillis()

        if (isWorthAnnouncing(latest) && (requestedByUser || notifyUser(latest))) {
            history.announcedVersion = latest
        }
    }

    private fun isWorthAnnouncing(version: Version): Boolean {
        val announced = history.announcedVersion
        return version.hasNewFeaturesSince(installed) && (announced == null || version > announced)
    }

    private fun statusFromHistory() = UpdateStatus(
        newVersion = history.latestVersion?.takeIf { it > installed },
        lastCheck = history.lastUpdateCheck,
    )
}
