# World Time Board

An Android app and Home screen widget (Android 8 or later). It shows the time, sky, weather, sunrise and sunset of up to 4 cities.
It has no account, no ads and no tracking. Weather and city search come from Open-Meteo.com.

## Keep the `key` folder private

`key/` holds the signing key and its password. Only an app signed with this key can update the one on your phone.
Keep a copy somewhere safe, and never put it in a public GitHub repo. `.gitignore` already leaves it out.

## Build it again

On Ubuntu 24.04:

    sudo apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java openjdk-21-jdk-headless
    sh build.sh

This makes `WorldTimeBoard.apk`. Before each new version, raise `versionCode` in `AndroidManifest.xml`.

## What is where

- `Sky.java`: the sun's height, the colors, sunrise and sunset
- `Board.java`: the layout and drawing for every size
- `BoardWidget.java`: the widget
- `MainActivity.java`, `BoardView.java`: the app's screen
- `Store.java`, `WeatherJob.java`: cities, settings, weather
- `preview/run.sh <folder>`: draws previews on a computer and checks for cut text (needs `fonts-roboto`)

## Before you sell it

Open-Meteo's free service is for non-commercial use. Check its terms first.
