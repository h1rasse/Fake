# FakeNotif Demo

Simulator notifikasi lokal untuk kebutuhan demo/testing. Semua judul dan isi notifikasi diberi konteks **DEMO**; aplikasi tidak boleh digunakan untuk menyamar sebagai bank atau layanan pihak lain.

## Android

```bash
./gradlew assembleDebug
```

APK debug dibuat di `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions memasang Android SDK yang diperlukan sebelum menjalankan build.

## iOS

Implementasi native SwiftUI berada di `ios/FakeNotif.xcodeproj`. Fitur yang tersedia: template/custom message demo, nominal tetap/random, jumlah dan jeda notifikasi, pemilih ikon, serta pembatalan antrean notifikasi lokal.

```bash
xcodebuild -project ios/FakeNotif.xcodeproj \
  -scheme FakeNotif \
  -sdk iphonesimulator \
  -destination 'generic/platform=iOS Simulator' build
```

Workflow `.github/workflows/ios.yml` berjalan di macOS GitHub Actions dan menghasilkan `FakeNotif-unsigned.ipa` sebagai artifact untuk validasi. IPA unsigned **tidak dapat dipasang langsung** ke iPhone. Untuk IPA yang dapat dipasang, proyek harus di-archive dan ditandatangani dengan Apple Developer certificate serta provisioning profile/team yang sesuai, kemudian diekspor melalui Xcode atau proses CI organisasi.

Di iOS, nama aplikasi pada notification header selalu berasal dari bundle aplikasi dan tidak dapat diganti secara dinamis seperti field `appName` Android. Nilai tersebut dipakai sebagai subtitle dan tetap diberi label `[DEMO]`.
