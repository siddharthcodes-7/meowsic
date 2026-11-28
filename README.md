<div align="center">

<img src="assets/meowsic_icon.png" alt="Meowsic Logo" width="120" style="border-radius: 24px;" />

# Meowsic

**A modern, ad-free Android music streaming client built with Jetpack Compose, Material 3 Expressive, and Media3.**

<p>
  <a href="https://github.com/siddharthcodes-7/meowsic/releases/latest">
    <img src="https://img.shields.io/github/v/release/siddharthcodes-7/meowsic?style=for-the-badge&label=Latest%20Release&color=FF5252" alt="Latest Release" />
  </a>
  <a href="https://github.com/siddharthcodes-7/meowsic/releases">
    <img src="https://img.shields.io/github/downloads/siddharthcodes-7/meowsic/total?style=for-the-badge&color=00BCD4" alt="Total Downloads" />
  </a>
  <a href="https://github.com/siddharthcodes-7/meowsic/stargazers">
    <img src="https://img.shields.io/github/stars/siddharthcodes-7/meowsic?style=for-the-badge&color=F59E0B" alt="GitHub Stars" />
  </a>
</p>

<p>
  <img src="https://img.shields.io/badge/Platform-Android%2010%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 10+" />
  <img src="https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Liquid%20Glass-AGSL%20GPU-00BCD4?style=for-the-badge" alt="AGSL Liquid Glass" />
</p>

<p>
  <a href="https://github.com/siddharthcodes-7/meowsic/releases/latest">
    <img src="https://img.shields.io/badge/Download%20Latest%20APK-GitHub%20Releases-181717?style=for-the-badge&logo=github&logoColor=white" alt="Download Latest APK" />
  </a>
</p>

</div>

---

## ✨ Features

- 🎵 **Ad-Free Background Streaming:** Stream music from YouTube Music in the background with native Android Media3 notifications and lock-screen controls.
- 🧊 **Pure GPU Liquid Glass Mode (Optional Toggle):** Toggle real-time Android 13+ AGSL `RuntimeShader` optical refraction, 7-spectrum chromatic edge dispersion, specular rim highlights, and interactive touch glow right from **Settings** (or keep the classic solid dark theme anytime).
- 👥 **Play Together (Synced Listening Rooms):** Create or join rooms with an 8-character code directly from **Library** to listen in real-time sync with friends, with host controls, participant music control, 1-tap host handoff, and custom `wss://` server support.
- 📥 **Offline Song Downloads:** Save songs and high-res album art locally for 100% Airplane Mode playback, organized in a dedicated **Downloaded Songs** library section with live progress rings and storage tracking.
- 🎤 **Scroll-Down & Full-Screen Synced Lyrics:** Scroll down inside the player for a tinted Lyrics card or expand into a 60 FPS progressive word-sweep karaoke view with automatic scrolling, tap-to-seek, a compact **`SYNC ^`** timing offset adjuster, and offline **English Pronunciation (Romanization)** for Tamil, Hindi, Malayalam, Telugu, Korean, Japanese, and more.
- 🎧 **High-Quality Audio:** Streams up to **~160 kbps 48 kHz Opus** (with 128 kbps AAC-LC fallback) for free, and unlocks **256 kbps** when signed in with a YouTube Music Premium account.
- 🔍 **Smart Search & Official Browse Categories:** Includes **Recents** with quick removal, **Voice Search**, a vibrant 2-column **Browse Categories** grid with official curated square artwork, and live autocomplete suggestions paired with instant playable tracks.
- 🎨 **Playlist Cover Editor & Importers:** Built-in pinch-to-zoom & pan square (`800×800`) photo cropper for new and existing playlists (`Change Cover` / `Remove Cover`), plus **Import Spotify Playlist** and **Import YouTube Music Playlist** by link directly inside **Settings**.
- ⏱️ **Sleep Timer:** Quick presets (`15 / 30 / 45 / 60 min`), **End of Track** stop, custom typed minutes input, and a smooth 5-second volume fade-out.
- 🔐 **YouTube Music Account Sign-In:** Sign in from the Home profile icon for personalized feeds and profile avatar display, using local on-device session storage.

---

## 📸 Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center"><b>Home Feed</b></td>
      <td align="center"><b>Now Playing</b></td>
      <td align="center"><b>Synced Lyrics</b></td>
    </tr>
    <tr>
      <td><img src="screenshots/home.jpg" width="210" alt="Home Screen" /></td>
      <td><img src="screenshots/player.jpg" width="210" alt="Full-Screen Player" /></td>
      <td><img src="screenshots/lyrics.jpg" width="210" alt="Synced Lyrics" /></td>
    </tr>
  </table>
  <table>
    <tr>
      <td align="center"><b>Search &amp; Recents</b></td>
      <td align="center"><b>Liquid Glass &amp; Browse</b></td>
    </tr>
    <tr>
      <td><img src="screenshots/search.jpg" width="210" alt="Search Screen" /></td>
      <td><img src="screenshots/liquid_glass.jpg" width="210" alt="Liquid Glass Browse UI" /></td>
    </tr>
  </table>
</div>

---

## 📱 Installation

1. Go to the **[Releases](https://github.com/siddharthcodes-7/meowsic/releases/latest)** page and download the latest `Meowsic-*.apk`.
2. Open the APK on your Android device (**Android 10+** required; **Android 13+** recommended for full GPU Liquid Glass refraction).
3. Allow **Install from unknown sources** if prompted, install, and enjoy!

---

## 🏗️ Tech Stack & Architecture

- **UI:** 100% Jetpack Compose + Material 3 Expressive + custom AGSL `RuntimeShader` Liquid Glass engine
- **Playback:** AndroidX Media3 (`ExoPlayer` + `MediaSessionService`)
- **Database & Storage:** Room (`MeowsicDatabase`), Coil disk image caching, local app-private preferences & session storage
- **Networking & Sync:** OkHttp (HTTP/2 + WebSockets), YouTube Music API, LRCLIB synced lyrics API

---

## 🔒 Privacy

- **Zero Tracking:** Meowsic contains no ads, no analytics SDKs, and no third-party telemetry servers.
- **Local-First Data:** Your liked songs, playlists, custom covers, search history, and offline downloads stay strictly on your device.
- **Optional Sign-In:** Signing into YouTube Music is completely optional; cookies stay inside local on-device session storage and account credentials are cleared from app storage when you tap Sign Out.

---

## ❓ FAQ

**1. Why do some songs show slightly different or plain lyrics?**  
Meowsic matches time-synced lyrics from LRCLIB using track title, artist, and duration, and automatically falls back to official YouTube Music lyrics for brand-new regional releases. You can also fine-tune timing live with the **`SYNC ^`** pill.

**2. Why isn't Liquid Glass refracting on my older phone?**  
Real-time GPU lens refraction uses Android's AGSL `RuntimeShader`, which was introduced in **Android 13 (API 33)**. Android 12 automatically uses hardware frosted blur, and Android 11 and below uses clean translucent glass surfaces.

**3. How do I get 256 kbps audio?**  
Free YouTube Music streams cap at **~160 kbps Opus** (which Meowsic uses by default). If you have YouTube Music Premium, tap the top-left **Profile** button on Home to sign in and unlock 256 kbps streams.

---

## ☕ Support & Buy Me a Coffee

Meowsic is 100% free and ad-free. If you enjoy using the app and want to support ongoing development, you can buy me a coffee via **Google Pay / UPI**!

<div align="center">
  <p>
    <img src="https://img.shields.io/badge/Buy%20Me%20a%20Coffee-Google%20Pay%20%2F%20UPI-4285F4?style=for-the-badge&logo=googlepay&logoColor=white" alt="Support via Google Pay UPI" />
  </p>
  <img src="assets/gpay_qr.jpg" alt="Google Pay UPI QR Code" width="220" style="border-radius: 16px;" />
  <br />
  <sub>Scan with Google Pay, PhonePe, Paytm, or any UPI app ❤️</sub>
</div>

---

## ⚠️ Legal Disclaimer

- **Non-Commercial & Educational:** Meowsic is a free, non-commercial personal/open-source project with no ads, subscriptions, or monetization.
- **No Media Hosting:** Meowsic does not host, upload, or distribute any copyrighted audio or video files. All streamed media is served directly from publicly accessible YouTube / YouTube Music endpoints.
- **Support Artists:** Please support artists and content creators by subscribing to YouTube Premium or purchasing their music. Users are responsible for complying with local laws and platform Terms of Service.

---

<div align="center">
  <sub>Built with ❤️ by <a href="https://github.com/siddharthcodes-7">siddharthcodes-7</a>.</sub>
</div>
