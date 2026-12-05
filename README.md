# YouTube Music TV remote navigation (Morphe patch)

A [Morphe](https://github.com/MorpheApp) patch that makes the phone version of YouTube Music usable on Android TV / Google TV boxes with nothing but a D-pad remote.

Sideloaded onto a TV box, YouTube Music is a touch app: half the screen can't be reached with a remote, and nothing shows what's selected. This patch fixes that without touching the app's layouts.

## What it does

- Makes everything tappable reachable with the D-pad. Parts inside a card, specks smaller than 24dp, screen-sized sheets and plain labels are skipped, so you move card to card instead of through every icon.
- Draws a clear white outline around the selected item.
- Starts the selection on the first feed card instead of the mini-player.
- **Back** in the feed selects the now-playing bar, then **OK** opens the full player. Back again does what the app normally does.
- **Full player:** play/pause is selected when it opens, and Left/Right reach previous, next, shuffle and repeat. When the controls have faded out, the first press only brings them back.
- **Back in the player** closes it.

It only turns on for Android TV devices, or devices without a touchscreen, so a patched phone build behaves exactly like stock.

## Tested on

| Device | Android | YouTube Music |
|---|---|---|
| Onn 4K Pro (Google TV) | 14 | 9.35.54 |

Other versions and boxes probably work, since the patch hooks `onCreate` and doesn't depend on obfuscated method names, but they haven't been tried. Reports are welcome.

## Install

1. Download `tv-remote-patches.mpp` from [Releases](../../releases), or build it (below).
2. Patch YouTube Music with Morphe Desktop, together with the official Morphe patches if you want them:

   ```powershell
   java -jar morphe-desktop-<version>-all.jar patch `
     -p https://github.com/MorpheApp/morphe-patches `
     -p tv-remote-patches.mpp `
     -o ytm-tv.apk com.google.android.apps.youtube.music.apk
   ```

3. Install the patched APK on the TV box (`adb install ytm-tv.apk`). Without root you'll also need GmsCore (microG) to sign in, the same as any other patched YouTube Music. On a rooted box, `--mount -i <serial>` mounts it over the stock app instead.

## Build

You need JDK 17 or newer, the Morphe Desktop jar (the patch compiles against the patcher inside it) and `r8.jar` from Google's [R8](https://r8.googlesource.com/r8) for the D8 dexer.

```powershell
.\build.ps1 -MorpheJar C:\path\to\morphe-desktop-2.6.3-all.jar -R8Jar C:\path\to\r8.jar
```

That writes `tv-remote-patches.mpp` next to the script.

## How it works

- `patch/src/tvremote/TvRemotePatch.java` is the Morphe patch. It adds a call to `TvRemote.onActivityCreated(Activity)` at the start of `MusicActivity.onCreate` (or the first superclass that has one).
- `extension/src/.../TvRemote.java` does the actual work at runtime. It's compiled against small compile-only Android stubs in `extension/stubs` (no Android SDK needed) and dexed with D8 into the bundle's `.mpe` extension. The stub constants have to match the real Android values, because javac inlines them.

Things that weren't obvious:

- YouTube Music handles Back with `OnBackInvokedDispatcher`, which takes the key before any view or window callback sees it. The patch registers a `PRIORITY_OVERLAY` callback only while Back should do something else.
- Other keys are caught by wrapping the window's `Window.Callback` in a `java.lang.reflect.Proxy`.
- The player contains two sets of controls with the same view ids, and one of them always sits at alpha 0. The patch finds the visible set and stops faded-out groups from taking focus.
- Opening the player with `adb shell input tap` puts the window in touch mode, where `requestFocus()` fails. Test with key events only, the way a remote works.

## Known gaps

- After the player closes, focus sometimes returns to a different card than the one you left.
- Only tested with D-pad key events sent over adb, not a physical remote yet.
- Set `DEBUG = true` in `TvRemote.java` to log focus changes and keys under the logcat tag `MorpheTvRemote`.

## License

GPL-3.0, the same as Morphe and its patches. See [LICENSE](LICENSE).

This project isn't affiliated with Google or YouTube. It doesn't include any YouTube Music code; you patch your own copy of the app.
