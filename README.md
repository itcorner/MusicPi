# MusicPi

A phone app for [MPDRussoundPi](https://github.com/itcorner/MPDRussoundPi), the Raspberry Pi control stack for
Russound multi-room audio systems. One code base for Android and iOS, written in Kotlin Multiplatform with
Compose Multiplatform.

<table>
  <tr>
    <td><img src="docs/screenshots/welcome.png" alt="Welcome screen with the setup steps" width="200"></td>
    <td><img src="docs/screenshots/rooms.png" alt="Rooms with power switches, sources and volume bars" width="200"></td>
    <td><img src="docs/screenshots/radio.png" alt="Radio players with station logos, in dark mode" width="200"></td>
    <td><img src="docs/screenshots/station.png" alt="Choosing a station from the favorites" width="200"></td>
  </tr>
  <tr>
    <td align="center">First start</td>
    <td align="center">Rooms</td>
    <td align="center">Radio</td>
    <td align="center">Favorites</td>
  </tr>
</table>

## What it does

- **Rooms:** switch rooms on and off, choose the source and set the volume. Arrange the rooms in your own order
  (saved on the phone). Switch all rooms off at once.
- **Radio:** see what each radio player on the Pi plays, start a stopped player and change the station: from the
  favorites, or by searching TuneIn, with station logos.
- **Favorites:** add and remove TuneIn stations with a star, and arrange them by dragging. The favorites live on the
  Pi, so every phone and the web page show the same list.
- **Finding the Pi:** the app finds the Pi on the network by itself (mDNS, `_mpdrussoundpi._tcp`), or you enter its
  address. It finds the Pi again when its address changes.
- **Trust:** the Pi uses its own certificate authority. The app shows its fingerprint to compare once and from then
  on accepts only certificates from that authority.
- **App lock (optional):** asks for the phone's fingerprint, face or PIN when the app opens, so small children
  cannot change the music by accident.
- **Languages:** English and German, following the phone's language.
- Light and dark appearance, portrait only.

## Installing

**Android:** install it with [Obtainium](https://github.com/ImranR98/Obtainium), which also keeps it up to date:
see [Getting started on Android](docs/install-android.md), including release candidates. Or download
`MusicPi-<version>.apk` from the [releases](https://github.com/itcorner/MusicPi/releases) on the phone and open it;
Android does not update an app installed this way by itself.

**iOS:** build it yourself with Xcode, see [iOS](#ios) below.

## Requirements

- A Raspberry Pi running MPDRussoundPi, reachable from the phone's network. The radio features need its playback
  agent.
- Android 8.0 (API 26) or later, or iOS 18.2 or later.

Version 1.0.0 was tested on iPhones and on an Android phone.

## Building

### Android

Open the project in Android Studio and run the `androidApp` configuration, or build from a terminal. Gradle needs a
JDK; the one that comes with Android Studio works:

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # macOS
./gradlew :androidApp:assembleDebug
```

### Android release

A release build is shrunk with R8 and signed with the release key, which stays outside the repository. Gradle reads
four settings from environment variables or `~/.gradle/gradle.properties`: `MUSICPI_KEYSTORE` (path of the keystore),
`MUSICPI_KEYSTORE_PASSWORD`, `MUSICPI_KEY_ALIAS` and `MUSICPI_KEY_PASSWORD`. Without them the release APK is unsigned.

```sh
./gradlew :androidApp:assembleRelease    # androidApp/build/outputs/apk/release/androidApp-release.apk
```

To publish a release: raise `musicpi.versionCode` by one and set `musicpi.versionName` in
[gradle.properties](gradle.properties), commit, and push a tag `v<versionName>`, such as `v1.0.0`. The app shows this
version under Settings → About on Android and iOS.
The [Android workflow](.github/workflows/android.yml) builds the signed APK and publishes it as a GitHub release; it
needs the key as repository secrets (see the top of the workflow). Every update must be signed with the same key:
keep the keystore and its password backed up, because without them the installed apps cannot be updated anymore.

Debug builds install as `io.github.itcorner.musicpi.debug`, so they sit next to an installed release.

### iOS

Open [iosApp/iosApp.xcodeproj](iosApp/iosApp.xcodeproj) in Xcode, choose your own team under Signing & Capabilities,
and run it on a simulator or an iPhone. Xcode builds the shared Kotlin code as part of the build.

The bundle identifier is set in [iosApp/Configuration/Config.xcconfig](iosApp/Configuration/Config.xcconfig). With a
free Apple ID, apps installed from Xcode run for 7 days; run the app from Xcode again to renew it.

## Tests

```sh
./gradlew :shared:testAndroidHostTest      # shared code, on the JVM
./gradlew :shared:iosSimulatorArm64Test    # shared code, on the iOS simulator
```

## Test environment

[dev/start-backend.sh](dev/start-backend.sh) runs the Pi's web server with a simulated Russound controller on the
development computer, so the app can be tried without real rooms. Debug builds offer it in the settings. See
[dev/README.md](dev/README.md).

## Project layout

- [shared/src/commonMain](shared/src/commonMain/kotlin) holds almost all of the app: screens, view models and the
  client for the Pi's web API ([`web/API.md`](https://github.com/itcorner/MPDRussoundPi/blob/develop/web/API.md) in
  the MPDRussoundPi repository).
- [shared/src/androidMain](shared/src/androidMain/kotlin) and [shared/src/iosMain](shared/src/iosMain/kotlin) hold
  what differs per platform: certificate checks, network discovery, the device lock.
- [androidApp](androidApp) and [iosApp](iosApp) are the thin app shells for each platform.
- Texts are in [shared/src/commonMain/composeResources](shared/src/commonMain/composeResources): `values` for English
  and `values-de` for German. A new text needs an entry in both.

## Development note

This app was developed with the help of AI coding tools, like MPDRussoundPi (see its
[AI usage disclaimer](https://github.com/itcorner/MPDRussoundPi/blob/develop/AI_USAGE_DISCLAIMER.md)). It is tested,
but review it before relying on it.

## License

Apache License 2.0, like MPDRussoundPi. See [LICENSE](LICENSE).

The app lists the libraries it is built from, with their licenses, under Settings → About → Open-source licenses.
The list is [shared/src/commonMain/composeResources/files/aboutlibraries.json](shared/src/commonMain/composeResources/files/aboutlibraries.json),
made by the [AboutLibraries](https://github.com/mikepenz/AboutLibraries) Gradle plugin. After adding or updating a
dependency, make it again and commit it:

```sh
./gradlew :shared:exportLibraryDefinitions
```

What Gradle cannot see is described by hand in [config/aboutlibraries](config/aboutlibraries): the libraries Skia
builds into the iOS app (through Skiko), the Material icons copied into the resources, and the exact license texts of
Protocol Buffers and SLF4J.
