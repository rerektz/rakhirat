# RAkhirat

App Android sederhana: jadwal sholat (Kemenag RI via Aladhan API), notifikasi azan, arah kiblat kompas.

## Build

Butuh JDK 17 + Android SDK. Gradle wrapper **8.13** (AGP 8.13.0 tidak kompatibel Gradle 9.x).

```
gradlew assembleDebug        # APK debug: app/build/outputs/apk/debug/app-debug.apk
gradlew testDebugUnitTest    # unit test PrayerTest
```

Release (ditandatangani dari environment, file kunci jangan masuk repo):

```
RA_KEYSTORE=/path/keystore.jks RA_STORE_PASSWORD=... RA_KEY_ALIAS=... RA_KEY_PASSWORD=... gradlew assembleRelease
```

Tanpa env itu, `assembleRelease` menghasilkan APK unsigned yang tidak bisa dipasang.

## Izin & cara kerja

- Lokasi (opsional, fallback Jakarta), notifikasi, alarm exact.
- Jadwal dimuat dari `api.aladhan.com` method 20, disimpan di SharedPreferences bersama tanggal dari API.
- Alarm dipasang ulang setelah reboot/update app. Tanpa izin exact-alarm, azan bisa molor di mode Doze
  (ketuk baris status di app untuk membuka Settings).
- Di HP dengan battery-killer agresif (Xiaomi/Oppo/dll.), whitelist autostart/battery-unrestricted secara manual.
