package com.anarbastanov.adskipper

/**
 * The apps Ad Skipper works in, and what the interesting parts of their screens are called.
 *
 * Every name is a resource entry name that the app itself declares in its layouts, so it is the
 * same in every language. If an update renames a view, the related feature stops
 * acting. It never falls back to guessing from positions on the screen.
 */
enum class TargetApp(
    val packageName: String,

    /** Buttons that end the current ad. They only become visible once the ad may be skipped. */
    val skipButtons: List<String>,

    /** Labels that stay visible for as long as an ad is playing. */
    val adMarkers: List<String>,

    /** Buttons that close what an ad leaves behind on top of the video. */
    val bannerCloseButtons: List<String> = emptyList(),
) {
    YOUTUBE(
        packageName = "com.google.android.youtube",
        skipButtons = listOf(
            "skip_ad_button",
            "modern_skip_ad_button",
            "modern_miniplayer_skip_ad_button",
            "modern_miniplayer_icon_only_skip_ad_button",
        ),
        adMarkers = listOf("ad_progress_text", "modern_miniplayer_ad_badge"),
        bannerCloseButtons = listOf("leave_behind_close_button"),
    ),
}
