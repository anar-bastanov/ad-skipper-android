package com.anarbastanov.adskipper

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.View
import com.anarbastanov.adskipper.test.R

/** Stands in for YouTube. Shows a skippable ad after a moment, optionally in picture-in-picture. */
class FakePlayerActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fake_player)

        val overlays = findViewById<View>(R.id.player_overlays)
        val skip = findViewById<View>(R.id.skip_ad_button)
        val snackbar = findViewById<View>(R.id.snackbar)

        skip.setOnClickListener {
            skip.visibility = View.GONE
            overlays.postDelayed({ overlays.visibility = View.GONE }, 300)
        }
        snackbar.findViewById<View>(R.id.action).setOnClickListener { snackbar.visibility = View.GONE }

        // The panel of an ad. Its close button has no name in YouTube, only a label.
        val panel = findViewById<View>(R.id.engagement_panel)
        findViewById<View>(R.id.close_panel).run {
            id = View.NO_ID
            setOnClickListener { panel.visibility = View.GONE }
        }

        // Two views may share a name. Only the one inside the bar may be pressed.
        findViewById<View>(R.id.other_action).run {
            id = R.id.action
            setOnClickListener { finish() }
        }

        if (allowsPictureInPicture() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val params = PictureInPictureParams.Builder().setAutoEnterEnabled(true).build()
            setPictureInPictureParams(params)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (allowsPictureInPicture() && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            enterPictureInPictureMode(PictureInPictureParams.Builder().build())
        }
    }

    /** Hides the label before the window shrinks, like YouTube does. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)

        val skip = findViewById<View>(R.id.skip_ad_button)
        if (hasFocus) skip.postDelayed({ skip.alpha = 1f }, 3000)
        if (!allowsPictureInPicture() || isInPictureInPictureMode) return

        val label = findViewById<View>(R.id.ad_details_container_layout)
        val visibility = if (hasFocus) View.VISIBLE else View.GONE
        label.postDelayed({ label.visibility = visibility }, 100)
    }

    /** Swaps the labels like YouTube does. */
    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration?,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        setVisible(R.id.ad_badge, isInPictureInPictureMode)
        setVisible(R.id.ad_details_container_layout, !isInPictureInPictureMode)
    }

    private fun setVisible(id: Int, visible: Boolean) {
        findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun allowsPictureInPicture() = intent.getBooleanExtra(PICTURE_IN_PICTURE, false)

    companion object {
        const val PICTURE_IN_PICTURE = "picture_in_picture"
    }
}
