package com.anarbastanov.adskipper

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateUtils
import android.text.style.TextAppearanceSpan
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.anarbastanov.adskipper.databinding.ActivityMainBinding
import com.google.android.material.R as MaterialR
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val app get() = application as AdSkipperApplication
    private lateinit var binding: ActivityMainBinding
    private lateinit var settings: AppSettings
    private val requestNotifications = registerForActivityResult(RequestPermission()) { bindDailyCheck() }

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        settings = AppSettings(this)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        avoidSystemBars()

        with(binding) {
            listOf(ads, interruptions, apps, updates).forEach { it.clipToOutline = true }

            openSettings.setOnClickListener { openAccessibilitySettings() }
            turnOff.setOnClickListener { ClickerAccessibilityService.turnOff() }
            needHelp.setOnClickListener { explainRestrictedSettings() }

            newVersion.setOnClickListener { openPage(GitHubReleases.LATEST_RELEASE_PAGE) }
            checkNow.setOnClickListener { app.checkForUpdates() }

            sourceCode.setOnClickListener { openPage(GitHubReleases.REPOSITORY_PAGE) }
            license.setOnClickListener { openPage(GitHubReleases.LICENSE_PAGE) }
        }

        ClickerAccessibilityService.isRunning.observe(this) { showStatus() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { app.updates.status.collect(::showUpdates) }
        }

        if (savedInstanceState == null) offerNotifications()
    }

    override fun onStart() {
        super.onStart()

        // Everything shown here may have changed while the screen was away. That includes the options,
        // because Android can open this screen a second time from the page of the service.
        with(binding) {
            bind(skipAds, Option.SKIP_ADS, R.string.skip_ads, R.string.skip_ads_summary)
            bind(muteAds, Option.MUTE_ADS, R.string.mute_ads, R.string.mute_ads_summary)
            bind(closeBanners, Option.CLOSE_BANNERS, R.string.close_banners, R.string.close_banners_summary)
            bind(dismissPromos, Option.DISMISS_PROMOS, R.string.dismiss_promos, R.string.dismiss_promos_summary)
            bind(keepPlaying, Option.KEEP_PLAYING, R.string.keep_playing, R.string.keep_playing_summary)
            bindApp(youtube, TargetApp.YOUTUBE, R.string.youtube)
            bindApp(youtubeMusic, TargetApp.YOUTUBE_MUSIC, R.string.youtube_music)
        }
        bindDailyCheck()
        settings.observe(::showStatus)
        showStatus()
    }

    override fun onStop() {
        settings.observe(null)
        super.onStop()
    }

    private fun avoidSystemBars() =
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            root.updatePadding(left = bars.left, right = bars.right)
            binding.content.updatePadding(bottom = bars.bottom)
            insets
        }

    private fun showStatus() = with(binding) {
        val on = ClickerAccessibilityService.isRunning.value == true

        val (background, foreground) = if (on) {
            MaterialR.attr.colorPrimaryContainer to MaterialR.attr.colorOnPrimaryContainer
        } else {
            MaterialR.attr.colorSurfaceContainerHighest to MaterialR.attr.colorOnSurface
        }
        val textColor = MaterialColors.getColor(status, foreground)
        status.setCardBackgroundColor(MaterialColors.getColor(status, background))
        statusTitle.setTextColor(textColor)
        statusText.setTextColor(textColor)
        turnOff.setTextColor(textColor)
        turnOff.strokeColor = ColorStateList.valueOf(textColor)

        statusTitle.setText(if (on) R.string.status_on else R.string.status_off)
        statusText.text = if (on) listCounts() else getString(R.string.status_off_hint)

        turnOff.isVisible = on
        openSettings.isVisible = !on
        needHelp.isVisible = !on && Build.VERSION.SDK_INT >= 33
    }

    private fun listCounts() = Counter.entries
        .filter { settings[it] > 0 }
        .joinToString("\n") { resources.getQuantityString(it.text, settings[it], settings[it]) }
        .ifEmpty { getString(R.string.nothing_skipped) }

    private fun showUpdates(status: UpdateStatus) = with(binding) {
        val slideAndFade = AutoTransition().setOrdering(TransitionSet.ORDERING_TOGETHER)
        TransitionManager.beginDelayedTransition(content, slideAndFade)

        newVersion.isVisible = status.newVersion != null
        newVersion.showText(getString(R.string.new_version, status.newVersion), getString(R.string.new_version_summary))

        val installed = if (status.isLatest) R.string.installed_latest_version else R.string.installed_version
        val outcome = when {
            status.isChecking -> getString(R.string.checking)
            status.error != null -> getString(status.error.message)
            status.lastCheck == null -> getString(R.string.never_checked)
            else -> getString(R.string.last_checked, formatTime(status.lastCheck))
        }
        checkNow.showText(
            title = getString(R.string.check_now),
            summary = getString(installed, BuildConfig.VERSION_NAME) + '\n' + outcome,
        )
    }

    private fun formatTime(time: Long): String = DateUtils.formatDateTime(
        this,
        time,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )

    /** Asks to allow notifications, unless the user has declined that before. */
    private fun offerNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            settings[Option.CHECK_FOR_UPDATES] &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun bindDailyCheck() {
        val canNotify = !settings[Option.CHECK_FOR_UPDATES] || UpdateNotifier(this).isAllowed
        val summary = if (canNotify) R.string.check_daily_summary else R.string.check_daily_silent
        bind(binding.checkDaily, Option.CHECK_FOR_UPDATES, R.string.check_daily, summary) { checked ->
            UpdateJobService.setEnabled(this, checked)
            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                bindDailyCheck()
            }
        }
    }

    private fun bind(
        row: MaterialSwitch,
        option: Option,
        @StringRes title: Int,
        @StringRes summary: Int?,
        onChange: (Boolean) -> Unit = {},
    ) {
        row.showText(getString(title), summary?.let(::getString))
        row.setOnCheckedChangeListener(null)
        row.isChecked = settings[option]
        row.setOnCheckedChangeListener { _, checked ->
            settings[option] = checked
            onChange(checked)
        }
    }

    private fun TextView.showText(title: String, summary: String?) {
        if (summary == null) {
            text = title
            return
        }

        val gap = resources.getDimensionPixelSize(R.dimen.summary_gap)
        text = buildSpannedString {
            inSpans(SpaceBelowSpan(gap)) { append(title).append('\n') }
            inSpans(TextAppearanceSpan(context, R.style.TextAppearance_AdSkipper_Summary)) {
                append(summary)
            }
        }
    }

    private fun bindApp(row: MaterialSwitch, app: TargetApp, @StringRes title: Int) {
        val installed = packageManager.getLaunchIntentForPackage(app.packageName) != null
        bind(row, app.option, title, if (installed) null else R.string.not_installed)
        row.isEnabled = installed
    }

    /**
     * Android lets only itself open the page of a single service, so this opens the list. The extra
     * asks it to scroll to Ad Skipper and highlight it, which system settings without that ignore.
     */
    private fun openAccessibilitySettings() {
        val service = ComponentName(this, ClickerAccessibilityService::class.java).flattenToString()
        open(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .putExtra(":settings:fragment_args_key", service)
                .putExtra(":settings:show_fragment_args", Bundle().apply {
                    putString(":settings:fragment_args_key", service)
                })
        )
    }

    private fun explainRestrictedSettings() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.restricted_title)
            .setMessage(R.string.restricted_message)
            .setPositiveButton(R.string.app_info) { _, _ ->
                open(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", packageName, null),
                    )
                )
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun openPage(url: String) = open(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    /** A device can lack a browser, or in rare cases even one of the settings pages. */
    private fun open(intent: Intent) = try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}
