# Bike Dashboard

A private fuel and servicing tracker for motorbikes, made for riders who fill up in Singapore and
Malaysia. It started as a replacement for a Google Sheet that tracked a Yamaha R3's fill-ups, and grew
into a full Android app.

> **Built mostly with Claude.** Nearly all of the code, tests and design work in this repo was written
> by [Claude Code](https://claude.com/claude-code) (Anthropic's AI coding assistant), directed and
> tested by the owner. Commits made this way carry a `Co-Authored-By: Claude` line.

Everything stays on your phone. There's no account, no server, no ads and no tracking. The app stays
offline unless you switch on internet access under Settings > Privacy, which is only used to check for
updates when you tap it, and never sends your data. Your data only leaves the
device when you export a backup yourself.

## Download

Get the latest APK from [Releases](https://github.com/Astheryl/BikeDashboard/releases/latest).

| Version | File | Virus scan | SHA-256 |
|---|---|---|---|
| 1.0.5 | [BikeDashboard-1.0.5.apk](https://github.com/Astheryl/BikeDashboard/releases/download/v1.0.5/BikeDashboard-1.0.5.apk) | [VirusTotal: 0/67 clean](https://www.virustotal.com/gui/file/1d3f79faf6a8c337643e7b64cdd0934803e40b576ead7d51bfd86096d3504a18) | `1d3f79faf6a8c337643e7b64cdd0934803e40b576ead7d51bfd86096d3504a18` |

To install, open the APK on your phone and allow installing from that source when Android asks. To check
your download matches, compare its SHA-256 with the one above.

## Features

**Fill-ups**
- Quick entry, one question per card, in the order you do it at the pump: date, where, what you pumped
  and paid, odometer, then fuel left.
- **Singapore:** litres (with Full Tank?, an optional brand: Shell, Esso, SPC, or Caltex and Sinopec
  under Others, and the fuel grade) → what you paid, plus an optional price before discount to track
  card and membership discounts.
- **Malaysia:** RM paid → exchange rate (remembers your last one) → RM the pump charged, converted to SGD
  → litres, with an optional brand (Petronas, Shell, Petron, or Caltex and BHPetrol under Others) and grade.
- **Fuel grades** follow the brand you picked, like Shell V-Power, Esso Synergy 98 or Petronas Primax 97.
- Partial fills are handled properly: economy is worked out at your next full tank.
- Warnings for values that look wrong (too many litres for the tank, odd km/L, odd price per litre),
  which you can override.

**Dashboard and history**
- Last fill, week, month (rolling 7 and 30 days) and lifetime summaries: km/L, cost per KM, cost per day
  and km per day, with optional arrows comparing each card with the period before.
- Petrol savings from filling up in Malaysia, minus the trip cost.
- Charts for economy, price per litre, spend by country, KM Daily, costs and savings. Arrange or hide
  any chart or card, and tap a card for a detailed breakdown.
- Full history of fill-ups, grouped by month, with edit and delete.

**Servicing and paperwork**
- Service records, oil changes and repairs, with intervals by km or days and editable categories.
- Reminders for services that are due and for paperwork expiries (road tax, insurance and so on).
- Bike details, filled in for you from your LTA log card PDF.

**More than one bike**
- Separate profiles for each bike, including rentals, so they don't mix into your own numbers.
- Archive bikes you no longer ride.

**Personalisation**
- Colour presets, AMOLED black, your own primary and accent colours, and app icon choices.
- Animated backgrounds (Racetrack with six tracks, Rain on Visor with a choice of direction or one
  that follows gravity, Night Ride and more) with parallax tilt. "Just the Background" hides everything
  so you can simply watch it.

**Backups**
- Full JSON backup of everything, plus a CSV backup of fill-ups.
- Import from the original spreadsheet and the servicing sheet.

## Tech

- Kotlin, Jetpack Compose, Material 3
- Room (with tested migrations), SharedPreferences settings exposed as `StateFlow`s
- Vico for charts, PdfBox-Android for log card import
- minSdk 26, target/compile SDK 37, one `app` module, no DI framework

## Building

```
./gradlew assembleDebug        # debug APK
./gradlew testDebugUnitTest    # unit tests
./gradlew lintDebug
./gradlew assembleRelease      # release APK: needs your own keystore.properties + keystore, otherwise unsigned
./gradlew bundleRelease        # release bundle (.aab) for Google Play, same signing setup
```

Signing keys, personal data and release APKs are deliberately left out of this repo.

## Contributing

This is a personal project, so **only the owner changes this repository**. Nobody else has push access,
and changes are never merged without the owner's review.

You're still welcome to make changes:
- **Suggest something:** open an issue with the idea or bug.
- **Change it yourself:** fork the repo, make your changes in your fork, and open a pull request. The
  owner may merge it, adapt it or decline it.
- **Keep your own version:** your fork is yours to change, share and build on, under the licence below.

## Licence

Open source under the [MIT License](LICENSE). You can use, copy, change and share the code, including
in your own projects, as long as you keep the copyright and licence notice. It comes with no warranty.
