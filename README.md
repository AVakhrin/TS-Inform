# TS-Inform 🟢

**TS-Inform** is an intelligent Android home screen widget designed specifically for [Tailscale](https://tailscale.com/) VPN users. Created with the *PlayToMind* philosophy: building tools that solve technical needs while maintaining visual elegance and minimal system overhead.

---

## 🚀 Key Features

* **Adaptive Theme Matching:** Dynamic system icon mask capturing (`AdaptiveIconDrawable`). The widget automatically matches the exact shape of your launcher's theme (circle, squircle, teardrop, or rounded square).
* **Intelligent Status Tracking:**
  * ⚪ **Disconnected:** VPN is inactive.
  * 🟢 **Active (Local):** VPN is connected in local / split-tunnel mode.
  * ↗️ **Active (Exit Node):** Exit Node is active (full traffic tunneling).
* **Smart Navigation:**
  * One tap on the widget instantly launches the official Tailscale app (`com.tailscale.ipn`).
* **Zero Battery Drain:** Uses Android's native `ConnectivityManager.NetworkCallback` instead of aggressive background polling.
* **Visual Hygiene:** Styled with soft Ivory and Mint palettes to minimize eye fatigue during frequent device interactions.

---

## 🛠 Technical Stack

* **Language:** Kotlin
* **UI:** Jetpack Compose (Diagnostic Screen) & RemoteViews (Home Screen Widget)
* **Architecture:** Foreground Service (`VpnMonitorService`), Android 14+ / API 34 compatible
* **Graphics:** Canvas API for dynamic adaptive bitmap rendering
* **Min SDK:** Android 8.0 (API 26+)

---

## 📦 Installation & Setup

1. Build the APK or download from Releases and install on your Android device.
2. Open **TS-Inform** and grant **Notification Permission** (required for background VPN monitoring on Android 13+).
3. **Important:** Disable battery optimization for TS-Inform (`Settings -> Apps -> TS-Inform -> Battery -> Unrestricted`) so Android doesn't kill the background monitoring service.
4. Add the **TS-Inform** widget to your Home Screen.

---

## ⚠️ Disclaimer

*Tailscale is a registered trademark of Tailscale Inc. TS-Inform is an independent open-source tool and is not affiliated with, associated with, endorsed by, or sponsored by Tailscale Inc.*

---

## 📄 License

Distributed under the **Apache License 2.0**. See `LICENSE` for details.

© 2026 PlayToMind Studio. All rights reserved.
