# Build libisland_core.so for Android ABIs & generate UniFFI Kotlin bindings
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$RustDir = Join-Path $Root "rust-core"
$JniLibs = Join-Path $Root "android-app\app\src\main\jniLibs"
$KotlinOut = Join-Path $Root "android-app\app\src\main\java"

Write-Host "1/4 Memastikan target Rust Android terpasang..." -ForegroundColor Cyan
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android

Write-Host "2/4 Mengompilasi libisland_core.so via cargo-ndk..." -ForegroundColor Cyan
Push-Location $RustDir
try {
    cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o $JniLibs build --release

    Write-Host "3/4 Menghasilkan Kotlin bindings via uniffi-bindgen..." -ForegroundColor Cyan
    $SoPath = Join-Path $JniLibs "arm64-v8a\libisland_core.so"
    cargo run --bin uniffi-bindgen -- generate --library $SoPath --language kotlin --out-dir $KotlinOut

    Write-Host "4/4 Menjalankan Rust unit tests..." -ForegroundColor Cyan
    cargo test
} finally {
    Pop-Location
}

Write-Host "Selesai! Native Rust (.so) + UniFFI Kotlin bindings siap dipakai di Android Studio." -ForegroundColor Green
