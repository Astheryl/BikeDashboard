package com.astheral.bikedashboard.ui.edit

import com.astheral.bikedashboard.calc.myPricePerLitre
import com.astheral.bikedashboard.calc.sgPricePerLitre
import com.astheral.bikedashboard.calc.totalCostSgd
import com.astheral.bikedashboard.calc.totalLitres
import com.astheral.bikedashboard.data.Country
import com.astheral.bikedashboard.data.DEFAULT_TANK_LITRES
import com.astheral.bikedashboard.data.FillUp
import com.astheral.bikedashboard.data.standardGrade
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

enum class Field {
    ODOMETER, SG_LITRES, SG_COST, SG_BEFORE_DISCOUNT, MY_LITRES, RM_PAID, RATE, SGD_CHARGED, RM_CHARGED,
    LEGACY_MY_COST, UNSPLIT_LITRES, UNSPLIT_COST, BARS_LEFT, RESERVE_KM,
}

/**
 * What's typed into the add/edit form, as text so half-typed numbers are kept.
 *
 * Old fill-ups from the spreadsheet can have shapes new ones don't: a Malaysian
 * fill-up with only an SGD cost (before RM amounts were recorded) and a mixed one
 * with one total for both countries. Those get their own fields while being edited.
 */
data class FillUpForm(
    val date: LocalDate,
    val country: Country,
    val odometer: String = "",
    val sgLitres: String = "",
    /** In Singapore, what you actually paid (after any discount). This is the cost. */
    val sgCost: String = "",
    /** Optional, Singapore only: the price before a card or membership discount, kept just for tracking. */
    val sgBeforeDiscount: String = "",
    val myLitres: String = "",
    val rmPaid: String = "",
    val rate: String = "",
    /** What your bank charged in SGD for the RM paid, when the rate is worked out from it. */
    val sgdCharged: String = "",
    /** Work the rate out from [rmPaid] ÷ [sgdCharged] instead of typing it. Remembered in Settings. */
    val rateFromSgd: Boolean = false,
    val rmCharged: String = "",
    val noSpecialTrip: Boolean = false,
    /** Filled to full. A partial fill's economy is worked out at the next full tank. */
    val fullTank: Boolean = true,
    /** The petrol brand picked, or blank for none. */
    val brand: String = "",
    /** The fuel grade picked, or blank for none. */
    val grade: String = "",
    val barsLeft: String = "",
    val reserveKm: String = "",
    /** Old MY fill-up with no RM amounts: its SGD cost is edited directly. */
    val legacyMy: Boolean = false,
    val legacyMyCost: String = "",
    /** Old mixed fill-up with one total for both countries. */
    val legacyMixed: Boolean = false,
    val unsplitLitres: String = "",
    val unsplitCost: String = "",
) {
    val hasSgPart get() = country == Country.SG || (country == Country.MIXED && !legacyMixed)
    val hasMyPart get() = country == Country.MY || (country == Country.MIXED && !legacyMixed)

    /** Switching country turns an old-style fill-up into a normal one. */
    fun withCountry(new: Country): FillUpForm {
        if (new == country) return this
        // A brand sold in both countries (Shell, Caltex) is kept; the grade only if the new country sells it.
        val newBrand = brand.takeIf { it in brandsFor(new).all }.orEmpty()
        val newGrade = grade.takeIf { it in gradesFor(new) }.orEmpty()
        return copy(country = new, legacyMy = false, legacyMixed = false, brand = newBrand, grade = newGrade)
    }

    /**
     * Switches between typing the rate and typing what the bank charged in SGD, carrying the
     * answer across when it can be worked out from the other one.
     */
    fun withRateFromSgd(on: Boolean): FillUpForm {
        if (on == rateFromSgd) return this
        val paid = parseNumber(rmPaid)?.takeIf { it > 0 }
        return if (on) {
            val r = parseNumber(rate)?.takeIf { it > 0 }
            copy(rateFromSgd = true, sgdCharged = sgdCharged.ifBlank { if (paid != null && r != null) money(paid / r) else "" })
        } else {
            val sgd = parseNumber(sgdCharged)?.takeIf { it > 0 }
            copy(rateFromSgd = false, rate = if (paid != null && sgd != null) rateText(paid / sgd) else rate)
        }
    }

    /** The rate as typed, or worked out from RM paid ÷ SGD charged. Null until it can be. */
    val effectiveRate: Double?
        get() = if (rateFromSgd) {
            val paid = parseNumber(rmPaid)
            val sgd = parseNumber(sgdCharged)
            if (paid != null && paid > 0 && sgd != null && sgd > 0) paid / sgd else null
        } else parseNumber(rate)?.takeIf { it > 0 }

    companion object {
        fun from(fill: FillUp): FillUpForm {
            val legacyMixed = fill.country == Country.MIXED && fill.unsplitLitres != null
            val legacyMy = fill.country == Country.MY && (fill.rmCharged == null || fill.rmPerSgd == null)
            return FillUpForm(
                date = fill.date,
                country = fill.country,
                odometer = fill.odometerKm.toString(),
                sgLitres = text(fill.sgLitres),
                sgCost = text(fill.sgCostSgd),
                sgBeforeDiscount = text(fill.sgBeforeDiscountSgd),
                myLitres = text(fill.myLitres),
                rmPaid = text(fill.rmPaid),
                rate = rateText(fill.rmPerSgd),
                rmCharged = text(fill.rmCharged),
                sgdCharged = fill.rmPaid?.let { paid -> fill.rmPerSgd?.takeIf { it > 0 }?.let { money(paid / it) } }.orEmpty(),
                noSpecialTrip = fill.noSpecialTrip,
                fullTank = fill.fullTank,
                brand = fill.brand.orEmpty(),
                grade = standardGrade(fill.country, fill.fuelGrade).orEmpty(),
                barsLeft = fill.barsLeft?.toString().orEmpty(),
                reserveKm = text(fill.reserveKm),
                legacyMy = legacyMy,
                legacyMyCost = if (legacyMy) text(fill.myCostSgd) else "",
                legacyMixed = legacyMixed,
                unsplitLitres = text(fill.unsplitLitres),
                unsplitCost = text(fill.unsplitCostSgd),
            )
        }

        /** Rates worked out from the spreadsheet have many decimals; 4 is plenty to show. */
        fun rateText(rate: Double?): String = rate?.let { text((it * 10_000).roundToInt() / 10_000.0) }.orEmpty()

        /** An SGD amount to 2 decimals, e.g. "21.35". */
        fun money(value: Double): String = text(Math.round(value * 100) / 100.0)

        private fun text(value: Double?): String = value?.let {
            if (it == Math.rint(it)) it.toLong().toString() else it.toString()
        }.orEmpty()
    }
}

/** Reads "12.3" or "12,3". Blank is null. */
fun parseNumber(text: String): Double? = text.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()

sealed interface FormResult {
    data class Ok(val fillUp: FillUp) : FormResult
    data class Invalid(val errors: Map<Field, String>) : FormResult
}

/**
 * Turns the form into a [FillUp], or says which fields are missing or not numbers.
 * [base] is the fill-up being edited, so its id and hidden spreadsheet values are kept.
 */
fun FillUpForm.toFillUp(base: FillUp?): FormResult {
    val errors = mutableMapOf<Field, String>()

    fun required(field: Field, text: String): Double? {
        val value = parseNumber(text)
        when {
            text.isBlank() -> errors[field] = "Required"
            value == null -> errors[field] = "Not a number"
            value <= 0 -> errors[field] = "Must be more than 0"
            else -> return value
        }
        return null
    }

    fun optional(field: Field, text: String): Double? {
        if (text.isBlank()) return null
        val value = parseNumber(text)
        if (value == null || value < 0) errors[field] = "Not a number"
        return value
    }

    val odometer = odometer.trim().toIntOrNull()
    when {
        this.odometer.isBlank() -> errors[Field.ODOMETER] = "Required"
        odometer == null || odometer <= 0 -> errors[Field.ODOMETER] = "Whole km, e.g. 163903"
    }

    val sgLitres = if (hasSgPart) required(Field.SG_LITRES, sgLitres) else null
    // What you paid is the cost; the price before a discount is optional and only kept for tracking.
    val sgCost = if (hasSgPart) required(Field.SG_COST, sgCost) else null
    val sgBefore = if (country == Country.SG) optional(Field.SG_BEFORE_DISCOUNT, sgBeforeDiscount)?.takeIf { it > 0 } else null

    val myLitres = if (hasMyPart) required(Field.MY_LITRES, myLitres) else null
    val newStyleMy = hasMyPart && !(country == Country.MY && legacyMy)
    // Working the rate out from the SGD charged needs RM paid; otherwise RM paid is optional.
    val rmPaid = when {
        !newStyleMy -> null
        rateFromSgd -> required(Field.RM_PAID, rmPaid)
        else -> optional(Field.RM_PAID, rmPaid)
    }
    val rate = when {
        !newStyleMy -> null
        rateFromSgd -> required(Field.SGD_CHARGED, sgdCharged)?.let { sgd -> rmPaid?.let { it / sgd } }
        else -> required(Field.RATE, rate)
    }
    val rmCharged = if (newStyleMy) required(Field.RM_CHARGED, rmCharged) else null
    val legacyMyCost = if (hasMyPart && !newStyleMy) required(Field.LEGACY_MY_COST, legacyMyCost) else null
    val myCost = when {
        rmCharged != null && rate != null -> rmCharged / rate
        else -> legacyMyCost
    }

    val unsplitLitres = if (country == Country.MIXED && legacyMixed) required(Field.UNSPLIT_LITRES, unsplitLitres) else null
    val unsplitCost = if (country == Country.MIXED && legacyMixed) required(Field.UNSPLIT_COST, unsplitCost) else null

    val bars = if (barsLeft.isBlank()) null else barsLeft.trim().toIntOrNull().also {
        if (it == null || it < 0) errors[Field.BARS_LEFT] = "Whole number of bars"
    }
    val reserve = optional(Field.RESERVE_KM, reserveKm)

    if (errors.isNotEmpty() || odometer == null) return FormResult.Invalid(errors)

    val keepOldMixedRm = country == Country.MIXED && legacyMixed
    val fill = (base ?: FillUp(date = date, country = country, odometerKm = odometer)).copy(
        date = date,
        country = country,
        odometerKm = odometer,
        sgLitres = sgLitres,
        sgCostSgd = sgCost,
        myLitres = myLitres,
        myCostSgd = if (hasMyPart) myCost else null,
        // Old mixed fill-ups keep the RM record they were imported with.
        rmPaid = if (keepOldMixedRm) base?.rmPaid else rmPaid,
        rmPerSgd = if (keepOldMixedRm) base?.rmPerSgd else rate,
        rmCharged = if (keepOldMixedRm) base?.rmCharged else rmCharged,
        unsplitLitres = unsplitLitres,
        unsplitCostSgd = unsplitCost,
        barsLeft = bars,
        reserveKm = reserve?.takeIf { it > 0 },
        noSpecialTrip = if (country == Country.SG) false else noSpecialTrip,
        fullTank = fullTank,
        // New fill-ups are Singapore or Malaysia; old mixed ones don't get a brand or grade.
        brand = brand.trim().takeIf { it.isNotEmpty() && country != Country.MIXED },
        sgBeforeDiscountSgd = sgBefore,
        fuelGrade = grade.trim().takeIf { it.isNotEmpty() && country != Country.MIXED },
    )
    return FormResult.Ok(fill)
}

/** The previous full tank before a fill-up, and the partial fills since it. */
data class SegmentBefore(val previousFull: FillUp, val partials: List<FillUp>)

/**
 * The stretch [fill] closes as a full tank: the latest full tank among [others] before it (by
 * date, then odometer, the order everything else uses), and the partial fills after that one.
 * Null when there's no earlier full tank.
 */
fun segmentBefore(fill: FillUp, others: List<FillUp>): SegmentBefore? {
    val earlier = others.sortedWith(compareBy({ it.date }, { it.odometerKm }))
        .filter { comesBefore(it, fill.date, fill.odometerKm) }
    val fullIndex = earlier.indexOfLast { it.fullTank }
    if (fullIndex < 0) return null
    return SegmentBefore(earlier[fullIndex], earlier.drop(fullIndex + 1))
}

/** True when [other] came before a fill-up on [date] at [odometerKm]: an earlier day, or lower km that day. */
fun comesBefore(other: FillUp, date: LocalDate, odometerKm: Int): Boolean =
    other.date < date || (other.date == date && other.odometerKm < odometerKm)

/** Extra a full tank can take when you squeeze fuel in, on top of its stated size. */
const val SQUEEZE_LITRES = 0.5

/**
 * Things that look wrong but might be right. The form shows these and lets you save anyway.
 * [others] is every other fill-up in the app (not the one being edited).
 */
fun warningsFor(fill: FillUp, others: List<FillUp>, today: LocalDate, tankLitres: Double = DEFAULT_TANK_LITRES): List<String> {
    val warnings = mutableListOf<String>()
    val sorted = others.sortedWith(compareBy({ it.date }, { it.odometerKm }))
    // Fill-ups on the same day are ordered by odometer, like everywhere else in the app, so the
    // first of two on one day isn't compared with the second.
    val previous = sorted.lastOrNull { comesBefore(it, fill.date, fill.odometerKm) }
    val next = sorted.firstOrNull { it.date > fill.date || (it.date == fill.date && it.odometerKm > fill.odometerKm) }

    if (fill.date.isAfter(today)) warnings += "The date is in the future."
    if (others.any { it.date == fill.date && it.odometerKm == fill.odometerKm }) {
        warnings += "There's already a fill-up on this date with the same odometer reading."
    }

    if (previous != null && fill.odometerKm <= previous.odometerKm) {
        warnings += "The odometer isn't higher than the previous fill-up (${previous.odometerKm} km on ${previous.date.format(DAY)})."
    }
    // Distance and economy are only known for a full tank, measured from the previous full tank.
    val segment = if (fill.fullTank) segmentBefore(fill, sorted) else null
    if (segment != null && previous != null && fill.odometerKm > previous.odometerKm) {
        val distance = fill.odometerKm - segment.previousFull.odometerKm
        val since = if (segment.partials.isEmpty()) "the last fill-up" else "the last full tank"
        if (distance > 500) warnings += "That's $distance km since $since, more than a tank usually lasts."
        val kmPerLitre = distance / (segment.partials.sumOf { it.totalLitres } + fill.totalLitres)
        if (kmPerLitre < 15 || kmPerLitre > 35) {
            warnings += "That works out to ${fmt(1, kmPerLitre)} km/L, which is unusual."
        }
    }
    if (next != null && fill.odometerKm >= next.odometerKm) {
        warnings += "The odometer is higher than the next fill-up (${next.odometerKm} km on ${next.date.format(DAY)})."
    }

    if (fill.totalLitres > tankLitres + SQUEEZE_LITRES) {
        warnings += "${fmt(2, fill.totalLitres)} L is more than the ${fmt(1, tankLitres)} L tank holds."
    }
    fill.sgPricePerLitre?.let {
        if (it < 1.5 || it > 4.0) warnings += "Singapore price works out to S$${fmt(2, it)}/L, which is unusual."
    }
    fill.myPricePerLitre?.let {
        if (it < 0.4 || it > 3.0) warnings += "Malaysia price works out to S$${fmt(2, it)}/L, which is unusual."
    }
    fill.rmPerSgd?.let {
        if (it < 2.5 || it > 4.0) warnings += "A rate of ${fmt(4, it)} RM per SGD is unusual."
    }
    val sgBefore = fill.sgBeforeDiscountSgd
    val sgPaid = fill.sgCostSgd
    if (sgBefore != null && sgPaid != null && sgBefore < sgPaid) {
        warnings += "What you paid (S$${fmt(2, sgPaid)}) is more than the price before discount (S$${fmt(2, sgBefore)})."
    }
    val rmPaid = fill.rmPaid
    val rmCharged = fill.rmCharged
    if (rmPaid != null && rmCharged != null && rmCharged > rmPaid) {
        warnings += "The pump charged more (RM ${fmt(2, rmCharged)}) than you paid (RM ${fmt(2, rmPaid)})."
    }
    if (fill.barsLeft != null && fill.reserveKm != null) {
        warnings += "Both bars left and km on reserve are filled in. Usually it's one or the other."
    }
    if (fill.totalCostSgd <= 0) warnings += "The cost is zero."
    return warnings
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

private fun fmt(digits: Int, value: Double) = String.format(Locale.ENGLISH, "%.${digits}f", value)
