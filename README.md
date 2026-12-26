# GLP-1 Tracker & Prices for Android

The Android app of [GLP1Prices.co](https://glp1prices.co): what US pharmacies and online clinics charge for brand-name GLP-1 medicines when you pay cash.

- **Track**: a log for a GLP-1 pill (Foundayo, the Wegovy pill) or a weekly shot, with a calendar, a private reminder, the supply left and what the next refill costs at your dose. It stays on the phone.
- **Prices**: Zepbound, Wegovy, Ozempic, Mounjaro, Foundayo and Glemway, every provider side by side. Filter by state, injection or pill, and online clinic or pharmacy.
- **By dose**: what each strength costs, lowest first.
- **Saved**: prices you follow, and refill reminders that name no medicine.

Kotlin and Jetpack Compose, Android 8 and later, no accounts, no ads, no tracking. It compares prices and gives no medical advice.

## Data

The app carries a copy of the prices (`app/src/main/assets/feed.json`) and refreshes it from the public feed, `https://glp1prices.co/api/v1/app`: FDA-approved, brand-name medicines only. Each price is read on the provider's own page and carries the day it was read.

## Build

`gradle assembleDebug` with Gradle 9.9 and JDK 21. Every push runs the tests, builds the release, walks through it on an emulator (`scripts/walk.py`) and keeps the unsigned bundle and the pictures as a release.
