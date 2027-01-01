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
    const val MENU_BUTTON = "collapsible_ad_cta_overlay_container/overflow_button"
    const val LEAVE_BEHIND_MENU_BUTTON = "ad_leave_behind_cta_overflow_button"
    const val MENU = "design_bottom_sheet"
    const val MENU_ENTRY = "design_bottom_sheet/list_item_text"
    const val OUTSIDE_MENU = "touch_outside"
    const val MAX_MENU_ITEMS = 4

    val menuButtons = listOf(MENU_BUTTON, LEAVE_BEHIND_MENU_BUTTON)

    /** String resource names in YouTube for the card's overflow button and its dismiss entry. */
    val menuButtonResources = listOf(
        "accessibility_overflow",
        "accessibility_overflow_menu",
        "watch_break_secondary_button_text",
        "expandy_more_button",
        "op3_more",
        "more_settings_controls_overflow_menu_item",
        "shorts_a11y_overflow_menu",
    )
    val dismissResources = listOf(
        "dismiss",
        "accessibility_dismiss",
        "accessibility_close_button",
        "op3_dismiss",
    )
    val excludedResources = listOf("my_ad_center")

    val menuButtonLabels = setOf("More options", "Digər seçimlər")
    val dismissLabels = setOf("Dismiss", "Qapadın")
    val excludedLabels = setOf("My Ad Center")

    data class Labels(
        val menuButtons: Set<String> = menuButtonLabels,
        val dismiss: Set<String> = dismissLabels,
        val excluded: Set<String> = excludedLabels,
    ) {
        val safeDismissLabels: Set<String> = dismiss.filterNot { candidate ->
            excluded.any { it.equals(candidate, ignoreCase = true) }
        }.toSet()
    }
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
