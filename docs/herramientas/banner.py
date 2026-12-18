import sys
from PIL import Image, ImageDraw, ImageFont
font_dir, out = sys.argv[1], sys.argv[2]
W, H, S = 2064, 512, 2  # drawn at 2x, then shrunk for smooth edges
NAVY, CREAM, YELLOW, PINK, PINKD, LILAC = "#1E2A78", "#FFF4E0", "#FFC93C", "#F48BB4", "#C24F82", "#C9CCE3"
MARKS = ["#F0531C", "#E8A800", "#1BA39C", "#E0457B", "#3D5AFE", "#8E44AD", "#2E7D32"]
img = Image.new("RGB", (W*S, H*S), NAVY); d = ImageDraw.Draw(img)
def p(*v): return [x*S for x in v]
for y in range(18, H, 36):
    for x in range(18, W, 36): d.ellipse(p(x-1.6, y-1.6, x+1.6, y+1.6), fill="#2B3890")
d.rectangle(p(0, H-22, W, H), fill=PINK)
def font(name, size, weight=None):
    f = ImageFont.truetype(f"{font_dir}/{name}", size*S)
    if weight:
        try: f.set_variation_by_axes([weight])
        except Exception: pass
    return f
title = font("nunito.ttf", 150, 900)
x, y = 120, 92
d.text(p(x, y), "Otama", font=title, fill=CREAM)
d.text(p(x + d.textlength("Otama", font=title)/S + 4, y), "Tab", font=title, fill=YELLOW)
sub = font("nunito.ttf", 40, 700)
d.text(p(x+6, 290), "Tablaturas de guitarra y Guitar Pro", font=sub, fill=LILAC)
d.text(p(x+6, 342), "convertidas en tabs para Otamatone", font=sub, fill=LILAC)
# Otamatone lying down: tail curl at the left, stem, head at the right.
sy, x0, x1 = 300, 960, 1590
# Tail curl, the same curve as drawStem in Art.kt turned sideways: (along the stem, up from it) in dp.
k, top = 2.9, x0 - 30
def quad(a, b, c, n=200): return [((1-t)**2*a[0] + 2*(1-t)*t*b[0] + t*t*c[0], (1-t)**2*a[1] + 2*(1-t)*t*b[1] + t*t*c[1]) for t in (i/n for i in range(n+1))]
curl = quad((8, 0), (4, 22), (18, 30)) + quad((18, 30), (30, 35), (36, 22))[1:]
pts = [(top + a*k, sy - u*k) for a, u in curl]
for ex, ey in pts: r = 6*k; d.ellipse(p(ex-r, ey-r, ex+r, ey+r), fill=PINK)  # stamped circles: smoother than a thick line
d.rounded_rectangle(p(x0-30, sy-26, x1+40, sy+26), radius=26*S, fill=PINK, outline=PINKD, width=4*S)
d.rounded_rectangle(p(x0-8, sy-7, x1, sy+7), radius=7*S, fill="#151515")
num = font("nunito.ttf", 34, 900)
for i, c in enumerate(MARKS):
    mx = x0 + 30 + i*(x1-x0-60)/6; r = 40 if i == 4 else 30
    d.ellipse(p(mx-r, sy-r, mx+r, sy+r), fill=c if i == 4 else "white", outline=c, width=(0 if i == 4 else 9)*S)
    d.text(p(mx, sy+1), str(i+1), font=font("nunito.ttf", 44 if i == 4 else 34, 900), fill="white" if i == 4 else NAVY, anchor="mm")
hx, hy = 1720, 300
d.ellipse(p(hx-140, hy-125, hx+140, hy+125), fill=PINKD)
d.ellipse(p(hx-136, hy-128, hx+136, hy+116), fill=PINK)
d.ellipse(p(hx-95, hy-105, hx-15, hy-65), fill="#F8B6CF")
for ex in (hx-48, hx+48): d.ellipse(p(ex-12, hy-22, ex+12, hy+2), fill="#151515")
d.chord(p(hx-75, hy-20, hx+75, hy+92), 0, 180, fill="#3A1222")
d.ellipse(p(hx-36, hy+52, hx+36, hy+80), fill="#E0457B")
for k in range(3):  # sound waves
    r = 175 + k*38
    d.arc(p(hx-r, hy-r, hx+r, hy+r), -35, 35, fill=YELLOW, width=9*S)
img.resize((W, H), Image.LANCZOS).save(out)
