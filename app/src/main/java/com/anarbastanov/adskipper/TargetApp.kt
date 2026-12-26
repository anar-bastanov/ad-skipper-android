package com.anarbastanov.adskipper

/**
 * The apps Ad Skipper works in, and what the interesting parts of their screens are called.
 *
 * Every name is a resource entry name that the app itself declares in its layouts, so it is the
 * same in every language. "a/b" means the view b inside the view a. If an update renames a view,
 * the related feature stops acting. It never falls back to guessing from positions on the screen.
 */
enum class TargetApp(
    val option: Option,
    val packageName: String,

    /** Buttons that end the current ad. They only become visible once the ad may be skipped. */
    val skipButtons: List<String>,

    /** Labels that stay visible for as long as an ad is playing. */
    val adMarkers: List<String>,

    /** Labels that take their place in picture-in-picture. */
    val pictureInPictureAdMarkers: List<String> = emptyList(),

    /** Buttons that close what an ad leaves behind on top of the video. */
    val bannerCloseButtons: List<String> = emptyList(),

    /** Buttons that decline a promotion, such as a Premium offer. */
    val promoDismissButtons: List<String> = emptyList(),
) {
    YOUTUBE(
        option = Option.YOUTUBE,
        packageName = "com.google.android.youtube",
        skipButtons = listOf(
            "skip_ad_button",
            "modern_skip_ad_button",
            "modern_miniplayer_skip_ad_button",
            "modern_miniplayer_icon_only_skip_ad_button",
        ),
        adMarkers = listOf("ad_details_container_layout", "modern_miniplayer_ad_badge"),
        pictureInPictureAdMarkers = listOf(
            "player_overlays/ad_badge",
            "player_overlays/ad_attribution",
        ),
        bannerCloseButtons = listOf("leave_behind_close_button"),
        promoDismissButtons = listOf("mealbar_dismiss_button"),
    ),

    YOUTUBE_MUSIC(
        option = Option.YOUTUBE_MUSIC,
        packageName = "com.google.android.apps.youtube.music",
        skipButtons = listOf("skip_ad_button"),
        adMarkers = listOf("ad_progress_text"),
    ),
}

/**
 * The panels that ads open under the video, or next to it in fullscreen, during an ad or later.
 *
 * Comments, chapters and the description open in the same kind of panel. Only the label of the close
 * button tells them apart. It comes from YouTube's servers, so it is listed here exactly as sent. In
 * any other language the panel is left open.
 */
object AdPanel {
    const val HEADER = "engagement_panel/panel_header"

    val closeLabels = setOf("Close ad panel", "Collapse ad")
}

/**
 * The question that pauses a video after about half an hour without a touch.
 *
 * It appears in the same bar as messages like "Added to Watch later", and the words are the only
 * difference. They come from YouTube's servers, not from the app, so they are listed here exactly
 * as shown. In any other language the question is left alone.
 */
object PausePrompt {
    const val MESSAGE = "snackbar/message"
    const val CONFIRM_BUTTON = "snackbar/action"

    val questions = setOf(
        // English
        "Video paused. Continue watching?",
        "Still watching? Video will pause soon",

        // Azerbaijani
        "Video durduruldu. Baxmağa davam etmək istəyirsiniz?",
        "Hələ də baxırsınız? Video tezliklə durdurulacaq",
    )
}
