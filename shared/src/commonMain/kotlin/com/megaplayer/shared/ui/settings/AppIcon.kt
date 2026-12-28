package com.megaplayer.shared.ui.settings

import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.app_icon_aurum_dark
import com.megaplayer.shared.generated.resources.app_icon_aurum_light
import com.megaplayer.shared.generated.resources.app_icon_christmas
import com.megaplayer.shared.generated.resources.app_icon_deep_teal
import com.megaplayer.shared.generated.resources.app_icon_electric_lime
import com.megaplayer.shared.generated.resources.app_icon_ember
import com.megaplayer.shared.generated.resources.app_icon_gradient_dark
import com.megaplayer.shared.generated.resources.app_icon_gradient_light
import com.megaplayer.shared.generated.resources.app_icon_grape
import com.megaplayer.shared.generated.resources.app_icon_haze_dark
import com.megaplayer.shared.generated.resources.app_icon_haze_light
import com.megaplayer.shared.generated.resources.app_icon_lavender
import com.megaplayer.shared.generated.resources.app_icon_leap_dark
import com.megaplayer.shared.generated.resources.app_icon_leap_light
import com.megaplayer.shared.generated.resources.app_icon_metromallow
import com.megaplayer.shared.generated.resources.app_icon_midnight_blue
import com.megaplayer.shared.generated.resources.app_icon_neural_aero
import com.megaplayer.shared.generated.resources.app_icon_neural_synth
import com.megaplayer.shared.generated.resources.app_icon_original
import com.megaplayer.shared.generated.resources.app_icon_pink_sass
import com.megaplayer.shared.generated.resources.app_icon_plus
import com.megaplayer.shared.generated.resources.app_icon_rainbow_aurora
import com.megaplayer.shared.generated.resources.app_icon_rainbow_spectrum
import com.megaplayer.shared.generated.resources.app_icon_static
import com.megaplayer.shared.generated.resources.app_icon_train_black
import com.megaplayer.shared.generated.resources.app_icon_train_white
import com.megaplayer.shared.generated.resources.app_icon_zenith_dark
import com.megaplayer.shared.generated.resources.app_icon_zenith_light
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Clock

/** Launcher icons on Android and iOS. Names are saved as the preference value and match the iOS asset names. */
enum class AppIcon(
    val label: StringResource,
) {
    ORIGINAL(Res.string.app_icon_original),
    CHRISTMAS(Res.string.app_icon_christmas),
    PLUS(Res.string.app_icon_plus),
    ZENITH_WHITE(Res.string.app_icon_zenith_dark),
    ZENITH_BLACK(Res.string.app_icon_zenith_light),
    PINK_SASS(Res.string.app_icon_pink_sass),
    MIDNIGHT_BLUE(Res.string.app_icon_midnight_blue),
    ELECTRIC_LIME(Res.string.app_icon_electric_lime),
    EMBER(Res.string.app_icon_ember),
    DEEP_TEAL(Res.string.app_icon_deep_teal),
    LAVENDER(Res.string.app_icon_lavender),
    GRAPE(Res.string.app_icon_grape),
    AURUM_DARK(Res.string.app_icon_aurum_dark),
    AURUM_LIGHT(Res.string.app_icon_aurum_light),
    HAZE_DARK(Res.string.app_icon_haze_dark),
    ARCTIC_HAZE(Res.string.app_icon_haze_light),
    LEAP_DARK(Res.string.app_icon_leap_dark),
    LAVENDER_LEAP(Res.string.app_icon_leap_light),
    METROMALLOW(Res.string.app_icon_metromallow),
    NEURAL_AERO(Res.string.app_icon_neural_aero),
    NEURAL_SYNTH(Res.string.app_icon_neural_synth),
    PRIDE_SPECIAL(Res.string.app_icon_rainbow_aurora),
    PRIDE_SPECTRUM(Res.string.app_icon_rainbow_spectrum),
    STATIC(Res.string.app_icon_static),
    GRADIENT(Res.string.app_icon_gradient_dark),
    GRADIENT_LIGHT(Res.string.app_icon_gradient_light),
    TRAIN_BLACK(Res.string.app_icon_train_black),
    TRAIN_WHITE(Res.string.app_icon_train_white),
    ;

    /** Seasonal icons are only on offer for part of the year. Outside it, whoever picked one keeps it. */
    private fun isInSeason(date: LocalDate): Boolean =
        this != CHRISTMAS || date.month == Month.DECEMBER || (date.month == Month.JANUARY && date.day <= 7)

    companion object {
        fun fromPreference(value: String): AppIcon = entries.firstOrNull { it.name == value } ?: ORIGINAL

        /** The icons the picker offers today, including an out-of-season [selected] icon. */
        fun available(
            regionRestricted: Boolean,
            selected: AppIcon,
        ): List<AppIcon> {
            val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
            val restricted = if (regionRestricted) setOf(PRIDE_SPECIAL, PRIDE_SPECTRUM) else emptySet()
            return entries.filter { it !in restricted && (it == selected || it.isInSeason(today)) }
        }
    }
}
