# Island Studio Android — Dynamic Island (Kotlin Compose + Rust UniFFI)

Proyek **Dynamic Island** untuk Android yang ringan, hemat baterai, dan siap dikembangkan menjadi ekosistem multi-floating-app:
- **UI & Overlay (Kotlin + Jetpack Compose):** Animasi *spring* 60–120fps, pill Dynamic Island di atas layar, kontrol Spotify gratis tanpa API Key via `NotificationListenerService` + `MediaSessionManager`, dan Auto-Start setelah HP restart (`BootReceiver`).
- **Core Engine (Rust + UniFFI + SQLite):** Database Quick Notes (`rusqlite` bundled), parser Markdown/checklist, format JSON sync yang kompatibel dengan **Island Studio Windows**, serta ekstraksi warna dominan album art secara native.

## Struktur Proyek
- `rust-core/` — Crate Rust (`island_core`) dengan UniFFI + SQLite + dominant color extractor.
- `android-app/` — Proyek Android Studio (Kotlin + Jetpack Compose + Material 3).
- `scripts/build-rust.ps1` — Script otomatis untuk build `libisland_core.so` (`arm64-v8a`, `armeabi-v7a`, `x86_64`) + generate Kotlin UniFFI bindings.

## Prasyarat Build
1. **Android Studio** (dengan Android SDK 35 & **NDK** terpasang lewat SDK Manager).
2. **Rust (`rustup`)** + **`cargo-ndk`**:
   ```powershell
   winget install Rustlang.Rustup
   cargo install cargo-ndk
   ```

## Cara Build & Install ke HP Android
1. **(Opsional tapi disarankan) Build Rust Core `.so` + UniFFI bindings:**
   ```powershell
   cd C:\Users\advan\.gemini\antigravity\scratch\island-android
   .\scripts\build-rust.ps1
   ```
   *(Catatan: `CoreEngineBridge.kt` sudah memiliki fallback Kotlin otomatis, sehingga proyek tetap bisa langsung dibuka & di-build di Android Studio meskipun Rust belum dikompilasi.)*
2. Buka folder `android-app/` di **Android Studio** → biarkan Gradle sync → klik **Run** ke HP Android (atau **Build → Build APK(s)**).
3. Di aplikasi **Island Studio** di HP:
   - Aktifkan **Izin Floating Overlay** (*Display over other apps*).
   - Aktifkan **Akses Media** (*Notification Access*) agar Spotify Free/Premium otomatis terbaca & bisa dikontrol.
   - Atur posisi vertikal notch sesuai kamera depan HP, lalu tekan **Aktifkan Dynamic Island**!
