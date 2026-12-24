#!/usr/bin/env python3
"""Build the store listing assets for Hawraa (حوراء) from the JVM-rendered screenshots.

Inputs:  app/build/screenshots/*.png  (1233x2673, produced by the Robolectric screenshot tests)
Outputs: store/cafebazaar/icon-512.png
         store/cafebazaar/screenshots/NN-name.png  (1080x1920, 9:16, ready for CafeBazaar / Myket / Play)

Why compose instead of uploading the raw captures: the raw captures are 1233x2673 (≈9:19.5),
which is outside the 9:16 aspect ratio most stores accept, and they carry no caption. Each
slide here is the real, unmodified app screen placed on the app's own night canvas with a
Persian headline and subline set in Estedad (the app's Persian face) — so the store page
reads like the product.

Run:  python3 store/tools/make_store_assets.py
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[2]
RAW = ROOT / "app" / "build" / "screenshots"
OUT = ROOT / "store" / "cafebazaar"
FONT_DIR = ROOT / "tools" / "fonts"

W, H = 1080, 1920
SCREEN_W = 720          # width of the phone screenshot inside the 1080 canvas
CARD_RADIUS = 46
CARD_TOP = 252

# Brand palette, sampled from the app's own dark canvas and gold "mark" token.
BG_TOP = (18, 56, 62)
BG_MID = (12, 34, 41)
BG_BOTTOM = (8, 18, 24)
INK = (244, 247, 248)
MUTED = (176, 198, 204)
GOLD = (226, 190, 124)

SLIDES = [
    ("01-home", "home-dark-fa.png",
     "قرآن کریم؛ نفیس و حرفه‌ای",
     "صفحه‌ی خانه: خلاصه‌ی تاریخچه برای ادامه مطالعه، آیه‌ی روز و واژه‌نامه"),
    ("02-reader", "reader-dual-dark.png",
     "مصحف کامل، با چندین ترجمه‌ی همزمان",
     "خط عثمانی با اعراب و علائم دقیق و ترجمهٔ همزمان انصاریان و ملکی؛ یکپارچه و منظم"),
    ("03-recitation", "reader-live-seal-dark.png",
     "حرفه‌ای و مدیریت شده گوش کنید",
     "تلاوت آیه به آیه با ۳۱ قاری و ترجمه‌های گویا"),
    ("04-guide", "guide-symbols-fa.png",
     "علائم و نشانه‌های قرآن را بشناسید",
     "راهنمای رنگ‌ها، اعراب و علامت‌های وقف، همراه با نمونه‌های واقعی"),
    ("05-settings", "settings-dark-fa.png",
     "نرم‌افزار را به سلیقهٔ خود تنظیم کنید",
     "قلم، اندازه، رنگ حروف و اعراب، پوسته و زبان، قاری و ترجمه‌ی گویا"),
    ("06-fonts", "settings-dark-reading-box-fa.png",
     "شش قلم قرآن، هر کدام با پیش‌نمایش زنده",
     "واضح، واضح ۲، شهرزاد، نسخ، لطیف و هرمتان ویرایش شده با علائم و نشانه‌های رنگی و زیبا"),
    ("07-downloads", "downloads-voices-light-fa.png",
     "اصوات را برای قرائت آفلاین دانلود و مدیریت کنید",
     "صفحه، سوره، جزء آیه، ترجمه یا تفسیر؛ با مدیریت کامل و آیه به آیه قابل دانلود است"),
    ("08-history", "history-dark-fa.png",
     "تاریخچه‌ی قرائت و مطالعه",
     "هر بار مطالعه یا قرائت قرآن با الگوی شخصی‌سازی شده و اطلاعات دقیق ثبت می‌شه"),
    ("09-quick-move", "quick-move-modal-fa.png",
     "پیمایش سریع و روان",
     "هر جای قرآن را با نقشه و سوره و صفحه به سرعت پیدا کنید"),
    ("10-search", "search-results-dark-fa.png",
     "جستجوی هوشمند و پیشرفته",
     "کلی امکانات حرفه‌ای برای پیدا کردن هر چیزی از متن، ترجمه و … به همراه آموزش جامع"),
    ("11-stats", "stats-dark-fa.png",
     "نمودارهای ختم و مطالعه",
     "چارت‌ها و آمارهایی که بهتون کمک میکنه به صورت بصری بدونین چقدر و چطور مطالعه داشتید."),
]


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONT_DIR / name), size)


def vertical_gradient(top, mid, bottom) -> Image.Image:
    img = Image.new("RGB", (W, H))
    px = img.load()
    for y in range(H):
        t = y / (H - 1)
        if t < 0.45:
            k = t / 0.45
            c = tuple(round(top[i] + (mid[i] - top[i]) * k) for i in range(3))
        else:
            k = (t - 0.45) / 0.55
            c = tuple(round(mid[i] + (bottom[i] - mid[i]) * k) for i in range(3))
        for x in range(W):
            px[x, y] = c
    return img


def add_glow(canvas: Image.Image, cx: int, cy: int, r: int, color, alpha: int) -> None:
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color + (alpha,))
    layer = layer.filter(ImageFilter.GaussianBlur(r // 2))
    canvas.alpha_composite(layer)


def fit_text(draw, text, font_name, start_size, max_width):
    size = start_size
    while size > 18:
        f = font(font_name, size)
        box = draw.textbbox((0, 0), text, font=f, direction="rtl", language="fa")
        if box[2] - box[0] <= max_width:
            return f
        size -= 2
    return font(font_name, 18)


def rounded_mask(w: int, h: int, r: int) -> Image.Image:
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, w - 1, h - 1), radius=r, fill=255)
    return m


def compose_slide(name: str, raw_name: str, title: str, subtitle: str) -> Image.Image:
    raw_path = RAW / raw_name
    if not raw_path.exists():
        raise FileNotFoundError(f"missing raw screenshot: {raw_path}")

    bg = vertical_gradient(BG_TOP, BG_MID, BG_BOTTOM).convert("RGBA")
    add_glow(bg, 880, 160, 420, (72, 170, 160), 70)
    add_glow(bg, 180, 1500, 460, (226, 190, 124), 26)

    d = ImageDraw.Draw(bg)
    # Headline + subline, centred, RTL.
    tf = fit_text(d, title, "Estedad-Bold.ttf", 62, 960)
    d.text((W // 2, 92), title, font=tf, fill=INK, anchor="mt", direction="rtl", language="fa")
    sf = fit_text(d, subtitle, "Estedad-Regular.ttf", 32, 960)
    d.text((W // 2, 178), subtitle, font=sf, fill=MUTED, anchor="mt", direction="rtl", language="fa")

    # Gold khatam rule under the subline: hairline — diamond — hairline.
    y = 232
    d.line((W // 2 - 210, y, W // 2 - 22, y), fill=GOLD + (200,), width=2)
    d.line((W // 2 + 22, y, W // 2 + 210, y), fill=GOLD + (200,), width=2)
    d.polygon([(W // 2, y - 9), (W // 2 + 9, y), (W // 2, y + 9), (W // 2 - 9, y)], outline=GOLD, width=3)

    # The phone screenshot in a rounded card with a soft shadow.
    shot = Image.open(raw_path).convert("RGB")
    sh = round(SCREEN_W * shot.height / shot.width)
    shot = shot.resize((SCREEN_W, sh), Image.LANCZOS)
    x0 = (W - SCREEN_W) // 2
    y0 = CARD_TOP
    mask = rounded_mask(SCREEN_W, sh, CARD_RADIUS)

    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        (x0 + 6, y0 + 18, x0 + SCREEN_W - 6, y0 + sh + 18), radius=CARD_RADIUS, fill=(0, 0, 0, 170)
    )
    bg.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(28)))

    bg.paste(shot, (x0, y0), mask)
    d = ImageDraw.Draw(bg)
    d.rounded_rectangle((x0, y0, x0 + SCREEN_W - 1, y0 + sh - 1), radius=CARD_RADIUS,
                        outline=(255, 255, 255, 46), width=2)

    out = OUT / "screenshots" / f"{name}.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    rgb = bg.convert("RGB")
    # CafeBazaar rejects any screenshot larger than 1 MB. A dithered 256-colour palette
    # keeps the Persian type crisp while cutting a slide from ~1 MB to ~300 KB.
    rgb.quantize(colors=256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG).save(out, optimize=True)
    if out.stat().st_size > 1024 * 1024:
        raise SystemExit(f"error: {out.name} is over 1 MB; CafeBazaar will reject it")
    return rgb


def make_icon() -> None:
    """512x512 store icon, taken from the same adaptive-icon foreground the launcher uses."""
    fg_path = ROOT / "app" / "src" / "main" / "res" / "drawable-xxxhdpi" / "ic_launcher_foreground.png"
    fg = Image.open(fg_path).convert("RGB")
    bg = Image.new("RGB", fg.size, (12, 19, 36))
    bg.paste(fg, (0, 0))
    icon = bg.resize((512, 512), Image.LANCZOS)
    out = OUT / "icon-512.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    icon.save(out, optimize=True)


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    make_icon()
    for name, raw_name, title, subtitle in SLIDES:
        img = compose_slide(name, raw_name, title, subtitle)
        size_kb = (OUT / "screenshots" / f"{name}.png").stat().st_size // 1024
        print(f"{name}.png  {img.size[0]}x{img.size[1]}  {size_kb} KB  | {title}")
    print(f"icon-512.png  {(OUT / 'icon-512.png').stat().st_size // 1024} KB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
