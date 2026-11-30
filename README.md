# Meteliksizler Oyun — Android + iOS (Compose Multiplatform, WebView yok)

Kotlin + Jetpack Compose ile yazılmış istemci: 101 Okey, Klasik Okey, Pişti, İhaleli Batak, Satranç, Tavla, Mangala ve 8 Top Bilardo. Web sitesiyle **aynı hesapları, aynı salonları ve aynı Node.js oyun odalarını** kullanır; webden ve telefondan oynayanlar aynı masaya oturur.

## Nasıl bağlanır?

| Katman | Kullanılan |
|---|---|
| Giriş / kayıt / lobi / masa aç / masaya otur | `api/mobile/*.php` (JSON + Bearer token) |
| Oyun hamleleri, sohbet, ikram | Socket.IO (uygulamadaki ortak Engine.IO v4 uzun-yoklama istemcisi, `net/Socket.kt`) → `api/mobile/socket/` → mevcut `api/socket-io.php` köprüsü → Node.js `127.0.0.1:3001` |
| Socket kimliği | PHP `socket_token()` (web ile aynı HMAC imzası). `SOCKET_TOKEN_SECRET` uygulamada **yoktur**. |

Uygulama web istemcisinin (`game101.js`) gönderdiği olayların aynısını gönderir: `join_table`, `draw_deck`, `take_discard`, `respond_side_discard_101`, `open_101`, `add_groups_101`, `layoff_101`, `finish_101`, `discard_tile`, `start_game`, `add_bot`, `remove_bot`, `send_chat`, `send_gift`, `report_user`, `leave_table`.

## Sunucuya yüklenecek PHP dosyaları

```
api/mobile/register.php        (yeni)  mobil üyelik, IP başına saatlik sınır
api/mobile/gifts.php           (yeni)  ikram ürünleri + bakiye
api/mobile/socket/index.php    (yeni)  socket köprüsü için "/" ile biten yol
api/mobile/common.php          (güncel) socketPath => '/api/mobile/socket/'
```

İsteğe bağlı ayar: `settings` tablosuna `mobile_register_per_hour` (varsayılan 3).

Kontrol: tarayıcıda aşağıdaki adres `0{"sid":"...` ile başlayan bir Engine.IO yanıtı döndürmelidir (404 veya HTML sayfası dönmemeli):

```
https://meteliksizler.com/api/mobile/socket/?EIO=4&transport=polling
```

## Proje yapısı

```
composeApp/
  src/commonMain   ekranlar, oyun mantığı, API, Socket.IO istemcisi (iki platform ortak)
  src/androidMain  MainActivity, Media3 radyo servisi, Android'e özel parçalar
  src/iosMain      iOS giriş noktası, AVPlayer radyo, resim seçici, yön kilidi
iosApp/            Xcode projesi tanımı (XcodeGen: project.yml), Swift giriş noktası
```

Sunucu adresi `composeApp/src/commonMain/kotlin/com/meteliksizler/oyun/platform/Platform.kt` içindeki `AppConfig.BASE_URL` alanındadır.

## Derleme

### Android

1. Android Studio (Ladybug veya üstü) → **Open** → proje klasörü.
2. Gradle senkronizasyonu bitince `composeApp` yapılandırmasıyla **Run ▶** (Android 7.0+).

Yayın APK/AAB: **Build → Generate Signed App Bundle / APK**. Anahtar dosyasını (`.jks`) projeye koymayın.

### iOS (Windows'tan, GitHub Actions ile)

Mac gerekmez. Her `push` işleminde `.github/workflows/build.yml` çalışır ve iki dosya üretir:

- **Android APK** (`Meteliksizler-android-debug`)
- **İmzasız iOS IPA** (`Meteliksizler-ios-unsigned-ipa`)

İndirme: GitHub → **Actions** → son çalışma → sayfanın altındaki **Artifacts**.

İmzasız IPA'yı iPhone'a kurmak için (ücretsiz Apple ID yeterli):

1. Windows'a [Sideloadly](https://sideloadly.io) kurun. iTunes ve iCloud'un Apple sitesinden indirilen (Microsoft Store olmayan) sürümleri gerekir.
2. iPhone'u USB ile bağlayın, IPA'yı Sideloadly'ye sürükleyin, Apple ID'nizi yazın, **Start**.
3. iPhone'da **Ayarlar → Genel → VPN ve Aygıt Yönetimi** bölümünden geliştiriciye güvenin.
4. iOS 16+ için **Ayarlar → Gizlilik ve Güvenlik → Geliştirici Modu**'nu açın.

Ücretsiz Apple ID ile kurulan uygulama **7 günde bir** yeniden imzalanmalıdır. Sideloadly ile tekrar kurmak yeterlidir, veriler silinmez.

Mac'te yerel derleme: `brew install xcodegen && cd iosApp && xcodegen generate && open iosApp.xcodeproj`.

### Derleme kayıtları

Her çalışmanın kaydı `ci-logs-android` ve `ci-logs-ios` dallarına yazılır (`status.txt`, `errors.txt`, tam kayıtlar).

## Ekranlar

- Giriş / Kayıt (web hesabıyla aynı bilgiler)
- Ana sayfa: profil, puan, coin, bütün oyunlar
- Lobi: salon sekmeleri, canlı masa listesi (8 sn'de bir yenilenir), koltuk seçerek oturma, şifreli masa, masa açma (el sayısı, süre, tekli/eşli, şifre, bot, seyirci, sohbet)
- Masa (yatay, tam ekran; iOS'ta da yatay kilit):
  - 2×14 ahşap ıstaka, sürükle-bırak ile dizme
  - Desteden / yandan taşı ıstakada istenen yuvaya sürükleyerek çekme (dokununca ilk boş yuvaya)
  - Taşı **AT** alanına sürükle = at, **göstergeye** sürükle = bitir, **pere** sürükle = işle
  - Taşa dokununca: At / Aç / İşle / Bitir
  - Per ve Çift otomatik dizme, Aç / Yeni Grup, açılış eşiği göstergesi
  - Yandan alma onayı ve "çifte gidiyorum" akışı, el sonu ceza tablosu, maç sonu tekrar oyna
  - Bot ekleme/çıkarma (masa sahibi), sohbet, ikram, şikâyet, sıra titreşimi, geri sayım
  - Bağlantı koparsa otomatik yeniden bağlanır ve masaya kaldığı yerden döner

## Bilinen fark

Web'deki `okey-arranger.js`, 12-13-1 gibi dönen seriler de kuruyor. Sunucu kuralı (`okey101Rules.validateRun`) bunları kabul etmiyor. Android dizicisi yalnız 1-13 arasındaki serileri kurar. Web'de de aynı düzeltme için `allowedRunSequences()` içindeki ikinci döngü kaldırılabilir.

## Diğer oyunlar

| Oyun | Ekran | Gönderilen olaylar |
|---|---|---|
| Klasik Okey | 101 ile aynı ıstaka; göstergeye bırakarak bitir, "Göster" | `draw_deck`, `take_discard`, `discard_tile` (`finish`), `show_indicator` |
| Pişti | Yerdeki kart, deste, el | `play_pisti_card` |
| İhaleli Batak | 4 yönlü el, ihale çubuğu (5-13 / pas), koz seçimi, oynanabilir kartlar parlar | `bid_batak`, `choose_batak_trump`, `play_batak_card` |
| Mangala | 2×6 kuyu + hazneler | `play_mangala_pit` |
| Satranç | 8×8 tahta (siyahta döner), yasal hamle noktaları, terfi seçimi, pes et | `move_chess`, `resign_chess` |
| Tavla | 24 hane, kırık çubuğu, zar, topla, pes et | `roll_tavla`, `move_tavla`, `resign_tavla` |
| 8 Top Bilardo | Canvas masa, sürükleyerek nişan, güç çubuğu, hedef top + cep seçimi, beyaz top yerleştirme, sunucu animasyonu | `place_pool8_cue`, `shoot_pool8` |

Hamle kuralları sunucuda (`node/src/*Rules.js`) doğrulanır; uygulama sunucunun gönderdiği yasal hamle listelerini (`legalCardIds`, `legalMovesByFrom`, `legalMoves`, `legalPits`) kullanır.
