# 4G/5G Toggle

A Quick Settings tile that switches the **SIM currently used for mobile data** between
**4G (LTE)** and **5G (NR)**, and shows which one is selected. Works on non-rooted phones
(tested target: Motorola Edge 40 Neo, Android 15).

## Why Shizuku?

Changing the preferred network type calls `setAllowedNetworkTypesForReason`, which needs
`MODIFY_PHONE_STATE`. Android only gives that permission to system apps, and it can't be
granted to a normal app with `adb shell pm grant`. [Shizuku](https://shizuku.rikka.app/)
lets the app make the call with the ADB shell's permissions instead. No root, no PC needed.

The tile changes the same setting as *Settings → Network & internet → SIMs → Preferred
network type*. "5G" adds NR to the allowed types, "4G" removes it; 3G/2G are left as they were.

If Shizuku isn't running, tapping the tile opens the system mobile network page instead.

## Install

1. Download `4g-5g-toggle.apk` from the latest [release](../../releases/latest) and install it.
2. Install **Shizuku** from [Google Play](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api)
   or [GitHub](https://github.com/RikkaApps/Shizuku/releases).
3. Start Shizuku without a PC:
   - Settings → About phone → tap *Build number* 7 times to enable Developer options.
   - Settings → System → Developer options → turn on **Wireless debugging** (connect to Wi‑Fi first).
   - Open Shizuku → *Start via Wireless debugging* → *Pairing*, then follow the notification
     to enter the pairing code shown in Wireless debugging. Then tap *Start*.
   - Alternative with a PC: `adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh`
4. The app has no icon in the app drawer. Add the tile instead: pull down Quick Settings,
   tap the pencil (Edit) and drag **Network mode** into your tiles.
5. Tap the tile. While Shizuku access is missing it opens the app's setup screen: tap
   **Grant Shizuku access** and allow it. The screen should say *Ready ✓*.

After a reboot, Shizuku stops. Open Shizuku and tap *Start* again (Wireless debugging must be
on; it needs Wi‑Fi). Recent Shizuku versions can also start automatically on boot on Android 13+.

## Using it

- Tap the tile: toggles 4G ⇄ 5G on the mobile data SIM. The label shows the mode, the
  subtitle shows the SIM slot and carrier. The tile is highlighted when 5G is allowed.
- Long‑press the tile: opens the app's status screen (this is the only way in, since there's
  no app drawer icon).
- Switching your data SIM is picked up automatically next time the panel opens.

"5G" means 5G is *allowed*; whether you actually get it depends on coverage and the carrier.

## Build

Requires JDK 17 and the Android SDK (platform 35).

```sh
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release.apk
```

Releases are signed with a fixed key stored in the repo's Actions secrets
(`SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`,
`SIGNING_KEY_PASSWORD`), so new versions install over old ones. Without those secrets the
build uses a throwaway debug key and no release is published. GitHub Actions
builds it on every push to `main`. When `versionName` in `app/build.gradle.kts` changes, the
same workflow publishes a GitHub release `v<versionName>` with the APK attached.
