package com.astheral.bikedashboard.data

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration

/**
 * Turns a grade saved by an older version (a brand's name for it, like "V-Power" or "Primax 97")
 * into the plain "RON 97" form every brand now shares. Anything it doesn't recognise is kept.
 */
fun standardGrade(country: Country, grade: String?): String? {
    val raw = grade?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    Regex("""(?<!\d)(92|95|97|98|100)(?!\d)""").find(raw)?.let { return "RON ${it.groupValues[1]}" }
    val premium = if (country == Country.MY) "RON 97" else "RON 98"
    return when (raw.lowercase()) {
        "v-power", "premium", "x-power" -> premium
        else -> raw
    }
}

/** A fill-up with its grade in the standard "RON 95" form. */
fun FillUp.withStandardGrade(): FillUp = copy(fuelGrade = standardGrade(country, fuelGrade))

/**
 * Version 14 renames the fuel grades saved by 1.0.5 ("V-Power", "Synergy 98" …) to the standard
 * "RON 98" form. The table itself doesn't change.
 */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val renames = mutableListOf<Pair<Long, String>>()
        db.query("SELECT id, country, fuelGrade FROM fill_ups WHERE fuelGrade IS NOT NULL").use { c ->
            while (c.moveToNext()) {
                val country = runCatching { Country.valueOf(c.getString(1)) }.getOrDefault(Country.SG)
                val old = c.getString(2)
                val new = standardGrade(country, old)
                if (new != null && new != old) renames += c.getLong(0) to new
            }
        }
        renames.forEach { (id, grade) ->
            db.execSQL("UPDATE fill_ups SET fuelGrade = ? WHERE id = ?", arrayOf<Any>(grade, id))
        }
    }
}
