# World Time Board

[![Build](https://github.com/sajipandalam-wq/world-time-board/actions/workflows/build.yml/badge.svg)](https://github.com/sajipandalam-wq/world-time-board/actions/workflows/build.yml) [![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE) [![Release](https://img.shields.io/github/v/release/sajipandalam-wq/world-time-board)](https://github.com/sajipandalam-wq/world-time-board/releases/latest)

### By SS Creative Studio · AI • Art • Anointing

A world clock for your Home Screen. It shows **Dubai, Kochi and New York**, each with its landmark, by day or by night, its flag, a live yellow clock, the weather, and sunrise and sunset.

![The widget in Small, Medium and Large](images/sizes.png)

- **Landmark pictures** that change from day to night with the real sun in each city
- **Flags, live clocks and weather** for each city, in °C or °F
- **12-hour or 24-hour clock**
- **Your own cities**: change, rename, add or remove (Android app)
- **No account, no ads and no tracking**

---

## 📱 Android: the app

**Download:** the latest APK from [Releases](https://github.com/sajipandalam-wq/world-time-board/releases/latest), or [WorldTimeBoard-1.4.1.apk](download/WorldTimeBoard-1.4.1.apk) (Android 8 or later)

1. Open the file on your phone and allow your browser or Files app to install it.
2. Android may warn that it doesn't know the app. That's because it isn't from a store.
3. Open **World Time Board** and tap **Add to Home screen**. Pick Small, Medium or Large.

You can resize the widget, change cities, switch to °F, and choose a 12-hour or 24-hour clock in the app.

The source code is in [`android/`](android). See [`android/README.md`](android/README.md) for how to build it.

---

## 🍎 iPhone: the Scriptable widget

**Script:** [`World Time Board.js`](iphone/scriptable/World%20Time%20Board.js)

1. Install **Scriptable** from the App Store (free).
2. Open the script above, copy all the text, then in Scriptable tap **+**, paste it, and name it **World Time Board**.
3. Tap the play button once. It shows a preview and saves the pictures.
4. On the Home Screen, add a **Scriptable** widget (Small, Medium or Large).
5. Touch and hold it, tap **Edit Widget**, and set **Script** to **World Time Board**.

To switch to a 24-hour clock or to °F, change `TWELVE_HOUR` or `FAHRENHEIT` at the top of the script.

On iPhone the clocks show seconds, for example 2:52:10 PM. That's the only way an iPhone widget can keep another city's time ticking live.

[`iphone/claude-widget/`](iphone/claude-widget) has the same design as a widget for the Claude app.

---

## 🎨 Design

![Medium widget design](images/mockup-medium.png)

The landmark pictures were made with AI (GPT Image through Higgsfield).

---

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md). Changes are listed in [CHANGELOG.md](CHANGELOG.md).

## License

The code and pictures are under the [MIT License](LICENSE).

---

## Credits

- Weather data by [Open-Meteo.com](https://open-meteo.com/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)). The free service is for non-commercial use only.
- Sunrise and sunset are worked out on the phone from the sun's position.

---

© SS Creative Studio · Saji Pandalam · [Facebook](https://www.facebook.com/sscreativestudio.dxb) · [Instagram](https://instagram.com/sajipandalam) · [YouTube](https://youtube.com/@sajipdm)
