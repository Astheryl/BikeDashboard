package com.astheral.bikedashboard.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.astheral.bikedashboard.calc.DEFAULT_PAPERWORK_LEAD_DAYS
import com.astheral.bikedashboard.calc.DEFAULT_TRIP_KM
import com.astheral.bikedashboard.calc.LegalItem
import com.astheral.bikedashboard.calc.MAX_EVERY_DAYS
import com.astheral.bikedashboard.calc.ReminderSchedule
import com.astheral.bikedashboard.calc.RepeatKind
import com.astheral.bikedashboard.calc.migrateOldReminders
import com.astheral.bikedashboard.calc.CardLayout
import com.astheral.bikedashboard.calc.SummaryDetails
import com.astheral.bikedashboard.calc.ChartLayout
import com.astheral.bikedashboard.ui.DistanceCostUnit
import com.astheral.bikedashboard.ui.DistanceTimeUnit
import com.astheral.bikedashboard.ui.EconomyUnit
import com.astheral.bikedashboard.ui.PriceUnit
import com.astheral.bikedashboard.ui.TimeCostUnit
import com.astheral.bikedashboard.ui.Units
import com.astheral.bikedashboard.ui.background.BackgroundStyle
import com.astheral.bikedashboard.ui.background.MAX_MOVEMENT
import com.astheral.bikedashboard.ui.background.MAX_SPEED
import com.astheral.bikedashboard.ui.background.MIN_MOVEMENT
import com.astheral.bikedashboard.ui.background.MIN_SPEED
import com.astheral.bikedashboard.ui.background.RaceTrack
import com.astheral.bikedashboard.ui.background.RainDirection
import com.astheral.bikedashboard.ui.theme.AppIcon
import com.astheral.bikedashboard.ui.theme.appIconNamed
import com.astheral.bikedashboard.ui.theme.AppearanceSettings
import com.astheral.bikedashboard.ui.theme.ColorPreset
import com.astheral.bikedashboard.ui.theme.ProgressStyle
import com.astheral.bikedashboard.ui.theme.ThemeMode
import com.astheral.bikedashboard.ui.theme.WallpaperSupported
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Small app settings, kept on the phone. */
class Settings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /**
     * The trip distance from before profiles (version 1 of the database). Only read when upgrading
     * that database; the trip now lives in [tripKm], under its own key.
     */
    val legacyTripKm: Double get() = prefs.getFloat(KEY_TRIP_KM, DEFAULT_TRIP_KM.toFloat()).toDouble()

    private val _tripKm = MutableStateFlow(loadTripKm())

    /**
     * Round trip into Malaysia to pump, taken off the savings of every bike. Null until it's been
     * set; [Profiles.tripKm] then starts it from the trip that used to be kept on each bike.
     */
    val tripKm: StateFlow<Double?> = _tripKm.asStateFlow()

    fun setTripKm(km: Double) {
        prefs.edit().putFloat(KEY_SAVINGS_TRIP_KM, km.toFloat()).apply()
        _tripKm.value = km
    }

    private fun loadTripKm(): Double? =
        if (prefs.contains(KEY_SAVINGS_TRIP_KM)) prefs.getFloat(KEY_SAVINGS_TRIP_KM, DEFAULT_TRIP_KM.toFloat()).toDouble() else null

    private val _activeProfileId = MutableStateFlow(prefs.getLong(KEY_ACTIVE_PROFILE, NO_PROFILE))

    /** The bike being shown. [NO_PROFILE] means "the first one". */
    val activeProfileId: StateFlow<Long> = _activeProfileId.asStateFlow()

    fun setActiveProfile(id: Long) {
        prefs.edit().putLong(KEY_ACTIVE_PROFILE, id).apply()
        _activeProfileId.value = id
    }

    private val _ideasUnlocked = MutableStateFlow(prefs.getBoolean(KEY_IDEAS_UNLOCKED, false))

    /** The hidden ideas notebook shows in Settings once found. */
    val ideasUnlocked: StateFlow<Boolean> = _ideasUnlocked.asStateFlow()

    private val _legacyIconUnlocked = MutableStateFlow(prefs.getBoolean(KEY_LEGACY_ICON_UNLOCKED, false))

    /** The Legacy app icon is offered once found by tapping the About card even more times. */
    val legacyIconUnlocked: StateFlow<Boolean> = _legacyIconUnlocked.asStateFlow()

    fun unlockLegacyIcon() {
        prefs.edit().putBoolean(KEY_LEGACY_ICON_UNLOCKED, true).apply()
        _legacyIconUnlocked.value = true
    }

    fun unlockIdeas() {
        prefs.edit().putBoolean(KEY_IDEAS_UNLOCKED, true).apply()
        _ideasUnlocked.value = true
    }

    private val _greetings = MutableStateFlow(prefs.getBoolean(KEY_GREETINGS, true))

    /** A short hello at the top of the dashboard, for every bike. On unless switched off. */
    val greetings: StateFlow<Boolean> = _greetings.asStateFlow()

    fun setGreetings(on: Boolean) {
        prefs.edit().putBoolean(KEY_GREETINGS, on).apply()
        _greetings.value = on
    }

    private val _internetAllowed = MutableStateFlow(prefs.getBoolean(KEY_INTERNET_ALLOWED, false))

    /**
     * Privacy: whether the app may go online at all. Off by default, so the app stays offline until
     * you turn it on. Android grants the internet permission at install, so this switch is what
     * stops the app using it ([fetchLatestRelease] checks it before connecting).
     */
    val internetAllowed: StateFlow<Boolean> = _internetAllowed.asStateFlow()

    fun setInternetAllowed(on: Boolean) {
        prefs.edit().putBoolean(KEY_INTERNET_ALLOWED, on).apply()
        _internetAllowed.value = on
    }

    private val _rateFromSgd = MutableStateFlow(prefs.getBoolean(KEY_RATE_FROM_SGD, false))

    /**
     * For Malaysian fill-ups: type what the bank charged in SGD and work the rate out, instead of
     * typing the rate. Remembers the last choice on the rate card.
     */
    val rateFromSgd: StateFlow<Boolean> = _rateFromSgd.asStateFlow()

    fun setRateFromSgd(on: Boolean) {
        prefs.edit().putBoolean(KEY_RATE_FROM_SGD, on).apply()
        _rateFromSgd.value = on
    }

    private val _units = MutableStateFlow(loadUnits())

    /** The unit picked for each number on the dashboard; tap a tile to change it. */
    val units: StateFlow<Units> = _units.asStateFlow()

    fun updateUnits(change: (Units) -> Units) {
        _units.update(change)
        val u = _units.value
        prefs.edit()
            .putString(KEY_UNIT_ECONOMY, u.economy.name)
            .putString(KEY_UNIT_DISTANCE_COST, u.distanceCost.name)
            .putString(KEY_UNIT_TIME_COST, u.timeCost.name)
            .putString(KEY_UNIT_PRICE, u.price.name)
            .putString(KEY_UNIT_DISTANCE_TIME, u.distanceTime.name)
            .apply()
    }

    private fun loadUnits() = Units(
        economy = enumOr(KEY_UNIT_ECONOMY, EconomyUnit.KM_PER_L),
        distanceCost = enumOr(KEY_UNIT_DISTANCE_COST, DistanceCostUnit.PER_KM),
        timeCost = enumOr(KEY_UNIT_TIME_COST, TimeCostUnit.PER_DAY),
        price = enumOr(KEY_UNIT_PRICE, PriceUnit.SGD_PER_L),
        distanceTime = enumOr(KEY_UNIT_DISTANCE_TIME, DistanceTimeUnit.PER_DAY),
    )

    private val _dashboardCards = MutableStateFlow(CardLayout.parse(prefs.getString(KEY_DASHBOARD_CARDS, null)))

    /** Which number cards the dashboard shows, and in what order. The same for every bike. */
    val dashboardCards: StateFlow<CardLayout> = _dashboardCards.asStateFlow()

    fun setDashboardCards(layout: CardLayout) {
        prefs.edit().putString(KEY_DASHBOARD_CARDS, layout.format()).putBoolean(KEY_DASHBOARD_CARDS_TIP_SEEN, true).apply()
        _dashboardCards.value = layout
        _dashboardCardsTipSeen.value = true
    }

    private val _dashboardCardsTipSeen = MutableStateFlow(prefs.getBoolean(KEY_DASHBOARD_CARDS_TIP_SEEN, false))

    /** The "press and hold a card" tip goes away once the cards have been arranged once. */
    val dashboardCardsTipSeen: StateFlow<Boolean> = _dashboardCardsTipSeen.asStateFlow()

    fun markDashboardCardsTipSeen() {
        if (_dashboardCardsTipSeen.value) return
        prefs.edit().putBoolean(KEY_DASHBOARD_CARDS_TIP_SEEN, true).apply()
        _dashboardCardsTipSeen.value = true
    }

    private val _summaryDetails = MutableStateFlow(SummaryDetails.parse(prefs.getString(KEY_SUMMARY_DETAILS, null)))

    /** Which small lines show under the big number after adding a fill-up. The same for every bike. */
    val summaryDetails: StateFlow<SummaryDetails> = _summaryDetails.asStateFlow()

    fun setSummaryDetails(details: SummaryDetails) {
        prefs.edit().putString(KEY_SUMMARY_DETAILS, details.format()).apply()
        _summaryDetails.value = details
    }

    private val _dashboardCharts = MutableStateFlow(ChartLayout.parse(prefs.getString(KEY_DASHBOARD_CHARTS, null)))

    /** Which charts the dashboard shows, and in what order. The same for every bike. */
    val dashboardCharts: StateFlow<ChartLayout> = _dashboardCharts.asStateFlow()

    fun setDashboardCharts(layout: ChartLayout) {
        prefs.edit().putString(KEY_DASHBOARD_CHARTS, layout.format()).putBoolean(KEY_DASHBOARD_CHARTS_TIP_SEEN, true).apply()
        _dashboardCharts.value = layout
        _dashboardChartsTipSeen.value = true
    }

    private val _dashboardChartsTipSeen = MutableStateFlow(prefs.getBoolean(KEY_DASHBOARD_CHARTS_TIP_SEEN, false))

    /** The "press and hold a chart" tip goes away once the charts have been arranged once. */
    val dashboardChartsTipSeen: StateFlow<Boolean> = _dashboardChartsTipSeen.asStateFlow()

    fun markDashboardChartsTipSeen() {
        if (_dashboardChartsTipSeen.value) return
        prefs.edit().putBoolean(KEY_DASHBOARD_CHARTS_TIP_SEEN, true).apply()
        _dashboardChartsTipSeen.value = true
    }

    private val _periodComparisons = MutableStateFlow(prefs.getBoolean(KEY_PERIOD_COMPARISONS, true))

    /** Arrows on the dashboard cards comparing each number with the period before. On unless switched off. */
    val periodComparisons: StateFlow<Boolean> = _periodComparisons.asStateFlow()

    fun setPeriodComparisons(on: Boolean) {
        prefs.edit().putBoolean(KEY_PERIOD_COMPARISONS, on).apply()
        _periodComparisons.value = on
    }

    private inline fun <reified E : Enum<E>> enumOr(key: String, default: E): E =
        enumValues<E>().firstOrNull { it.name == prefs.getString(key, null) } ?: default

    private val _reminderSchedule = MutableStateFlow(loadReminderSchedule())

    /** Which days and at what time reminders arrive (or Off). */
    val reminderSchedule: StateFlow<ReminderSchedule> = _reminderSchedule.asStateFlow()

    fun setReminderSchedule(schedule: ReminderSchedule) {
        saveReminderSchedule(schedule)
        _reminderSchedule.value = schedule
    }

    private fun saveReminderSchedule(s: ReminderSchedule) {
        prefs.edit()
            .putString(KEY_REMINDER_REPEAT, s.kind.name)
            .putInt(KEY_REMINDER_HOUR, s.time.hour)
            .putInt(KEY_REMINDER_MINUTE, s.time.minute)
            .putInt(KEY_REMINDER_EVERY_DAYS, s.everyDays)
            .putLong(KEY_REMINDER_ANCHOR, s.anchor.toEpochDay())
            .putString(KEY_REMINDER_WEEKDAYS, s.weekdays.sorted().joinToString(",") { it.value.toString() })
            .putInt(KEY_REMINDER_MONTH_DAY, s.dayOfMonth)
            .remove(KEY_OLD_REMINDER_FREQUENCY)
            .apply()
    }

    /**
     * The saved schedule. Older versions only had a daily/weekly frequency and an
     * hour; those are turned into a schedule (see [migrateOldReminders]) and saved straight away,
     * so "weekly on today's weekday" stays on the same weekday afterwards.
     */
    private fun loadReminderSchedule(): ReminderSchedule {
        val kind = RepeatKind.entries.firstOrNull { it.name == prefs.getString(KEY_REMINDER_REPEAT, null) }
            ?: return migrateOldReminders(prefs.getString(KEY_OLD_REMINDER_FREQUENCY, null), prefs.getInt(KEY_REMINDER_HOUR, 9), LocalDate.now())
                .also(::saveReminderSchedule)
        val today = LocalDate.now()
        return ReminderSchedule(
            kind = kind,
            time = LocalTime.of(prefs.getInt(KEY_REMINDER_HOUR, 9).coerceIn(0, 23), prefs.getInt(KEY_REMINDER_MINUTE, 0).coerceIn(0, 59)),
            everyDays = prefs.getInt(KEY_REMINDER_EVERY_DAYS, 1).coerceIn(1, MAX_EVERY_DAYS),
            anchor = LocalDate.ofEpochDay(prefs.getLong(KEY_REMINDER_ANCHOR, today.toEpochDay())),
            weekdays = prefs.getString(KEY_REMINDER_WEEKDAYS, null).orEmpty().split(',')
                .mapNotNull { it.toIntOrNull()?.takeIf { d -> d in 1..7 }?.let(DayOfWeek::of) }.toSet()
                .ifEmpty { setOf(today.dayOfWeek) },
            dayOfMonth = prefs.getInt(KEY_REMINDER_MONTH_DAY, today.dayOfMonth).coerceIn(1, 31),
        )
    }

    private val _paperworkReminders = MutableStateFlow(loadPaperworkReminders())

    /**
     * Which paperwork expiries to be reminded about, per bike. Off unless switched on. Each is
     * its own saved setting ("paperwork_remind_<bike id>_<item>"), so full backups include them.
     */
    val paperworkReminders: StateFlow<Map<Long, Set<LegalItem>>> = _paperworkReminders.asStateFlow()

    fun setPaperworkReminder(profileId: Long, item: LegalItem, on: Boolean) {
        prefs.edit().putBoolean(paperworkKey(profileId, item), on).apply()
        _paperworkReminders.value = loadPaperworkReminders()
    }

    private fun loadPaperworkReminders(): Map<Long, Set<LegalItem>> =
        prefs.all.mapNotNull { (key, value) ->
            if (value != true || !key.startsWith(KEY_PAPERWORK_PREFIX)) return@mapNotNull null
            val (id, name) = key.removePrefix(KEY_PAPERWORK_PREFIX).split('_', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            val item = LegalItem.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
            id.toLongOrNull()?.let { it to item }
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }

    private fun paperworkKey(profileId: Long, item: LegalItem) = "$KEY_PAPERWORK_PREFIX${profileId}_${item.name}"

    private val _paperworkLeadDays = MutableStateFlow(prefs.getInt(KEY_PAPERWORK_LEAD_DAYS, DEFAULT_PAPERWORK_LEAD_DAYS))

    /** How many days before a paperwork expiry the reminders start. */
    val paperworkLeadDays: StateFlow<Int> = _paperworkLeadDays.asStateFlow()

    fun setPaperworkLeadDays(days: Int) {
        prefs.edit().putInt(KEY_PAPERWORK_LEAD_DAYS, days).apply()
        _paperworkLeadDays.value = days
    }

    private val _appIcon = MutableStateFlow(appIconNamed(prefs.getString(KEY_APP_ICON, null)))

    /** The launcher icon picked in Personalisation. */
    val appIcon: StateFlow<AppIcon> = _appIcon.asStateFlow()

    fun setAppIcon(icon: AppIcon) {
        prefs.edit().putString(KEY_APP_ICON, icon.name).apply()
        _appIcon.value = icon
    }

    private val _appearances = MutableStateFlow(loadAppearances())

    /**
     * How the app looks, remembered per bike (see [Profiles.appearance] for the one showing).
     * Each bike's settings are saved under the usual keys with "@<bike id>" on the end, so full
     * backups include them. The plain keys hold the look from before it was per bike: bikes that
     * haven't been changed since still show that, so nothing changed on updating.
     */
    val appearances: StateFlow<Appearances> = _appearances.asStateFlow()

    /** Changes one bike's look. */
    fun updateAppearance(profileId: Long, change: (AppearanceSettings) -> AppearanceSettings) {
        setAppearance(profileId, change(_appearances.value.of(profileId)))
    }

    /** Gives a bike this look, e.g. a new bike starting from the one that was showing. */
    fun setAppearance(profileId: Long, a: AppearanceSettings) {
        fun k(base: String) = appearanceKey(base, profileId)
        prefs.edit()
            .putString(k(KEY_THEME_MODE), a.mode.name)
            .putBoolean(k(KEY_PURE_BLACK), a.pureBlack)
            .putBoolean(k(KEY_WALLPAPER), a.wallpaper)
            .putInt(k(KEY_PRIMARY), a.primary.toArgb())
            .putInt(k(KEY_ACCENT), a.accent.toArgb())
            .putString(k(KEY_PROGRESS_STYLE), a.progressStyle.name)
            .putString(k(KEY_BACKGROUND_STYLE), a.backgroundStyle.name)
            .putBoolean(k(KEY_BACKGROUND_PARALLAX), a.backgroundParallax)
            .putFloat(k(KEY_BACKGROUND_MOVEMENT), a.backgroundMovement)
            .putFloat(k(KEY_BACKGROUND_SPEED), a.backgroundSpeed)
            .putString(k(KEY_BACKGROUND_TRACK), a.backgroundTrack.name)
            .putString(k(KEY_BACKGROUND_RAIN), a.backgroundRain.name)
            .apply()
        _appearances.update { it.copy(perBike = it.perBike + (profileId to a)) }
    }

    /** Forgets a deleted bike's look. */
    fun forgetAppearance(profileId: Long) {
        val suffix = "@$profileId"
        val edit = prefs.edit()
        prefs.all.keys.filter { it.endsWith(suffix) && it.removeSuffix(suffix) in APPEARANCE_KEYS }.forEach(edit::remove)
        edit.apply()
        _appearances.update { it.copy(perBike = it.perBike - profileId) }
    }

    private fun loadAppearances(): Appearances {
        val ids = prefs.all.keys.mapNotNull { key ->
            val (base, id) = key.split('@', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            if (base in APPEARANCE_KEYS) id.toLongOrNull() else null
        }.toSet()
        return Appearances(fallback = loadAppearance(null), perBike = ids.associateWith { loadAppearance(it) })
    }

    /** The bike's own look; any part it hasn't saved comes from the plain (pre per-bike) keys. */
    private fun loadAppearance(profileId: Long?): AppearanceSettings {
        fun k(base: String): String =
            profileId?.let { appearanceKey(base, it) }?.takeIf(prefs::contains) ?: base
        // Version 0.1+ had one "colour theme" setting; carry it over to the matching colours.
        val old = prefs.getString(KEY_OLD_COLOR_THEME, null)
        val default = when (old) {
            "YAMAHA_BLUE" -> ColorPreset.YAMAHA
            "RACING_RED" -> ColorPreset.HONDA
            "MIDNIGHT" -> ColorPreset.YAMAHA
            "FOREST" -> ColorPreset.KAWASAKI
            else -> ColorPreset.MONOCHROME
        }
        return AppearanceSettings(
            mode = ThemeMode.entries.firstOrNull { it.name == prefs.getString(k(KEY_THEME_MODE), null) } ?: ThemeMode.SYSTEM,
            pureBlack = prefs.getBoolean(k(KEY_PURE_BLACK), false),
            wallpaper = WallpaperSupported && prefs.getBoolean(k(KEY_WALLPAPER), old == "WALLPAPER"),
            primary = Color(prefs.getInt(k(KEY_PRIMARY), default.primary.toArgb())),
            accent = Color(prefs.getInt(k(KEY_ACCENT), default.accent.toArgb())),
            progressStyle = ProgressStyle.fromName(prefs.getString(k(KEY_PROGRESS_STYLE), null)),
            backgroundStyle = BackgroundStyle.fromName(prefs.getString(k(KEY_BACKGROUND_STYLE), null)),
            backgroundParallax = prefs.getBoolean(k(KEY_BACKGROUND_PARALLAX), true),
            backgroundMovement = prefs.getFloat(k(KEY_BACKGROUND_MOVEMENT), 1f).coerceIn(MIN_MOVEMENT, MAX_MOVEMENT),
            backgroundSpeed = prefs.getFloat(k(KEY_BACKGROUND_SPEED), 1f).coerceIn(MIN_SPEED, MAX_SPEED),
            backgroundTrack = RaceTrack.fromName(prefs.getString(k(KEY_BACKGROUND_TRACK), null)),
            backgroundRain = RainDirection.fromName(prefs.getString(k(KEY_BACKGROUND_RAIN), null)),
        )
    }

    /** The style Random picked on the last launch, if any. */
    fun lastRandomBackground(): String? = prefs.getString(KEY_RANDOM_BACKGROUND_LAST, null)

    fun setLastRandomBackground(name: String) {
        prefs.edit().putString(KEY_RANDOM_BACKGROUND_LAST, name).apply()
    }

    private fun appearanceKey(base: String, profileId: Long) = "$base@$profileId"

    /** Every saved setting, for a full backup. */
    fun backup(): SettingsBackup = SettingsBackup(
        prefs.all.mapNotNull { (key, value) ->
            when (value) {
                is Boolean -> key to "b:$value"
                is Int -> key to "i:$value"
                is Long -> key to "l:$value"
                is Float -> key to "f:$value"
                is String -> key to "s:$value"
                else -> null
            }
        }.toMap(),
    )

    /** Replaces every setting with the backup's, and shows them straight away. */
    fun restore(backup: SettingsBackup) {
        val edit = prefs.edit().clear()
        backup.values.forEach { (key, coded) ->
            val value = coded.drop(2)
            when (coded.take(2)) {
                "b:" -> edit.putBoolean(key, value.toBoolean())
                "i:" -> value.toIntOrNull()?.let { edit.putInt(key, it) }
                "l:" -> value.toLongOrNull()?.let { edit.putLong(key, it) }
                "f:" -> value.toFloatOrNull()?.let { edit.putFloat(key, it) }
                "s:" -> edit.putString(key, value)
            }
        }
        edit.commit()
        _activeProfileId.value = prefs.getLong(KEY_ACTIVE_PROFILE, NO_PROFILE)
        _ideasUnlocked.value = prefs.getBoolean(KEY_IDEAS_UNLOCKED, false)
        _legacyIconUnlocked.value = prefs.getBoolean(KEY_LEGACY_ICON_UNLOCKED, false)
        _greetings.value = prefs.getBoolean(KEY_GREETINGS, true)
        _rateFromSgd.value = prefs.getBoolean(KEY_RATE_FROM_SGD, false)
        _internetAllowed.value = prefs.getBoolean(KEY_INTERNET_ALLOWED, false)
        _units.value = loadUnits()
        _dashboardCards.value = CardLayout.parse(prefs.getString(KEY_DASHBOARD_CARDS, null))
        _dashboardCardsTipSeen.value = prefs.getBoolean(KEY_DASHBOARD_CARDS_TIP_SEEN, false)
        _dashboardCharts.value = ChartLayout.parse(prefs.getString(KEY_DASHBOARD_CHARTS, null))
        _summaryDetails.value = SummaryDetails.parse(prefs.getString(KEY_SUMMARY_DETAILS, null))
        _dashboardChartsTipSeen.value = prefs.getBoolean(KEY_DASHBOARD_CHARTS_TIP_SEEN, false)
        _periodComparisons.value = prefs.getBoolean(KEY_PERIOD_COMPARISONS, true)
        _appearances.value = loadAppearances()
        _reminderSchedule.value = loadReminderSchedule()
        _appIcon.value = appIconNamed(prefs.getString(KEY_APP_ICON, null))
        _tripKm.value = loadTripKm()
        _paperworkReminders.value = loadPaperworkReminders()
        _paperworkLeadDays.value = prefs.getInt(KEY_PAPERWORK_LEAD_DAYS, DEFAULT_PAPERWORK_LEAD_DAYS)
    }

    companion object {
        const val NO_PROFILE = -1L
        private const val KEY_TRIP_KM = "trip_km"

        /** Not [KEY_TRIP_KM]: that one may still hold a value from before profiles, which would hide the bike's own trip. */
        private const val KEY_SAVINGS_TRIP_KM = "savings_trip_km"
        private const val KEY_ACTIVE_PROFILE = "active_profile"
        private const val KEY_IDEAS_UNLOCKED = "ideas_unlocked"
        private const val KEY_LEGACY_ICON_UNLOCKED = "legacy_icon_unlocked"
        private const val KEY_GREETINGS = "greetings"
        private const val KEY_RATE_FROM_SGD = "rate_from_sgd"
        private const val KEY_INTERNET_ALLOWED = "internet_allowed"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_PURE_BLACK = "pure_black"
        private const val KEY_WALLPAPER = "wallpaper_colors"
        private const val KEY_PRIMARY = "primary_color"
        private const val KEY_ACCENT = "accent_color"
        private const val KEY_PROGRESS_STYLE = "progress_style"
        private const val KEY_BACKGROUND_STYLE = "background_style"
        private const val KEY_BACKGROUND_PARALLAX = "background_parallax"
        private const val KEY_BACKGROUND_MOVEMENT = "background_movement"
        private const val KEY_BACKGROUND_SPEED = "background_speed"
        private const val KEY_BACKGROUND_TRACK = "background_track"
        private const val KEY_BACKGROUND_RAIN = "background_rain"
        /** Random's pick on the last launch, so the next one picks something else. */
        private const val KEY_RANDOM_BACKGROUND_LAST = "random_background_last"
        private const val KEY_OLD_COLOR_THEME = "color_theme"

        /** The settings saved per bike, as "<key>@<bike id>". */
        private val APPEARANCE_KEYS = setOf(
            KEY_THEME_MODE, KEY_PURE_BLACK, KEY_WALLPAPER, KEY_PRIMARY, KEY_ACCENT, KEY_PROGRESS_STYLE, KEY_BACKGROUND_STYLE,
            KEY_BACKGROUND_PARALLAX, KEY_BACKGROUND_MOVEMENT, KEY_BACKGROUND_SPEED, KEY_BACKGROUND_TRACK, KEY_BACKGROUND_RAIN,
        )
        private const val KEY_UNIT_ECONOMY = "unit_economy"
        private const val KEY_UNIT_DISTANCE_COST = "unit_distance_cost"
        private const val KEY_UNIT_TIME_COST = "unit_time_cost"
        private const val KEY_UNIT_PRICE = "unit_price"
        private const val KEY_UNIT_DISTANCE_TIME = "unit_distance_time"
        /** The dashboard cards' order, hidden ones marked with "!" (see [CardLayout.format]). */
        private const val KEY_DASHBOARD_CARDS = "dashboard_cards"
        private const val KEY_DASHBOARD_CARDS_TIP_SEEN = "dashboard_cards_tip_seen"
        /** The dashboard charts' order, in the same form as the cards' (see [ChartLayout.format]). */
        private const val KEY_DASHBOARD_CHARTS = "dashboard_charts"
        private const val KEY_DASHBOARD_CHARTS_TIP_SEEN = "dashboard_charts_tip_seen"
        private const val KEY_PERIOD_COMPARISONS = "period_comparisons"
        /** The fill-up summary's detail lines (see [SummaryDetails.format]). */
        private const val KEY_SUMMARY_DETAILS = "fill_summary_details"
        /** Replaced by [KEY_REMINDER_REPEAT] and friends; only read when upgrading. */
        private const val KEY_OLD_REMINDER_FREQUENCY = "reminder_frequency"
        private const val KEY_REMINDER_REPEAT = "reminder_repeat"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_REMINDER_EVERY_DAYS = "reminder_every_days"
        private const val KEY_REMINDER_ANCHOR = "reminder_anchor"
        private const val KEY_REMINDER_WEEKDAYS = "reminder_weekdays"
        private const val KEY_REMINDER_MONTH_DAY = "reminder_month_day"
        private const val KEY_APP_ICON = "app_icon"
        private const val KEY_PAPERWORK_PREFIX = "paperwork_remind_"
        private const val KEY_PAPERWORK_LEAD_DAYS = "paperwork_lead_days"

        @Volatile
        private var instance: Settings? = null

        fun get(context: Context): Settings =
            instance ?: synchronized(this) {
                instance ?: Settings(context.applicationContext).also { instance = it }
            }
    }
}

/** Every bike's look: its own, or [fallback] (the look from before it was per bike) if it has none. */
data class Appearances(
    val fallback: AppearanceSettings = AppearanceSettings(),
    val perBike: Map<Long, AppearanceSettings> = emptyMap(),
) {
    fun of(profileId: Long?): AppearanceSettings = profileId?.let(perBike::get) ?: fallback
}
