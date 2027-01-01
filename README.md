<div align="center">

# Hamle

**Ders çalışmak için dokunsal satranç saati — pil dostu, %100 yerel, hesapsız ve reklamsız native Android & Wear OS uygulaması.**

[![Platform](https://img.shields.io/badge/Platform-Android%2012%2B%20%7C%20Wear%20OS-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Version](https://img.shields.io/badge/S%C3%BCr%C3%BCm-v0.6.0--beta-2B6E57?style=flat-square)](https://github.com/salihkartalmd/hamle/releases)

*Oturum açıkken ya **Odak** akar ya **Mola**. Mola uzadığında o da ölçülür; günün sonunda odak ve mola dengeni çıplak gözle görürsün.*

</div>

---

## Ekran Görüntüleri

<div align="center">

| Saat · Açık | Saat · Koyu | Bugün & Oturumlar · Açık | Always-On (AOD) |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/clock-light.png" width="190" alt="Saat ekranı (Açık tema)"/> | <img src="docs/screenshots/clock-dark.png" width="190" alt="Saat ekranı (Koyu tema)"/> | <img src="docs/screenshots/day-light.png" width="190" alt="Bugün ve Oturumlar (Açık tema)"/> | <img src="docs/screenshots/aod-mode.png" width="190" alt="AMOLED Always-On modu"/> |

| Bugün & Analiz · Koyu | Ayarlar · Açık | Ayarlar · Koyu |
| :---: | :---: | :---: |
| <img src="docs/screenshots/day-dark.png" width="210" alt="Bugün ve Analiz (Koyu tema)"/> | <img src="docs/screenshots/settings-light.png" width="210" alt="Ayarlar (Açık tema)"/> | <img src="docs/screenshots/settings-dark.png" width="210" alt="Ayarlar (Koyu tema)"/> |

</div>

---

## Felsefe
Klasik Pomodoro sayaçlarının aksine Hamle, çalışma oturumunu bir satranç saati gibi ele alır: bir düğmeye bastığında Odak başlar, diğerine bastığında Mola akar. Böylece yalnızca ne kadar çalıştığını değil, molaların ne kadar uzadığını ve gün içi ritmini eksiksiz takip edersin.

## Öne Çıkan Özellikler (`v0.6.0-beta`)

### Düz & Dokunsal Satranç Saati Arayüzü
- **Tam Ekran Bar’sız Düzen:** Çıkıntısız düz zemine oturan geniş Odak ve Mola panelleri, haptik geri bildirim ve harici ses dosyası gerektirmeyen sentetik mekanik tık sesi (`ClickSoundPlayer`). Yatayda tam ekran masa saatine dönüşür.
- **4 Belirgin Renk Çifti & Açık/Koyu AMOLED Tema:** Zümrüt & Mercan, Kobalt & Kehribar, Çivit & Kızıl ve Turkuaz & Mürdüm; açık fildişi ve saf koyu AMOLED desteği, yerel `JetBrains Mono` (tabular rakamlar) + `Plus Jakarta Sans` tipografi ve Split Chrono uygulama ikonu.
- **3 Çalışma Modu & Ders Etiketleri:** Serbest, Akış (Flowtime) ve Pomodoro modları; odak sırasında ders etiketi değiştirince önceki bloğu otomatik böler, oturum bitince ana sayaçlar `00:00`'a sıfırlanırken günlük toplam alt satırda ve üst hedefte korunur.

### Oturum Bazlı Günüm & Analiz
- **Genişletilebilir Oturum Kartları:** Aynı oturumdaki tüm Odak/Mola geçişleri tek bir oturum kartında toplanır (ders adları, saat aralığı, toplam süre, Odak/Mola dağılımı ve mini kronolojik şerit). Karta dokununca iç bloklar açılıp tek tek düzenlenebilir ya da tüm oturum tek dokunuşla silinebilir.
- **Günlük ve Haftalık Görünüm:** Odak/mola bölünme oranı, günlük hedef çubuğu, 24 saatlik renkli zaman şeridi, ders dağılımı, son 7 gün çubuk grafiği, manuel kayıt ekleme ve donanım destekli progressive blur kaydırma kenarları.

### Always-On (AOD) Modu & 24 Saat Pil Optimizasyonu
- **Gizli AMOLED AOD Modu:** Üst soldaki `HAMLE` başlığına dokununca saf `#000000` AMOLED siyah, burn-in korumalı (dakikalık piksel kaydırmalı) Always-On moduna geçer. Ortam ışığı sensörüyle (`Sensor.TYPE_LIGHT`) otomatik parlaklık (%3–%55) ayarlar; tek dokunuşla Odak↔Mola geçişi sürer, çift dokunuş veya geri hareketiyle çıkılır.
- **Sıfır Boşta Tüketim:** O(1) baseline saat hesabı (`ClockStaticBaseline`), boşta/arka planda 0 uyandırma, AOD saniyesiz modda dakikada 1 çizim ve çalışan serviste gereksiz IPC çağrısı olmadan duvar saati (`epochMillis`) tabanlı sıfır sapmalı zamanlama.

### Android 16+ Live Notifications & Wear OS Eşlikçi Uygulaması
- **Dinamik Canlı Bildirimler (Live Updates):** `POST_PROMOTED_NOTIFICATIONS` ve `setRequestPromotedOngoing(true)` ile seçili Odak/Mola/Duraklatıldı rengine uyum sağlayan durum çubuğu kronometre chip’i, kilit ekranı canlı kartı ve tek dokunuşla Odak↔Mola / Duraklat / Bitir aksiyonları.
- **Yerel Wear OS (`:wear`) Eşlikçisi:** Google Wearable Data Layer senkronizasyonu, `OngoingActivity` + `StopwatchPart` ile saat kadranında canlı kronometre, saf AMOLED siyah bilek arayüzü ve bilekten kontrol.

### Veri Sende
- **%100 Yerel ve Çevrimdışı:** İnternet veya hesap gerektirmez (`DataStore Preferences` + JSON); tek dosya JSON yedek/geri yükleme ve CSV dışa aktarım desteği.

---

## Kurulum ve Derleme

### Gereksinimler
- **JDK 21**
- **Android SDK 37.1** (`minSdk 31`, `targetSdk 37`)

```bash
git clone https://github.com/salihkartalmd/hamle.git
cd hamle

# Birim testlerini çalıştır
./gradlew :app:testDebugUnitTest

# Telefon Release APK derle (R8 optimizasyonlu)
./gradlew :app:assembleRelease

# Wear OS Release APK derle
./gradlew :wear:assembleRelease
```

> Release imzalama için proje köküne `keystore.properties` dosyası eklenmesi yeterlidir (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).

---

## Proje Mimarisi

```text
app/src/main/java/com/salihkartal/hamle/
├── MainActivity.kt               # Edge-to-edge giriş noktası
├── data/
│   ├── HamleModels.kt            # HamleState, TimeSegment, ActiveSession, HamleAction
│   ├── HamleReducer.kt           # Saf atomik durum geçişleri ve oturum yönetimi
│   ├── HamleAnalytics.kt         # O(1) canlı saat, oturum gruplama, günlük/7 günlük özet, CSV
│   └── HamleRepository.kt        # DataStore Preferences JSON kalıcılığı ve yedekleme
├── service/
│   ├── HamleClockService.kt      # ForegroundService & Android 16+ Live Notifications
│   ├── WearSyncBridge.kt         # Wearable Data Layer telefon↔saat senkronizasyonu
│   └── ClickSoundPlayer.kt       # Sentetik mekanik satranç saati tık sesi
└── ui/
    ├── HamleApp.kt               # Ekran yönlendirme, izinler ve yedek akışları
    ├── HamleViewModel.kt         # Uyarlamalı pil dostu zamanlayıcı ve durum akışı
    ├── AodBrightnessCurve.kt     # Ortam ışığı → logaritmik AOD parlaklık eğrisi
    ├── components/               # Donanım progressive blur kenar perdeleri
    ├── screens/                  # ClockScreen, DayScreen, AodClockScreen, SettingsScreen
    └── theme/                    # 4 renk çifti, açık/AMOLED koyu paletler ve tipografi

wear/                             # Yerel Wear OS 7 eşlikçi uygulaması (OngoingActivity + bilek arayüzü)
```

---

## Teknoloji Yığını
- Kotlin 2.4.21, Jetpack Compose, Material 3, `minSdk 31`, `compileSdk 37.1`, `targetSdk 37`, Gradle 9.6.0, AGP 9.4.1
- Paket: `com.salihkartal.hamle`
