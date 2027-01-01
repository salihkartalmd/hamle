# Hamle

Ders çalışmak için dokunsal satranç saati — yerel, hesapsız ve reklamsız native Android uygulaması.

## Felsefe
Oturum açıkken ya **Odak** akar ya **Mola**. Klasik Pomodoro uygulamalarının aksine mola uzadığında o da ölçülür; günün sonunda odak ve mola dengeni çıplak gözle görürsün.

## v0.1.0-beta Özellikleri
- **Çift Taraflı Satranç Saati:** Dokunsal Odak ve Mola pedleri, mekanik plunger çubuğu, haptik titreşim ve sentetik mekanik tık sesi.
- **Yatay Masa Saati Modu:** Telefon veya tableti yan çevirdiğinde sol/sağ tam ekran masa saati + ekran açık tutma seçeneği.
- **3 Mod:** Serbest (kronometre), Akış (Flowtime, odak oranına göre önerilen mola), Pomodoro (hedefli + aşım ölçümü).
- **Ders / Konu Etiketleri:** Odak sırasında tek dokunuşla etiket değiştirme (önceki blok otomatik kaydedilir), özel etiket ekleme/silme.
- **Günüm & Analiz:** 24 saatlik zaman şeridi, odak/mola bölünme oranı, günlük hedef çubuğu, ders dağılımı, son 7 gün grafiği ve geçmiş blokları düzenleme / manuel blok ekleme.
- **Canlı Bildirim:** Uygulama arka plandayken bildirim çubuğundan tek tıkla Odak↔Mola geçişi, duraklatma ve bitirme.
- **Tasarım:** Açık (fildişi) / Koyu (AMOLED) / Sistem tema ve 4 seçilebilir renk çifti (Orman & Toprak, Kobalt & Kehribar, Mürekkep & Vermilyon, Adaçayı & Kil).
- **Veri Sende:** %100 yerel (`DataStore` + JSON), tek dosya JSON yedek/geri yükleme ve CSV dışa aktarım.

## Mimari
- Kotlin 2.4.21, Jetpack Compose, Material 3, `minSdk 31`, `compileSdk 37.1`, `targetSdk 37`, Gradle 9.6.0, AGP 9.4.1
- Tek atomik durum ve saf reducer (`HamleReducer`), duvar saati (`epochMillis`) tabanlı sıfır sapmalı zamanlama
- Paket: `com.salihkartal.hamle`
