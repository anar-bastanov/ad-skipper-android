package com.anarbastanov.adskipper

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.style.TextAppearanceSpan
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.inSpans
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.anarbastanov.adskipper.databinding.ActivityMainBinding
import com.google.android.material.R as MaterialR
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var settings: AppSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        settings = AppSettings(this)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        avoidSystemBars()

        with(binding) {
            listOf(ads, interruptions, apps).forEach { it.clipToOutline = true }

            openSettings.setOnClickListener { openAccessibilitySettings() }
            turnOff.setOnClickListener { ClickerAccessibilityService.turnOff() }
            needHelp.setOnClickListener { explainRestrictedSettings() }

            version.text = getString(R.string.version, BuildConfig.VERSION_NAME)
            sourceCode.setOnClickListener {
                open(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.source_code_url))))
            }
        }

        ClickerAccessibilityService.isRunning.observe(this) { showStatus() }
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

    private fun bind(row: MaterialSwitch, option: Option, @StringRes title: Int, @StringRes summary: Int?) {
        row.text = SpannableStringBuilder(getString(title)).apply {
            if (summary != null) {
                append('\n')
                inSpans(TextAppearanceSpan(this@MainActivity, R.style.TextAppearance_AdSkipper_Summary)) {
                    append(getString(summary))
                }
            }
        }
        row.setOnCheckedChangeListener(null)
        row.isChecked = settings[option]
        row.setOnCheckedChangeListener { _, checked -> settings[option] = checked }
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

    /** A device can lack a browser, or in rare cases even one of the settings pages. */
    private fun open(intent: Intent) = try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}
