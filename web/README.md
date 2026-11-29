# OtoViser — tanıtım sitesi (www.otoviser.com)

Next.js 16 (App Router) + Tailwind CSS 4. Renkler, ikonlar (Phosphor) ve rozetler mobil uygulamanın
`core/ui/Theme.kt` ve `Components.kt` dosyalarındaki tasarımın aynısıdır.

```bash
npm install
npm run dev     # http://localhost:3000
npm run build   # üretim derlemesi
```

## Dosyalar

- `src/app/globals.css`: renk paleti (mor vurgu ve tonlar)
- `src/components/ui.tsx`: IconTile, StatusChip, PlateLabel, Card, ImageSlot gibi ortak parçalar
- `src/components/site-chrome.tsx`: üst menü, mağaza butonları, alt bilgi
- `src/components/sections.tsx`: sayfa bölümleri (Giriş, Hakkımızda, Hizmetler, Nasıl çalışır, Uygulama, İşletmeler, Yol haritası, İndir, İletişim)
- `src/components/scenes.tsx`: hizmet kartlarındaki CSS ile çizilmiş 3D ikon sahneleri (görsel dosyası kullanmaz)
- `src/components/how-it-works.tsx`: kendiliğinden ilerleyen, tıklanabilir "Nasıl çalışır" adımları
- `src/app/isletmeler/page.tsx` + `src/components/business.tsx`: işletmeler sayfası (/isletmeler)
- `src/components/module-explorer.tsx`: işletme modülleri için sekmeli örnek ekranlar
- `src/components/reveal.tsx`: bölümler ekrana girerken çalışan animasyon (hareket azaltma tercihine uyar)

## Görsel alanları

Görseller `public/` klasörüne konup ilgili `<ImageSlot>` yerine `next/image` ile yerleştirilecek:

| Yer | Bileşen | Oran |
|---|---|---|
| Giriş bölümü ana görsel | `Hero` | 4:5 |
| Uygulama ekranları (3 adet) | `AppScreens` | 9:19 |
| İşletmeler bölümü fotoğrafı | `ForBusinesses` | 4:5 |
| İndir bölümü görseli | `DownloadCta` | 1:1 |

Mağaza bağlantıları (`StoreButtons`) ve e-posta adresleri şimdilik yer tutucudur.
