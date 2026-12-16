# Third-Party Open-Source Licenses & Attributions

VaultGallery is independently authored and licensed under the **GNU General Public License v3.0 (GPL-3.0)**.
It relies on the following open-source libraries and projects, whose respective copyrights and licenses remain with their original authors:

| Project / Library | License | Usage in VaultGallery |
| :--- | :--- | :--- |
| **AndroidX / Jetpack Compose / Room / Navigation / DataStore / WorkManager / Biometric** | Apache-2.0 | UI framework, local database, preferences, background sync, biometric auth |
| **AndroidX Media3 (ExoPlayer, UI, Session)** | Apache-2.0 | Hardware-accelerated video playback, subtitles, MediaSession |
| **Kotlin / Kotlinx Coroutines / Kotlinx Serialization** | Apache-2.0 | Language runtime, concurrency, JSON serialization |
| **Coil** (`io.coil-kt:coil-compose`) | Apache-2.0 | Memory-only encrypted image & video thumbnail decoding |
| **OkHttp** (`com.squareup.okhttp3:okhttp`) | Apache-2.0 | Google Drive v3 REST API & HTTP Range streaming |
| **Google Play Services Auth** | Android Software Development Kit License | Optional user-configured Google Drive OAuth authorization |
| **youtubedl-android** (`io.github.junkfood02.youtubedl-android:library`, `:ffmpeg`, `:aria2c`) | GPL-3.0 | Embedded `yt-dlp` Python runtime, `FFmpeg` muxer, and `aria2c` native multi-connection downloader |
| **yt-dlp** (`app/src/main/res/raw/ytdlp`) | The Unlicense (Public Domain) | Bundled `yt-dlp` zipapp (including upstream Douyin extractor & short-link fix) invoked via `youtubedl-android` |
| **FFmpeg** | GPL / LGPL | Audio/video stream muxing (invoked via `youtubedl-android:ffmpeg`) |
| **aria2** | GPL-2.0-or-later (with OpenSSL exception) | Multi-connection HTTP/HTTPS accelerated downloader (invoked via `youtubedl-android:aria2c`) |
| **ONNX Runtime** (`com.microsoft.onnxruntime:onnxruntime-android`) | MIT | On-device offline neural inference runtime for optional SigLIP 2 vision-language model pack |
| **Google SigLIP 2** (`onnx-community/siglip2-base-patch16-224-ONNX`) | Apache-2.0 | Optional user-downloaded multilingual offline vision-language weights (never bundled in APK; zero cloud upload) |
| **JUnit 4** | Eclipse Public License 1.0 | Unit testing |

## Trademark Notice

Android, Google, Google Drive, YouTube, TikTok, X (Twitter), Douyin, Bilibili, and Seal are trademarks or registered trademarks of their respective owners. VaultGallery is an independent open-source project and is not affiliated with, endorsed by, or sponsored by any of the above entities.
