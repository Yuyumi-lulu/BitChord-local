<div align="center">

<br/>
<br/>

<img src="Logo.png" alt="BitChord app icon" width="200" />

# BitChord

### Aesthetic Offline & Local-Files-Only Music Player

<br/>

[![License](https://img.shields.io/badge/license-GPLv3-blue?style=for-the-badge&labelColor=0d1117)](LICENSE)

<br/>

[**Features**](#features) · [**Platforms**](#platforms) · [**Building**](#building) · [**Contributing**](#contributing) · [**Support**](#support) · [**License**](#license)

</div>

---

BitChord is a privacy-first, **100% offline local music player** for Android, Android TV, and Wear OS. It plays audio files stored directly on your device or connected USB storage with **zero internet/network permissions** (`INTERNET` and `ACCESS_NETWORK_STATE` removed, `usesCleartextTraffic="false"`), no accounts or sign-in, no streaming or cloud sync, and no telemetry.

---

<div align="center">

<img src="Banner.png" alt="BitChord banner" width="100%" />

<h1><a id="features"></a>Features</h1>

<table>
  <tr>
    <td width="50%" valign="top">

#### Playback & Audio Engine
- **Broad local format support** — MP3, FLAC, ALAC, WAV, OGG/Opus, AAC/M4A, DSD (DSF/DFF), and FFmpeg fallback decoding.
- **Bit-perfect USB DAC exclusive output** — routes lossless audio directly to a connected USB DAC at native sample rate and bit depth. Thanks to [Mornye](https://github.com/mornyeapp/Mornye) for the reference.
- **Gapless playback & dual-player crossfade** — configurable crossfade duration with transition filtering.
- **On-device Automix** — local beat tracking, vocal-aware transition planning, and tempo-matched crossfades.
- **Full DSP chain** — Equalizer with presets, Spatial Audio, Loudness Normalization (Sound Check), Karaoke vocal isolation, playback speed control (0.5×–2.0×), and skip silence.
- **System media integration** — foreground Media3 `MediaLibraryService`, lock-screen & notification controls, Android Auto local library browse, home-screen widgets, and Quick Settings tile.

    </td>
    <td width="50%" valign="top">

#### Library & Experience
- **Local Library landing screen** — instant access to **Songs**, **Albums**, **Artists**, **Folders**, and **Playlists** scanned from device and USB storage.
- **Folder filtering & metadata** — folder selection, album track-number sorting, embedded cover art, and track tag inspection.
- **Offline playlists, likes & Replay** — local playlist management, Liked Songs, offline playback history & Replay listening summaries, and local backup import/export.
- **Embedded & sidecar `.lrc` lyrics** — synced lyrics rendering with Apple-like lyrics animation (credit to [binimum](https://github.com/binimum/am-lyrics)) and offline lyrics share cards.
- **Artwork-driven Material 3 UI** — dynamic palette extracted from embedded album art with frosted-glass Haze bars.
- **Stats for Nerds & Sleep Timer** — live codec, bitrate, sample rate, bit depth, and output routing readout, plus preset or end-of-track sleep timer.

    </td>
  </tr>
</table>

</div>

---

<div align="center">

<h1><a id="platforms"></a>Platforms & Modules</h1>

</div>

| Module | Description |
| --- | --- |
| `:app` | Android phone & tablet player (Local Library, DSP/EQ, bit-perfect USB DAC, Android Auto, home-screen widgets, Quick Settings tile). |
| `:tv` | Android TV / Google TV / Fire TV Leanback player (local & USB storage Library, local Search, Now Playing with synced lyrics, Spatial Audio, display refresh-rate matching). |
| `:wearos` | Wear OS companion communicating offline via the Wearable Data Layer (`WearBridge`). |
| `:shared` & `:sharedUi` | Kotlin Multiplatform shared domain/playback models and Compose Multiplatform player UI. |

---

<div align="center">

<h1><a id="building"></a>Building from Source</h1>

</div>

### Prerequisites
- **JDK 21**
- **Android SDK** (API 36+; API 37 platform for AAR metadata check, or pass `-x :app:checkDevDebugAarMetadata -x :tv:checkDevDebugAarMetadata`)
- **Android NDK + CMake** for building native libraries

### Commands

```bash
# Run unit tests
./gradlew :shared:jvmTest :sharedUi:jvmTest :app:testDevDebugUnitTest

# Compile phone & TV Kotlin sources (on SDK 36 without android-37 installed)
./gradlew :app:compileDevDebugKotlin :tv:compileDevDebugKotlin \
  -x :app:checkDevDebugAarMetadata -x :tv:checkDevDebugAarMetadata
```

---

<div align="center">

<h1><a id="contributing"></a>Contributing</h1>

We welcome contributions to BitChord! Please review our [Contributing Guide](CONTRIBUTING.md) and [Code of Conduct](CODE_OF_CONDUCT.md) before submitting a Pull Request.

[**Contributing Guide**](CONTRIBUTING.md) · [**Code of Conduct**](CODE_OF_CONDUCT.md) · [**Maintainers**](MAINTAINERS.md) · [**Security**](SECURITY.md)

</div>

---

<div align="center">

<h1><a id="support"></a>Support</h1>

BitChord is free and always will be — if it's earned a spot in your rotation, you can chip in here:

<a href="https://ko-fi.com/kushagrasinghx" target="_blank" rel="noopener noreferrer"><img src="https://cdn.jsdelivr.net/gh/JMcrafter26/badges@main/src/assets/donate/kofi-singular-alt/cozy.svg" alt="Support me on Ko-fi" height="55"/></a>
<a href="https://paypal.me/kuxhagrasingh" target="_blank" rel="noopener noreferrer"><img src="https://cdn.jsdelivr.net/gh/JMcrafter26/badges@main/src/assets/donate/paypal-plural/cozy.svg" alt="Support us on PayPal" height="55"/></a>

<br/>
<img src="upi_support.jpg" alt="UPI Support" width="250" />

</div>

---

<div align="center">

<h1><a id="license"></a>License & Disclaimer</h1>

BitChord does not host, upload, or distribute audio files and plays user-supplied local media only.

This project is licensed under the **GNU General Public License v3.0 (GPLv3)**. See the [LICENSE](LICENSE) file for details.

</div>
