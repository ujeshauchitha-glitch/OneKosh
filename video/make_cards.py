"""Draws the title cards, caption backgrounds and phone frame for the OneKosh demo video (1920x1080)."""
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "cards")
os.makedirs(OUT, exist_ok=True)
W, H = 1920, 1080
SERIF = os.path.join(HERE, "..", "android", "app", "src", "main", "res", "font", "tiro_devanagari.ttf")
SANS = "C:/Windows/Fonts/segoeui.ttf"
SANS_SB = "C:/Windows/Fonts/seguisb.ttf"
SANS_B = "C:/Windows/Fonts/segoeuib.ttf"
INDIC = "C:/Windows/Fonts/Nirmala.ttc"
CREAM, GOLD, INK, PAPER = (255, 248, 234), (226, 164, 58), (42, 33, 28), (251, 234, 203)
F = lambda path, size: ImageFont.truetype(path, size)

# phone frame geometry (shared with the ffmpeg script)
PH_W, PH_H = 468, 1040            # screen 720x1600 scaled into this box
PH_X, PH_Y = 1300, 20             # top-left of the screen area
BEZEL = 16


def kolam(img, color, alpha=34, step=46):
    """A faint kolam dot grid with tiny loops, so plain colour never looks flat."""
    lay = Image.new("RGBA", img.size, (0, 0, 0, 0)); d = ImageDraw.Draw(lay)
    for y in range(step // 2, img.size[1], step):
        for x in range(step // 2 + (step // 2 if (y // step) % 2 else 0), img.size[0], step):
            d.ellipse((x - 2, y - 2, x + 2, y + 2), fill=color + (alpha,))
    return Image.alpha_composite(img, lay)


def frame(d, color=GOLD, inset=26):
    d.rectangle((inset, inset, W - inset, H - inset), outline=color, width=2)
    d.rectangle((inset + 8, inset + 8, W - inset - 8, H - inset - 8), outline=color + (110,), width=1)


def wrap(text, font, width, d):
    words, lines, cur = text.split(), [], ""
    for w in words:
        t = (cur + " " + w).strip()
        if d.textlength(t, font=font) <= width: cur = t
        else: lines.append(cur); cur = w
    if cur: lines.append(cur)
    return lines


def scene(name, num, title, lines, bg, accent=GOLD):
    """Caption background for a feature scene: colour field, number, title, lines, empty phone area on the right."""
    img = Image.new("RGBA", (W, H), bg + (255,))
    # soft vertical light on the left for depth
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0)); g = ImageDraw.Draw(glow)
    g.ellipse((-500, -300, 1100, 1300), fill=(255, 255, 255, 22)); glow = glow.filter(ImageFilter.GaussianBlur(120))
    img = Image.alpha_composite(img, glow)
    img = kolam(img, CREAM)
    d = ImageDraw.Draw(img)
    frame(d)
    x = 150
    d.text((x, 250), f"{num:02d}", font=F(SANS_SB, 34), fill=accent)
    d.line((x + 62, 270, x + 160, 270), fill=accent, width=2)
    tf = F(SERIF, 80)
    y = 320
    for ln in wrap(title, tf, 1000, d):
        d.text((x, y), ln, font=tf, fill=CREAM); y += 96
    y += 26
    bf = F(SANS, 38)
    for para in lines:
        for ln in wrap(para, bf, 980, d):
            d.text((x, y), ln, font=bf, fill=CREAM + (235,)); y += 54
        y += 18
    # shadow under the phone
    sh = Image.new("RGBA", (W, H), (0, 0, 0, 0)); s = ImageDraw.Draw(sh)
    s.rounded_rectangle((PH_X - BEZEL + 14, PH_Y - BEZEL + 24, PH_X + PH_W + BEZEL + 14, PH_Y + PH_H + BEZEL + 24), radius=70, fill=(0, 0, 0, 110))
    sh = sh.filter(ImageFilter.GaussianBlur(22))
    img = Image.alpha_composite(img, sh)
    img.convert("RGB").save(os.path.join(OUT, f"{name}.png"))


def phone_frame():
    """Bezel drawn over the video: everything transparent except the bezel, with rounded screen corners."""
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(img)
    outer = (PH_X - BEZEL, PH_Y - BEZEL, PH_X + PH_W + BEZEL, PH_Y + PH_H + BEZEL)
    d.rounded_rectangle(outer, radius=64, fill=(24, 20, 18, 255))
    d.rounded_rectangle((outer[0] + 3, outer[1] + 3, outer[2] - 3, outer[3] - 3), radius=61, outline=(90, 80, 72, 255), width=2)
    hole = Image.new("L", (W, H), 0); ImageDraw.Draw(hole).rounded_rectangle((PH_X, PH_Y, PH_X + PH_W, PH_Y + PH_H), radius=48, fill=255)
    a = img.getchannel("A"); a.paste(0, (0, 0), hole); img.putalpha(a)
    img.save(os.path.join(OUT, "phone_frame.png"))


def intro():
    img = Image.new("RGBA", (W, H), PAPER + (255,))
    img = kolam(img, (168, 123, 45), alpha=40)
    hero = Image.open(os.path.join(HERE, "..", "android", "app", "src", "main", "res", "drawable-nodpi", "hero_home.webp")).convert("RGBA")
    hh = 980; hw = int(hero.width * hh / hero.height)
    hero = hero.resize((hw, hh), Image.LANCZOS)
    mask = Image.new("L", (hw, hh), 0); ImageDraw.Draw(mask).rounded_rectangle((0, 0, hw - 1, hh - 1), radius=28, fill=255)
    img.paste(hero, (W - hw - 70, 50), mask)
    d = ImageDraw.Draw(img); frame(d, color=(180, 69, 58))
    x = 130
    d.text((x, 250), "OneKosh", font=F(SERIF, 150), fill=(142, 42, 43))
    d.text((x + 6, 430), "एक कोष", font=F(SERIF, 64), fill=(168, 123, 45))
    tag = "Buy  ·  Track  ·  Repair"; tf = F(SERIF, 46); tw = d.textlength(tag, font=tf)
    def diamond(cx, cy, r=9): d.polygon([(cx, cy - r), (cx + r, cy), (cx, cy + r), (cx - r, cy)], fill=(201, 132, 46))
    diamond(x + 14, 553); d.text((x + 40, 530), tag, font=tf, fill=(142, 42, 43)); diamond(x + 40 + tw + 26, 553)
    bf = F(SANS, 36); y = 630
    for ln in wrap("Your home's purchases, warranties, payments and coupons, kept in order in your language.", bf, 880, d):
        d.text((x + 6, y), ln, font=bf, fill=INK); y += 50
    d.text((x + 6, 900), "BharatGen Embeddathon 2026  ·  Powered by Param 2 Embedding", font=F(SANS_SB, 28), fill=(107, 94, 82))
    img.convert("RGB").save(os.path.join(OUT, "intro.png"))


def problem():
    img = Image.new("RGBA", (W, H), PAPER + (255,)); img = kolam(img, (168, 123, 45), alpha=40)
    d = ImageDraw.Draw(img); frame(d, color=(180, 69, 58))
    d.text((W // 2, 300), "Every purchase leaves a message.", font=F(SERIF, 92), fill=(142, 42, 43), anchor="mm")
    d.text((W // 2, 410), "Nobody keeps track of them.", font=F(SERIF, 64), fill=INK, anchor="mm")
    chips = ["Bank SMS", "UPI alerts", "Order emails", "Bills", "Coupons"]
    cf = F(SANS_SB, 34); widths = [d.textlength(c, font=cf) + 70 for c in chips]; x = (W - sum(widths) - 24 * (len(chips) - 1)) / 2
    for c, w in zip(chips, widths):
        d.rounded_rectangle((x, 520, x + w, 590), radius=35, fill=(255, 248, 234), outline=(180, 69, 58), width=3)
        d.text((x + w / 2, 555), c, font=cf, fill=(142, 42, 43), anchor="mm"); x += w + 24
    d.text((W // 2, 690), "In Hindi, Tamil, Marathi, Gujarati, Bengali, English and more", font=F(SANS, 40), fill=(107, 94, 82), anchor="mm")
    d.text((W // 2, 810), "Warranties expire.  Free trials renew.  Coupons go to waste.", font=F(SANS, 40), fill=INK, anchor="mm")
    img.convert("RGB").save(os.path.join(OUT, "problem.png"))


def results():
    img = Image.new("RGBA", (W, H), (36, 56, 107, 255)); img = kolam(img, CREAM)
    d = ImageDraw.Draw(img); frame(d)
    d.text((W // 2, 190), "How well it works", font=F(SERIF, 84), fill=CREAM, anchor="mm")
    d.text((W // 2, 270), "63 search questions written before tuning, in 9 Indian languages and Hinglish", font=F(SANS, 32), fill=CREAM + (220,), anchor="mm")
    cols = [("100%", "right answer first", "keyword search: 11%"), ("100%", "question and answer in\ndifferent languages", "keyword search: 5%"), ("97–100%", "fixes, rules, categories\nand automations", "measured on test sets")]
    for i, (big, lab, sub) in enumerate(cols):
        cx = 360 + i * 600
        d.rounded_rectangle((cx - 250, 360, cx + 250, 820), radius=36, fill=(255, 248, 234, 255))
        d.text((cx, 500), big, font=F(SERIF, 120 if len(big) < 6 else 92), fill=(142, 42, 43), anchor="mm")
        d.multiline_text((cx, 640), lab, font=F(SANS_SB, 34), fill=INK, anchor="mm", align="center", spacing=8)
        d.text((cx, 760), sub, font=F(SANS, 28), fill=(107, 94, 82), anchor="mm")
    d.text((W // 2, 920), "Synthetic demo data for one fictional family. Full tables in EVALUATION.md.", font=F(SANS, 28), fill=CREAM + (200,), anchor="mm")
    img.convert("RGB").save(os.path.join(OUT, "results.png"))


def outro():
    img = Image.new("RGBA", (W, H), (110, 8, 6, 255)); img = kolam(img, CREAM)
    d = ImageDraw.Draw(img); frame(d)
    icon = Image.open(os.path.join(HERE, "..", "docs", "icon-512.png")).convert("RGBA").resize((300, 300), Image.LANCZOS)
    img.alpha_composite(icon, ((W - 300) // 2, 150))
    d = ImageDraw.Draw(img)
    d.text((W // 2, 560), "OneKosh", font=F(SERIF, 120), fill=CREAM, anchor="mm")
    d.text((W // 2, 670), "Param 2 Embedding is the only AI inside.", font=F(SANS_SB, 44), fill=GOLD, anchor="mm")
    d.text((W // 2, 750), "No LLM  ·  No OCR  ·  Works offline  ·  Your data stays on your phone", font=F(SANS, 34), fill=CREAM + (225,), anchor="mm")
    d.text((W // 2, 880), "You live your life. OneKosh keeps it in order.", font=F(SERIF, 46), fill=CREAM, anchor="mm")
    img.convert("RGB").save(os.path.join(OUT, "outro.png"))


SCENES = [
    ("s1_home", 1, "You never add anything", ["OneKosh reads bank SMS, payment alerts and order emails.", "It finds your things, payments and coupons by itself."], (126, 24, 14)),
    ("s2_review", 2, "One tap when it isn't sure", ["A bank SMS says where you paid, not what you bought.", "OneKosh asks once. You tap the answer."], (36, 56, 107)),
    ("s3_search", 3, "Ask in any language", ["A Tamil question finds next month's bills.", "A Hinglish question finds the laptop warranty.", "Matched by meaning, with Param 2."], (47, 93, 80)),
    ("s4_claim", 4, "Claim a warranty in one place", ["See if it's covered and how many days are left.", "Tap the problem. The claim pack writes itself.", "Share it, or show it at the shop counter."], (142, 42, 43)),
    ("s5_repair", 5, "Fix a problem", ["Say it your way: \u201cac kaam nahi kar raha\u201d.", "Get the right fix from the manual, and the right service centre."], (150, 98, 30)),
    ("s6_pay", 6, "Payments, EMIs and coupons", ["Every monthly payment, found and totalled.", "The real cost of a \u201cno-cost\u201d EMI.", "Coupons and gift cards, before they expire."], (36, 56, 107)),
    ("s7_dates", 7, "Reminders that fire on time", ["Move the date and watch them change:", "return windows, free trials, failed autopays."], (47, 93, 80)),
    ("s8_lang", 8, "Your language. Your privacy.", ["Choose the language you see on screen.", "Fingerprint or PIN lock, and your data encrypted on the phone.", "Only masked text ever reaches Param 2."], (126, 24, 14)),
]

if __name__ == "__main__":
    intro(); problem(); results(); outro(); phone_frame()
    for s in SCENES: scene(*s)
    print(sorted(os.listdir(OUT)))
