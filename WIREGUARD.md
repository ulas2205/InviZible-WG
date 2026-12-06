# InviZible Pro — WireGuard Entegrasyon Notları

> Son güncelleme: 05.12.2026 (akşam) — Bu dosya, çalışmaya daha sonra
> kaldığı yerden devam etmek için durum özetidir.

## 1. Kaynak ve ortam

- Repo: `Gedsh/InviZible` (`master`, sığ klon — tam geçmiş yok;
  gerekirse `git fetch --unshallow`), kök klasör:
  `C:\Users\prt\AndroidStudioProjects\nvizibleFork`
- `android-filepicker` alt modülünün sabit commit'i upstream'de yok;
  yerine `release` dalı HEAD'i (`7118af9`) kullanılıyor.
- Kurulan araçlar: Git 2.56.1 (winget), NDK `28.2.13676358`,
  CMake `3.22.1`, SDK platform 35/36/37 + build-tools 36.0.0,
  Android Studio JBR (JDK 25, `java` PATH'te yok).
- Debug derleme:
  ```powershell
  $env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
  .\gradlew.bat :tordnscrypt:assembleFdroidArm64Debug
  ```
  APK: `tordnscrypt\build\outputs\apk\fdroidArm64\debug\tordnscrypt-fdroid-arm64-debug.apk`
- ⚠️ `tordnscrypt/owner.gradle`'i etkinleştirme (geliştiricinin
  Linux keystore yolları var). Release derlemesi henüz yapılmadı:
  imza yapılandırması + R8 testi gerekiyor.

## 2. WireGuard entegrasyonu (A yolu — resmi tunnel kütüphanesi)

- Bağımlılık: `com.wireguard.android:tunnel:1.0.20260102` (Maven)
  + `coreLibraryDesugaringEnabled` / `desugar_jdk_libs:2.0.3`.
- Kütüphane minSdk 24 istiyor; uygulama minSdk 23 kaldığı için
  manifestte `<uses-sdk tools:overrideLibrary="com.wireguard.android.tunnel" />`
  var ve WG başlatma API 24+ ile korunuyor.
- Yalnızca `GoBackend` (userspace) kullanılıyor. Kernel backend,
  istatistik, always-on/lockdown ve QR içe aktarma arayüzleri
  kütüphanede hazır ama henüz bağlanmadı.
- Ana sınıflar:
  - `wireguard/WireguardTunnelManager.java` — singleton; profil
    yönetimi, başlat/durdur, etkin config oluşturma, DNS yönlendirme
  - `wireguard_fragment/WireguardRunFragment.java` — WG sekmesi
    (sekme adı: **WG**)
  - `wireguard/WireguardAppsActivity.java` — uygulama seçici
- ProGuard: `com.wireguard.**` keep kuralları eklendi (Go JNI köprüsü).

## 3. Profiller ve içe aktarma

- Profiller: `app_data/wireguard/profiles/<ad>.conf`;
  eski tekil dosya `app_data/wireguard/wg0.conf` "wg0" profili olarak
  geriye uyumlu okunuyor.
- İçe aktarma: sistem dosya seçici (SAF) ile tek `.conf` veya
  **ZIP** (ZIP içindeki her `.conf` ayrı profil olur; geçersiz olanlar
  atlanır, adlar temizlenir/tekilleştirilir, her biri `Config.parse`
  ile doğrulanır).
- Tünel adı her zaman `wg0`; profil adı yalnızca dosya/etiket adı.
- Test ZIP'i: cihazda `/sdcard/Download/prg/wireguard-export.zip`
  (resmi WG uygulamasından export; 6 profil: i1, nl1, nl2, nl3, nl4, r1).

## 4. Uygulama başına filtre (Included / Excluded)

- WG sekmesindeki **Uygulama seç…** ekranı: mod = Tümü / Yalnızca
  seçilenler (Included) / Seçilenler hariç (Excluded).
- Tercihler: `WireguardAppFilterMode`, `WireguardIncludedApps`,
  `WireguardExcludedApps` (paket adı setleri).
- Başlatmada etkin config yeniden kuruluyor: profil dosyası esas
  alınıp filtre tercihi varsa dosyanın kendi Included/Excluded
  alanlarının yerine geçiyor (`Interface.Builder`).
- Kayıtlı durum (05.12 akşamı): mod=`included`, uygulamalar:
  com.whatsapp, org.telegram.messenger, com.brave.browser,
  ch.protonmail.android, me.proton.wallet.android,
  com.microsoft.office.officehubrow.

## 5. DNS üzerinden DNSCrypt (çıkış WG, DNS InviZible)

- Anahtar: `WireguardDnsViaDnscrypt` (WG sekmesindeki switch).
- **Önemli bulgular:**
  - Loopback DNS (`127.0.0.1`) Android `VpnService.Builder`
    tarafından reddediliyor → `IllegalArgumentException: Bad address`.
  - Bu ROM'da `ip_unprivileged_port_start=1024`: ayrıcalıksız süreç
    53 portunu bağlayamaz (denendi, hem v4 hem v6).
  - Çözüm: **root iptables REDIRECT** — OUTPUT zincirinde udp/tcp
    dport 53 → DNSCrypt portu (varsayılan 5354); kendi uygulama
    UID'si muaf (DNSCrypt'in kendi upstream trafiği döngüye girmesin).
    Kurallar WG durunca kaldırılıyor, başlamadan önce temizleniyor.
  - Rootsuz cihazda anahtar açık başlatma net bir hatayla durur
    ("...requires root"); ServiceVPN'e dokunulmadan hata verir.
- WG başlarken DNSCrypt çalışmıyorsa `ModulesService.ensureDnsCryptRunning()`
  modülü başlatıp RUNNING olmasını bekliyor (20 sn).
- Bilinen kısıtlar: bu kernelde `ip6tables nat` tablosu yok → IPv6
  DNS yönlendirmesi uygulanamıyor; IPv6 DNS sorguları WG DNS'inden gider.
- Zincir notu: Kendi uygulamamız Included listesinde **değilse**
  DNSCrypt'in upstream bağlantıları WG'den geçmez, doğrudan çıkar
  (sorgu içeriği DNSCrypt ile şifreli ama çözücü ev IP'sini görür).
  Zincirin tam olması için InviZible'ın kendisinin de Included
  listesine eklenmesi gerekir.

## 6. Karşılıklı dışlama ve katmanlar

- Android'de tek aktif VPN: WG başlarken `ServiceVPNHelper.stop`
  ile InviZible'ın ServiceVPN tüneli durduruluyor (neden:
  `VPNReason.WIREGUARD_TUNNEL_START`).
- Tor/DNSCrypt süreçleri WG açıkken de çalışmaya devam eder
  (yerel proxy portları: Tor SOCKS 9050/Trans 9040, DNSCrypt 5354);
  sistem trafiği WG'de olduğunda bunlardan geçmez.
- Durumlar `ModulesStatus`'ta: `wireguardState` diğer modül
  alanlarıyla aynı desende.

## 7. Cihaz test sonuçları (05.12.2026 akşamı)

- Kurulum: `9fc93ba6` (Mi 9T/davinci), USB ADB, `-r` başarılı.
- ZIP içe aktarma: 6 profil + eski wg0 listelendi; profil değişimi çalışıyor.
- `nl2` ile gerçek el sıkışma: logcat `Received handshake response`.
- Durdurma: temiz (durum STOPPED, yönlendirme kuralı kaldırıldı).
- Browserleaks (Brave, included uygulama) sonuçları:
  - Public IP: Datacamp Limited AS212238, Amsterdam — WG sunucusu
  - IPv6: `n/a` (sızıntı yok)
  - DNS: 5 sunucu (Hetzner / Scaleway / Datacamp) — yerel ISS DNS'i yok
  - WebRTC: boş (aday sızıntısı yok)
- Cihazda root: Magisk `su` çalışıyor (`uid=0`), `OPERATION_MODE=ROOT_MODE`,
  Tor çıkışı TR hariç (`ExcludeNodes {TR}`, StrictNodes), köprü yok.

## 8. Değiştirilen / eklenen dosyalar (özet)

- `tordnscrypt/build.gradle` (desugaring + tunnel bağımlılığı)
- `AndroidManifest.xml` (overrideLibrary + WireguardAppsActivity)
- `proguard-rules.pro` (com.wireguard.** keep)
- `values/strings.xml`, `values-tr/strings.xml` (wg_* anahtarları)
- Yeni: `wireguard/WireguardTunnelManager.java`,
  `wireguard/WireguardAppsActivity.java`,
  `wireguard_fragment/WireguardRunFragment.java`,
  `res/layout/fragment_wireguard_run.xml`,
  `res/layout/activity_wireguard_apps.xml`
- Güncellenen: `ModulesService` (START/STOP_WIREGUARD, DNSCrypt
  hazır bekleme), `ModulesServiceActions`, `ModulesStatus`
  (wireguardState), `PreferenceKeys`, `PathVars`
  (wireguard/profiles yolları), `VPNReason` (yeni değer),
  `ViewPagerAdapter` (5. sekme **WG**)

## 9. Sonraki fikirler

- (Kullanıcının yeni fikirleri buraya eklenecek.)
- Aday işler: QR ile profil içe aktarma, istatistik gösterimi,
  always-on/lockdown, QS tile, kernel backend probu (root),
  InviZible'ın kendisini Included listesine ekleyip DNS zincirini
  tamamlama, release imzalama + R8 doğrulaması.
