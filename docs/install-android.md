# Getting started: install MusicPi on Android with Obtainium

MusicPi is not in the Google Play Store. Its Android app is published as an APK file on
[GitHub](https://github.com/itcorner/MusicPi/releases). [Obtainium](https://github.com/ImranR98/Obtainium) is a free
app that installs apps from there and keeps them up to date. You add MusicPi to it once, and from then on it tells you
when a new version is out and installs it with a tap.

You need:

- An Android phone with Android 8.0 or later.
- A Raspberry Pi running [MPDRussoundPi](https://github.com/itcorner/MPDRussoundPi), on the same Wi-Fi as the phone.
  Without one you can still look around: the app has a demo, see step 5.

## 1. Install Obtainium

Get Obtainium from one of its official sources, on the phone:

- [GitHub releases](https://github.com/ImranR98/Obtainium/releases): download the APK from the latest release and open
  it.
- [F-Droid](https://f-droid.org/packages/dev.imranr.obtainium.fdroid/) or
  [IzzyOnDroid](https://apt.izzysoft.de/fdroid/index/apk/dev.imranr.obtainium), if you already use one of these app
  stores.

When you open the downloaded APK, Android asks whether the browser (or file manager) may install apps. Allow it for
this one installation; you can switch it off again afterwards in Android's settings.

## 2. Decide: final releases or release candidates?

MusicPi publishes two kinds of versions:

- **Releases**, such as `0.9.0`: finished versions.
- **Release candidates (RC)**, such as `0.9.0-rc.3`: test versions shortly before a release. They contain the
  newest changes, and may still have rough edges. GitHub marks them as *Pre-release*.

**At the moment there are only release candidates.** Until the first final release is out, choose release candidates
in the next step, or Obtainium will find no version to install.

## 3. Add MusicPi in Obtainium

1. Open Obtainium and go to **Add App**.
2. Enter the address of the app's page:

   ```
   https://github.com/itcorner/MusicPi
   ```

   Obtainium recognises it as a GitHub repository and shows options for it below the address.
3. For release candidates, switch on **Include prereleases** among these options. For final releases only, leave it
   off.
4. Tap **Add**. Obtainium looks up the newest version and shows MusicPi in its list.

## 4. Install the app

1. In Obtainium, open MusicPi and tap **Install**.
2. The first time, Android asks whether Obtainium may install apps. Allow it: Obtainium needs this for every install
   and update.
3. Confirm the installation. MusicPi now appears with your other apps.

## 5. First start

Open MusicPi. The welcome screen explains the setup:

- **Find my Pi:** the app looks for your Pi on the Wi-Fi. Choose it, compare the fingerprint the app shows with the
  one on the Pi's trust page, and your rooms appear.
- **Try without a Pi:** a demo with made-up rooms and radio stations, to look around first. Nothing plays and nothing
  is saved. To connect your own Pi later, tap the **Demo** label at the top, or open Settings, and choose **Leave the
  demo**.

## 6. Updates

Obtainium checks for new versions now and then by itself and shows a notification when one is out. Open Obtainium
and tap **Update** on MusicPi (or update all apps at once). MusicPi keeps its settings, such as your Pi and the order
of your rooms.

How often Obtainium checks is set in its settings, under **Updates**. Some phones stop apps in the background to save
battery; if notifications do not come, allow Obtainium to run without battery restrictions in Android's settings.

## Switching between release candidates and releases

You can change your choice later: open MusicPi in Obtainium, open its options (the settings icon on the app's page),
and switch **Include prereleases** on or off.

- **From release candidates to releases:** switch the option off. A release candidate is older than its release
  (`0.9.0-rc.3` comes before `0.9.0`), so Obtainium offers the release as soon as it is out, and only releases after
  that.
- **From releases to release candidates:** switch the option on. Obtainium then also offers each new release
  candidate.

Android cannot install an older version over a newer one. If you have a release candidate that is newer than the
latest release (for example `0.9.1-rc.1` while `0.9.0` is the latest release), switching the option off does not take
you back: you stay on the release candidate until the next release is out. Only uninstalling MusicPi would, and that
deletes its settings, so you would have to connect your Pi again.

## Already installed MusicPi by hand?

If you installed an APK from the releases page before, add MusicPi in Obtainium as in step 3. Obtainium recognises
the installed version and offers newer ones as updates; nothing needs to be uninstalled.

## Checking that the app is genuine (optional)

Every MusicPi release is signed with the same key, and Android only installs an update that is signed with the key of
the installed app. To check the key yourself, for example with an app such as
[AppVerifier](https://github.com/soupslurpr/AppVerifier), compare it with this SHA-256 fingerprint:

```
BD:24:70:00:ED:CC:55:5C:27:D6:43:17:C3:93:00:FB:8A:7F:F7:F1:21:A6:16:3A:20:E1:29:AF:E4:02:F1:A8
```

The app ID is `io.github.itcorner.musicpi`.

## Something does not work?

- **Obtainium finds no version:** switch on **Include prereleases** (see step 2: so far there are only release
  candidates).
- **"App not installed" on an update:** the installed app was signed with a different key, for example a version you
  built yourself. Uninstall it and install MusicPi again through Obtainium.
- **The app does not find your Pi:** the phone has to be on the same Wi-Fi as the Pi. You can also enter the Pi's
  address by hand: on the search page, tap **Not listed? Enter its address**.
