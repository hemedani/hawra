# Store screenshot captions — current state (2026-12-22, v0.2.0)

Store slides are composed from real app captures by `store/tools/make_store_assets.py`
(`SLIDES` list at the top holds the headline/subline for each slide). The caption text in
that list is the single place to edit, then re-run:

```sh
python3 store/tools/make_store_assets.py     # rewrites store/cafebazaar/screenshots/*.png
```

| # | Store slide (1080×1920, uploaded) | Raw app capture (1233×2673) | Current headline | Current subline |
|---|---|---|---|---|
| 1 | `store/cafebazaar/screenshots/01-home.png` | `app/build/screenshots/home-dark-fa.png` | قرآن کریم؛ نفیس و حرفه‌ای | صفحه‌ی خانه: خلاصه‌ی تاریخچه برای ادامه مطالعه، آیه‌ی روز و واژه‌نامه |
| 2 | `store/cafebazaar/screenshots/02-reader.png` | `app/build/screenshots/reader-dual-dark.png` | مصحف کامل، با چندین ترجمه‌ی همزمان | خط عثمانی با اعراب و علائم دقیق و ترجمهٔ همزمان انصاریان و ملکی؛ یکپارچه و منظم |
| 3 | `store/cafebazaar/screenshots/03-recitation.png` | `app/build/screenshots/reader-live-seal-dark.png` | حرفه‌ای و مدیریت شده گوش کنید | تلاوت آیه به آیه با ۳۱ قاری و ترجمه‌های گویا |
| 4 | `store/cafebazaar/screenshots/04-guide.png` | `app/build/screenshots/guide-symbols-fa.png` | علائم و نشانه‌های قرآن را بشناسید | راهنمای رنگ‌ها، اعراب و علامت‌های وقف، همراه با نمونه‌های واقعی |
| 5 | `store/cafebazaar/screenshots/05-settings.png` | `app/build/screenshots/settings-dark-fa.png` | نرم‌افزار را به سلیقهٔ خود تنظیم کنید | قلم، اندازه، رنگ حروف و اعراب، پوسته و زبان، قاری و ترجمه‌ی گویا |
| 6 | `store/cafebazaar/screenshots/06-fonts.png` | `app/build/screenshots/settings-dark-reading-box-fa.png` | شش قلم قرآن، هر کدام با پیش‌نمایش زنده | واضح، واضح ۲، شهرزاد، نسخ، لطیف و هرمتان ویرایش شده با علائم و نشانه‌های رنگی و زیبا |
| 7 | `store/cafebazaar/screenshots/07-downloads.png` | `app/build/screenshots/downloads-voices-light-fa.png` | اصوات را برای قرائت آفلاین دانلود و مدیریت کنید | صفحه، سوره، جزء آیه، ترجمه یا تفسیر؛ با مدیریت کامل و آیه به آیه قابل دانلود است |
| 8 | `store/cafebazaar/screenshots/08-history.png` | `app/build/screenshots/history-dark-fa.png` | تاریخچه‌ی قرائت و مطالعه | هر بار مطالعه یا قرائت قرآن با الگوی شخصی‌سازی شده و اطلاعات دقیق ثبت می‌شه |
| 9 | `store/cafebazaar/screenshots/09-quick-move.png` | `app/build/screenshots/quick-move-modal-fa.png` | پیمایش سریع و روان | هر جای قرآن را با نقشه و سوره و صفحه به سرعت پیدا کنید |

Raw captures added for this set (tests in `app/src/test/kotlin/ir/hawraa/quran/`):

- `reader-live-seal-dark.png` — `ReaderScreenshotTest.reader_live_seal_verse_dark`: a sounding
  verse (live seal) with the floating preset window open over it.
- `settings-dark-reading-box-fa.png` — `SettingsScreenshotTest.settings_dark_reading_box_fa`:
  dark settings scrolled to the live reading box and the six-face gallery.
- `quick-move-modal-fa.png` — `QuickMoveScreenshotTest.quick_move_modal_fa`: the quick-move
  sheet as a modal over the reader (scrim + `GlassSheetSurface` + tabs + atlas).

Absolute paths (repo root = `/Users/syd/work/Hawraa/mobile/android`):

```
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/01-home.png
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/02-reader.png
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/03-recitation.png
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/04-guide.png
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/05-settings.png
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/06-fonts.png
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/07-downloads.png
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/08-history.png
/Users/syd/work/Hawraa/mobile/android/store/cafebazaar/screenshots/09-quick-move.png

/Users/syd/work/Hawraa/mobile/android/app/build/screenshots/   # raw captures (all screens)
```

Constraints for a caption: headline ≤ ~30 Persian chars at 62 px, subline ≤ ~50 at 32 px;
`fit_text()` shrinks longer lines, but two short lines read best on a phone thumbnail.
