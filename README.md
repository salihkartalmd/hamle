# Hamle

Ders çalışmak için dokunsal satranç saati — pil dostu, yerel, hesapsız ve reklamsız native Android uygulaması.

## Felsefe
Oturum açıkken ya **Odak** akar ya **Mola**. Klasik Pomodoro uygulamalarının aksine mola uzadığında o da ölçülür; günün sonunda odak ve mola dengeni çıplak gözle görürsün.

## Öne Çıkan Özellikler (`v0.2.0-beta`)
- **Bar’sız Tam Ekran Satranç Saati:** Alt navigasyon barı olmadan tüm ekranı kaplayan dokunsal Odak ve Mola pedleri, mekanik plunger çubuğu, haptik titreşim ve sentetik mekanik tık sesi. Yatayda tam ekran masa saatine dönüşür.
- **Pil Dostu Always-On (AOD) Modu:** Üst soldaki `HAMLE` başlığına tek dokunuşla saf `#000000` AMOLED siyah, düşük parlaklıklı ve OLED burn-in korumalı (dakikalık piksel kaydırmalı) Always-On moduna geçer. Saniye kapalıyken yalnızca dakikada 1 kez çizim yapar; tek dokunuşla Odak/Mola geçişi sürer, çift dokunuş veya geri hareketiyle çıkılır.
- **En Düşük Şarj Tüketimi:** Sürekli GPU animasyonları kaldırıldı; uyarlamalı ticker boşta, duraklatılmışken veya arka planda tamamen uyur (0 wake-up), aktifken tam saniye/dakika sınırında uyanır.
- **Android 16+ Live Notifications (Live Updates):** `POST_PROMOTED_NOTIFICATIONS` ve `setRequestPromotedOngoing(true)` ile durum çubuğu canlı kronometre hapı, kilit ekranı canlı kartı ve tek tıkla Odak↔Mola / Duraklat / Bitir aksiyonları.
- **3 Mod & Ders Etiketleri:** Serbest, Akış (Flowtime) ve Pomodoro modları; odak sırasında etiket değiştirince önceki bloğu otomatik bölen ders etiketleri.
- **Günüm & Analiz:** 24 saatlik zaman şeridi, odak/mola bölünme oranı, günlük hedef çubuğu, ders dağılımı, son 7 gün grafiği, zaman bloğu düzenleme/silme ve manuel blok ekleme.
- **Veri Sende:** %100 yerel (`DataStore` + JSON), tek dosya JSON yedek/geri yükleme ve CSV dışa aktarım.

## Mimari
- Kotlin 2.4.21, Jetpack Compose, Material 3, `minSdk 31`, `compileSdk 37.1`, `targetSdk 37`, Gradle 9.6.0, AGP 9.4.1
- Tek atomik durum ve saf reducer (`HamleReducer`), duvar saati (`epochMillis`) tabanlı sıfır sapmalı zamanlama
- Paket: `com.salihkartal.hamle`
