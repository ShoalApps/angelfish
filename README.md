<a href="https://cuttleapps.github.io/"><picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/cuttletube-dark.svg">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/cuttletube.svg" alt="CuttleTube" width="100%">
</picture></a>

CuttleTube is a YouTube app for Android with no ads. You don't need a Google account. It's one of the
[Cuttle Apps](https://cuttleapps.github.io), and it used to be called Angelfish, and Swordfish before that.

<p>
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/angelfish-home.webp" alt="The learning feed" width="32%">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/angelfish-player.webp" alt="A video with chapters, sponsor segments and a dislike count" width="32%">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/angelfish-sponsorblock.webp" alt="SponsorBlock settings" width="32%">
</p>

## Install

Download an APK from the [latest release](../../releases/latest). `CuttleTube-arm64-v8a.apk` suits nearly every phone from the last few
years, and `CuttleTube-armeabi-v7a.apk` suits older ones. `CuttleTube.apk` works on everything but is much bigger. You need Android 8 or newer.

You can also get it through [Obtainium](https://obtainium.imranr.dev), which picks the right file for your phone:

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.shoalapps.swordfish%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FCuttleApps%2Fcuttletube%22%2C%22author%22%3A%22Cuttle%20Apps%22%2C%22name%22%3A%22CuttleTube%22%2C%22additionalSettings%22%3A%22%7B%5C%22verifyLatestTag%5C%22%3Atrue%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22build%20%5C%5C%5C%5Cd%2B%24%5C%22%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ECuttleTube-.%2B%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22autoApkFilterByArch%5C%22%3Atrue%2C%5C%22versionExtractionRegEx%5C%22%3A%5C%22build-%28%5C%5C%5C%5Cd%2B%29%5C%22%2C%5C%22matchGroupToUse%5C%22%3A%5C%220.1.%241%5C%22%7D%22%7D"><img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/obtainium.png" alt="Get CuttleTube on Obtainium" height="48"></a>

The app checks for a new version once a day. [Cuttle Apps](https://github.com/CuttleApps/cuttleapps) can install updates for you.

## What it does

- SponsorBlock, DeArrow and Return YouTube Dislike
- Background play and picture-in-picture, a sleep timer, fine speed control and repeating a section
- Videos play on a Google Cast or AirPlay TV on the same Wi-Fi, with the phone as the remote
- Subscriptions, playlists, a queue and history without an account. Your YouTube history can be brought in from Google Takeout. Signing in is optional
- Downloads of videos, sound or whole playlists, using yt-dlp and FFmpeg on the phone
- Subscription import and export for NewPipe and Google Takeout
- Audio tracks and captions, where YouTube offers them
- Notifications for new videos, with quiet hours and a daily limit
- Two-pane layouts for tablets and Chromebooks

It can't play everything YouTube does. It doesn't unlock paid videos or play ones with DRM.

### Data use

Videos start at 720p on mobile data. With Android's Data Saver on, downloads over mobile data pause and thumbnails aren't loaded.
Automatic downloads are off to begin with. If you turn them on, they only come from your subscriptions and wait for Wi-Fi and
until you've stopped watching.

### TV mode

Settings → TV mode opens YouTube's own TV layout with ad blocking, SponsorBlock and controller support from
[VacuumTube](https://github.com/shy1132/VacuumTube). On Android TV, open it from the app's tile. It works with a remote, keyboard, touch or controller. You can't cast to it.

VacuumTube is an Electron app. Its modules are in [`tv/vacuumtube`](tv/vacuumtube) under the MIT licence, and
[`tv/build.mjs`](tv/build.mjs) bundles them for Android's WebView with stand-ins for the Electron parts in `tv/shims`. WebView has no
Gamepad API, so the app reads controllers itself and passes them on through `tv/gamepad.js`.

### Nintendo Switch

There's an early homebrew version for the original Switch with Atmosphère. See the [Switch instructions](switch/README.md).

## Working on it

- `./gradlew testDebugUnitTest` runs the unit tests on your computer.
- `./gradlew connectedDebugAndroidTest` drives the app on a phone or emulator. YouTube blocks GitHub's servers, so run the
  tests that need it on a home connection.

Every push to `main` builds a release, which is run on an emulator before it's published. Screenshots and logs go to the
`ci-shots` branch. Put changes people would notice in `app/src/main/assets/whats-new.json`. If that file hasn't changed, the release
lists the commits instead.

Workflows follow new versions of NewPipeExtractor, VacuumTube and the other libraries, and test each one before it's used.

## Languages

The app follows Android's language, or you can pick one in Settings. Most translations were done by machine and some
are incomplete, so missing phrases show in British English. Corrections are welcome: see [tools/README.md](tools/README.md).

## AI disclosure

This app was mostly made by AI. Claude, from Anthropic, wrote most of the code, the tests, the release notes and
this README, and drew the icon. By 28 December 2026 it was credited on 71 of the 81 changes in this repository, not
counting automatic updates. Many of the translations are by machine too. The video code relies on NewPipeExtractor, which other people wrote.

[calamityCocoa](https://github.com/calamityCocoa) decides what the app should do. Each release is tested
automatically on an emulator first, but nobody has read every line of the code, and some features haven't been
tried on a real phone. If something looks wrong, please [open an issue](../../issues).
The app has no AI features and doesn't send anything to an AI company.

## Privacy, licence and support

There are no ads and no tracking. Error reports are off unless you agree to send them. The
[privacy policy](https://cuttleapps.github.io/privacy.html) lists everything the app connects to.

CuttleTube is free software under the GNU General Public License, version 3 or later. It's built
on NewPipeExtractor, which has the same licence. See [LICENSE](LICENSE), and [tv/vacuumtube/LICENSE](tv/vacuumtube/LICENSE) for
VacuumTube (MIT, Copyright (c) 2025-2026 shy).

CuttleTube is not affiliated with, endorsed by or sponsored by Google or YouTube.

If you'd like to give something, there's a [Liberapay page](https://liberapay.com/CuttleApps). It doesn't unlock anything.
