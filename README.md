# Kadim Zar

**Kadim Zar**, yapay zekâ Oyun Yöneticisi (Game Master) eşliğinde oynanan, metin odaklı, D20 zar mekaniklerine sahip **Türkçe masaüstü FRP / RPG** Android uygulamasıdır. Tamamen **Saf BYOK (Bring Your Own Key)** mimarisiyle çalışır; sunucu veya geliştirici kotasına bağlı değildir.

> **English Summary:** Kadim Zar is an offline-first story persistence + pure BYOK (Google Gemini, OpenAI, Anthropic Claude, and OpenAI-compatible endpoints) Turkish tabletop RPG (D20) Android application built with Kotlin, Jetpack Compose, Material 3, and Room.

---

## Özellikler / Features

- **Saf BYOK & Çoklu AI Sağlayıcı Desteği:**
  - **Google Gemini**, **OpenAI**, **Anthropic Claude** ve **OpenAI-Uyumlu** (OpenRouter, Groq, Together, LM Studio, Ollama) sağlayıcılarıyla çalışır.
  - **Otomatik Model Keşfi (`/models`):** API anahtarı test edildiğinde hesaba açık sohbet/metin modellerini otomatik çeker, embedding/TTS/görsel modelleri eler, önerilen bir modeli ön-seçili getirir ve `/models` sunmayan uç noktalar için elle Model ID girişini destekler.
  - **Cihaz İçi Anahtar Güvenliği:** API anahtarları **Android Keystore (AES/GCM)** ile şifrelenerek saklanır ve bulut/cihaz yedeklemelerine dahil edilmez.
  - **Şeffaf Model Gösterimi:** Üretilen her DM sahnesi ve karakter kartının altında yanıtı üreten sağlayıcı ve API yanıtında dönen gerçek model adı görüntülenir.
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
- **Yapay Zekâ & Güvenlik:** Doğrudan sağlayıcı REST adaptörleri (`AiProviderGateway` + yapısal JSON / URL güvenlik ara katmanı) ve Android Keystore `AES/GCM` gizli anahtar deposu
- **Yerel Veritabanı:** Room + KSP
- **Mimari:** MVVM + `StateFlow` + `CampaignRepository`

---

## Kurulum / Local Setup

Bu uygulama harici bir Firebase projesi veya sunucu gizli anahtarı gerektirmez; doğrudan derlenip çalıştırılabilir:

1. **Derleyin ve Test Edin:**
   ```bash
   ./gradlew :app:assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```
2. **AI Sağlayıcınızı Bağlayın:**
   - Uygulamayı açtıktan sonra ana ekrandaki **Anahtar & Model Seç** kartından veya yan menüdeki **AI Sağlayıcı, Model & Kota** ekranından sağlayıcınızı seçin, kendi API anahtarınızı girip **Test Et / Modelleri Getir** butonuna dokunun.
3. **Release İmzalama (İsteğe Bağlı):**
   `app/build.gradle.kts` içindeki `release` imzalama yapılandırması `KEYSTORE_PATH`, `STORE_PASSWORD` ve `KEY_PASSWORD` ortam değişkenlerini okur (varsayılan dosya yolu `my-upload-key.jks`). Kendi release build'inizi alırken bu ortam değişkenlerini tanımlayın.

---

## Lisans / License

Bu proje [MIT Lisansı](LICENSE) ile lisanslanmıştır.
