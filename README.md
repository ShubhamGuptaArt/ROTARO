# ROTARO

**Enjoy your phone upside down while charging.** No more bent cables, crushed cords on your chest, or awkward couch grips — plug in, flip your screen **180°**, and let the cable point cleanly out the top.

**Rotaro** is a lightweight, offline, ad-free Android rotation controller that forces **any orientation across other apps** — including **Upside Down (`180°`)** and **Auto Portrait (`0°/180°`)** — even when your phone or app doesn't normally allow it.

> **100% offline & private:** Rotaro does not even request the `INTERNET` permission. Zero ads, zero tracking, zero bloat.

---

## Features at a Glance

- **Upside Down (`180°`) & All 4 Fixed Angles** (`0°`, `90°`, `180°`, `270°`) across apps
- **Auto Portrait (`0°/180°`)** driven by the orientation sensor so your phone flips between upright and upside down even on Android builds that ignore reverse portrait
- **Auto 4-Way (`360°`)** & **Auto Landscape (`90°/270°`)** smart sensor modes
- **Interactive Phone Dial** — tap to step `+90°` at a time with haptic feedback
- **Floating Quick Button** — draggable edge bubble that snaps to the nearest side and opens a compact pill switcher over any app
- **Notification Shade Controls** — silent ongoing bar with one-tap `0°`, `90°`, `180°`, `270°`, `AUTO`, and `OFF` pills
- **Quick Settings Tile** — configurable as **Toggle** (on/off last mode, defaulting to **Upside Down**) or **Cycle**
- **System Settings Sync** — optional `WRITE_SETTINGS` mirror that saves and restores your original auto-rotate angle when you turn Rotaro off
- **Restore on Restart** — optional auto-resume after reboot

---

## Download & Install (Android 8.0+)

1. Open the [**Releases**](https://github.com/ShubhamGuptaArt/ROTARO/releases) page on GitHub and download the latest `.apk` file (e.g., `Rotaro-v1.0.0.apk`).
2. Tap the downloaded APK on your phone.
3. If prompted, allow your browser or file manager to **Install unknown apps**.
4. Tap **Install**, then open **Rotaro**.

> **Requirements:** Android 8.0 Oreo (API 26) or newer.

---

## First-Time Setup Tutorial

### Step 1: Allow Display Over Other Apps (Required)
1. When you open **Rotaro**, tap **Enable Access** on the **Allow Display Over Other Apps** banner at the top.
2. Find **Rotaro** in the list and turn the switch **ON**.
3. Return to Rotaro — the setup banner disappears automatically.

> *Why?* Rotaro places an invisible, zero-touch overlay window on top of the screen to tell Android which orientation to enforce across other apps.

### Step 2: Allow Notification Shade Controls (Recommended on Android 13+)
1. Scroll to **CONTROLS → Shade Controls**.
2. Tap **Allow** when Android asks for notification permission. (Rotaro also prompts once the first time you enable a forced rotation or the floating button.)
3. You now get a silent, one-tap rotation bar right in your notification shade whenever Rotaro is running.

### Step 3: Enable System Settings Sync (Optional, Recommended)
1. Under **CONTROLS → System Settings Sync**, tap **Allow** to grant **Modify system settings**.
2. Toggle **System Settings Sync** **ON** (enabled by default once permitted).
3. Rotaro mirrors locked angles to Android's system rotation settings for wider app & lock screen compatibility — and restores your original auto-rotate & angle settings automatically when you tap **Turn Off**.

### Step 4: Restore on Restart (Optional)
- Turn on **Restore on Restart** if you want your active mode or floating quick button to resume automatically after rebooting your phone.

---

## How to Use Rotaro

### The Upside-Down Charging Trick
1. Plug your charging cable into your phone.
2. Open **Rotaro** and tap **Upside Down (`180°`)** — *or* tap **Auto Portrait (`0°/180°`)** if you want it to automatically flip upright when you unplug and turn it right-side up.
3. Flip your phone upside down so the cable exits from the **top edge**. Watch videos, read, or scroll comfortably in bed, on a stand, or on the couch without bending your charger.
4. When you're done, tap **Turn Off** (in the app, floating menu, or notification bar) or tap the **Quick Settings Tile** to jump straight back to normal.

### Interactive Dial & Quick Action Buttons
- **Tap the center Phone Dial** to step `+90°` (`0° → 90° → 180° → 270°`).
- **Lock Current** freezes whichever orientation your display is currently in.
- **Turn Off** restores **System Default** (and reverts system rotation settings if **System Settings Sync** saved them).

### All Orientation Modes

| Mode | Angle | What it does |
| :--- | :---: | :--- |
| **Portrait** | `0°` | Standard upright view |
| **Landscape Left** | `90°` | Top edge on the left |
| **Upside Down** | `180°` | Flipped reverse portrait — ideal while charging |
| **Landscape Right** | `270°` | Top edge on the right |
| **Auto 4-Way** | `360°` | Follows sensor in all 4 directions, including upside down |
| **Auto Portrait** | `0°/180°` | Flips between upright and upside down only via orientation sensor (with 180 ms flip debounce) |
| **Auto Landscape** | `90°/270°` | Follows sensor in left and right landscape only |
| **System Default** | `OFF` | Disables forced rotation and hands control back to Android |

### Floating Quick Button
1. Turn on **Floating Quick Button** under **CONTROLS**.
2. A compact translucent bubble appears along the screen edge.
3. **Drag it** anywhere along the left or right side — when released, it smoothly snaps to the nearest edge and remembers your preferred side and height across restarts.
4. **Tap it** to open the floating pill bar: **`0°`**, **`90°`**, **`180°`**, **`270°`**, **`Auto`**, **`Off`**.
5. Tap anywhere outside the bar to collapse it. When a fixed angle is active, the bubble displays the active angle and a dot indicator.

### Notification Shade Controls
Whenever a forced rotation mode **or** the floating button is active, Rotaro keeps a silent low-priority notification pinned with six one-tap buttons:

`0°` · `90°` · `180°` · `270°` · `AUTO` · `OFF`

Tap the notification itself (outside the pills) to jump back into the main Rotaro app.

### Quick Settings Tile
1. Swipe down twice from the top of your screen to open Quick Settings.
2. Tap the **Edit (pencil)** icon and drag the **Rotaro** tile into your active tiles.
3. In Rotaro under **CONTROLS → Quick Settings Tile**, choose what tapping the tile does:
   - **Toggle** *(default)*: toggles between **Off** and your last active forced mode (defaults to **Upside Down `180°`** on first use).
   - **Cycle**: steps through `Portrait → Landscape Left → Upside Down → Landscape Right → Auto 4-Way → System Default`.

---

## Permissions Explained

| Permission | Purpose |
| :--- | :--- |
| `SYSTEM_ALERT_WINDOW` | Required invisible zero-touch orientation layer and optional draggable **Floating Quick Button** |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps the orientation layer and quick-control bar alive across other apps |
| `POST_NOTIFICATIONS` | Optional (Android 13+) — displays the one-tap rotation bar in the notification shade |
| `WRITE_SETTINGS` | Optional — used only when **System Settings Sync** is enabled to mirror and restore Android rotation settings |
| `RECEIVE_BOOT_COMPLETED` | Optional — used only when **Restore on Restart** is enabled |

No `INTERNET`, camera, location, contacts, or storage permissions are requested.

---

## Troubleshooting & Notes

- **Some apps still won't rotate:** Certain system lock screens, camera apps, or banking apps ignore overlay orientation requests. Enable **System Settings Sync** (`Modify system settings`) for better compatibility.
- **Restore on Restart didn't trigger after reboot:** On Android 14+ some manufacturer skins restrict background foreground-service launches after reboot until you open the app once.
- **Floating button disappeared:** Verify **Display over other apps** is still turned **ON** for Rotaro in Android Settings, then toggle **Floating Quick Button** off and back on.
- **Need to quickly reset everything:** Open **Rotaro** and tap **Turn Off**, or tap **OFF** in the notification bar / floating menu.

---

## Building from Source

- **Requirements:** Android Studio (or JDK 17/21 + Gradle `8.4`), Android SDK Platform `34`
- **Versions:** AGP `8.2.2`, Kotlin `1.9.22`, `minSdk 26`, `targetSdk 34`, `compileSdk 34`, ViewBinding enabled

1. Clone this repository:
   ```bash
   git clone https://github.com/ShubhamGuptaArt/ROTARO.git
   ```
2. Open the `ROTARO` folder in **Android Studio** (or create a `local.properties` file pointing `sdk.dir` to your Android SDK and run `gradle assembleDebug` with Gradle `8.4`). If your JDK is installed in a different location, update or remove `org.gradle.java.home` in `gradle.properties`.
3. Note: the repository does not bundle a `gradlew` script or release signing keystore; Android Studio will generate/use your local debug keystore when running or building an APK.
