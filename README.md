# Kadim Zar

**Kadim Zar**, yapay zekâ Oyun Yöneticisi (Game Master) eşliğinde oynanan, metin odaklı, D20 zar mekaniklerine sahip **Türkçe masaüstü FRP / RPG** Android uygulamasıdır.

> **English Summary:** Kadim Zar is an offline-first story persistence + Firebase AI Logic powered Turkish tabletop RPG (D20) Android application built with Kotlin, Jetpack Compose, Material 3, and Room.

---

## Özellikler / Features

- **Çoklu Evren & Ton Seçimi:** Karanlık Fantezi, Yüksek Fantezi, Cyberpunk, Kozmik Korku, Kıyamet Sonrası veya tamamen özel evren kurgusu; *Neşeli & Kahramanca*, *Dengeli Macera* ve *Zorlayıcı & Karanlık* anlatım tonları.
- **Esnek Karakter Oluşturma:** Doğal metin isteminden AI ile otomatik karakter kâğıdı üretme veya Point-Buy / 4d6 Drop Lowest zar yöntemleriyle manuel oluşturma.
- **Dinamik D20 Zar & Taktiksel Savaş:** Avantaj / Dezavantaj zarları, İlham puanı harcama, serbest zar tepsisi (d4–d100), mesafe bantları (`Yakın`, `Orta`, `Uzak`) ve inisiyatif takibi.
- **Canlı Hikâye Masası:**
  - Her oyuncu mesajı altında **Geri Al** ve bağımsız hikâye **Dallandır** desteği
  - Karakter yetenekleri, büyüler ve envanterdeki eşya özelliklerini tek dokunuşla cümleye ekleyen açılır menü
  - **Görevler**, **Kişiler** (ilişki puanı, üslup, geçmiş ve düzenlenebilir **Keşfedilen Mekânlar** notları) ve **Savaş** sekmeleri
  - **Oda Kurgusu & Kronikler:** Macera özeti, otomatik/manuel bölüm özetleri, kişisel oyuncu notları ve Test Modu'nda düzenlenebilen gizli DM notları
- **Okuma & Ses Deneyimi:** Türkçe TTS (sesli okuma), ayarlanabilir yazı tipi/ölçeği, zar titreşim & ses efektleri ve prosedürel ortam sesleri (Taverna, Orman, Zindan, Yağmur).
- **Tamamen Cihaz İçi Kayıt:** Tüm maceralar, karakterler, envanter ve kayıt noktaları Room (SQLite) üzerinde yerel olarak saklanır.

---

## Teknoloji Yığını / Tech Stack

- **Dil & UI:** Kotlin, Jetpack Compose, Material Design 3 (Edge-to-Edge, Adaptive Layouts)
- **Yapay Zekâ:** Firebase AI Logic SDK (`Firebase.ai`) + Firebase App Check (istemcide Gemini API anahtarı saklanmaz)
- **Yerel Veritabanı:** Room + KSP
- **Mimari:** MVVM + `StateFlow` + `CampaignRepository`

---

## Kurulum / Local Setup

Bu depo güvenlik nedeniyle canlı Firebase yapılandırma ve imza dosyalarını içermez. Kendi ortamınızda derlemek için:

1. **Firebase Projesi Oluşturun:**
   - [Firebase Console](https://console.firebase.google.com/) üzerinden yeni bir proje oluşturun ve `com.aistudio.kadimzar.rkmvqt` paket adıyla (veya kendi belirlediğiniz `applicationId` ile) Android uygulamanızı ekleyin.
   - Projede **Firebase AI Logic (Gemini Developer API)** ve **App Check** servislerini etkinleştirin.
2. **Yapılandırma Dosyalarını Ekleyin:**
   - `app/google-services.example.json` dosyasını `app/google-services.json` olarak kopyalayıp kendi Firebase değerlerinizle doldurun.
   - Release derlemelerinde App Check için `app/firebase_applet_config.example.xml` dosyasını `app/src/main/res/values/firebase_applet_config.xml` konumuna kopyalayıp `recaptcha_site_key` değerinizi girin.
   - *(Debug derlemelerde `DebugAppCheckProviderFactory` otomatik kullanılır; Logcat üzerinden alınan debug token'ını Firebase Console → App Check → Debug tokens altına ekleyebilirsiniz.)*
3. **Derleyin ve Test Edin:**
   ```bash
   ./gradlew :app:assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```
4. **Release İmzalama (İsteğe Bağlı):**
   `app/build.gradle.kts` içindeki `release` imzalama yapılandırması `KEYSTORE_PATH`, `STORE_PASSWORD` ve `KEY_PASSWORD` ortam değişkenlerini okur (varsayılan dosya yolu `my-upload-key.jks`). Kendi release build'inizi alırken bu ortam değişkenlerini tanımlayın.

---

## Lisans / License

Bu proje [MIT Lisansı](LICENSE) ile lisanslanmıştır.
