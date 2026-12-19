# Contributing to World Time Board

Thanks for helping. Bug reports, ideas and pull requests are all welcome.

## Report a bug or ask for a feature

Open an [issue](../../issues/new/choose). For a bug, say which phone and Android (or iOS) version you use, which widget size, and what you expected to see.

## Change the code

1. Fork the repo and make a branch.
2. Build it on Ubuntu 24.04:

       sudo apt install aapt zipalign dalvik-exchange libandroid-23-java openjdk-21-jdk-headless
       sh android/ci-build.sh

   This makes an unsigned `android/build/WorldTimeBoard-unsigned.apk`. To install it on a phone, sign it with your own debug key.
3. Optional: `sh android/preview/run.sh <folder>` draws the widget sizes on a computer and checks for cut-off text.
4. Open a pull request. Say what you changed and add a screenshot if it changes how the widget looks. GitHub Actions builds every pull request.

Keep the app free of accounts, ads and tracking.

## Where things are

See [`android/README.md`](android/README.md) for which file does what.

## Releases

Only the maintainer signs release builds, because only an app signed with the same key can update the one already on people's phones.
