package com.anarbastanov.adskipper

import android.app.Activity
import android.app.PictureInPictureParams
import android.os.Bundle
import android.view.View
import android.widget.TextView
import com.anarbastanov.adskipper.test.R

/** Stands in for YouTube. Shows a skippable ad after a moment, optionally in picture-in-picture. */
class FakePlayerActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fake_player)

        val marker = findViewById<TextView>(R.id.ad_progress_text)
        val skip = findViewById<View>(R.id.skip_ad_button)
        val snackbar = findViewById<View>(R.id.snackbar)

        skip.postDelayed({ skip.alpha = 1f }, 3000)
        skip.setOnClickListener {
            skip.visibility = View.GONE
            marker.visibility = View.GONE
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

        if (intent.getBooleanExtra(PICTURE_IN_PICTURE, false)) {
            enterPictureInPictureMode(PictureInPictureParams.Builder().build())
        }
    }

    companion object {
        const val PICTURE_IN_PICTURE = "picture_in_picture"
    }
}
