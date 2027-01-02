package com.anarbastanov.adskipper

/**
 * The supported apps, with the resource entry names of the views to look for.
 *
 * A name like `a/b` stands for the view `b` inside the view `a`.
 */
enum class TargetApp(
    val option: Option,
    val packageName: String,
    val skipButtons: List<String>,
    val adMarkers: List<String>,
    val pictureInPictureAdMarkers: List<String> = emptyList(),
    val bannerCloseButtons: List<String> = emptyList(),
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

/** The panel an ad opens. Comments use the same one, so only the close label tells them apart. */
object AdPanel {
    const val HEADER = "engagement_panel/panel_header"

    val closeLabels = setOf(
        "Close ad panel",
        "Collapse ad",
        "Reklam panelini bağlayın",
        "Reklamı yığışdırın",
    )
}

object AdCard {
    const val MENU = "design_bottom_sheet"
    const val MENU_ENTRY = "design_bottom_sheet/list_item_text"
    const val OUTSIDE_MENU = "touch_outside"

    val menuButtons = listOf(
        "collapsible_ad_cta_overlay_container/overflow_button",
        "ad_leave_behind_cta_overflow_button",
    )
    val menuButtonLabels = setOf("More options", "Digər seçimlər", "Digər variantlar")
    val dismissLabels = setOf("Dismiss", "Qapadın")
}

/** The bar that asks whether to keep playing. Other messages use the same one. */
object PausePrompt {
    const val MESSAGE = "snackbar/message"
    const val CONFIRM_BUTTON = "snackbar/action"

    val questions = setOf(
        "Video paused. Continue watching?",
        "Still watching? Video will pause soon",
        "Video durduruldu. Baxmağa davam etmək istəyirsiniz?",
        "Hələ də baxırsınız? Video tezliklə durdurulacaq",
    )
}
