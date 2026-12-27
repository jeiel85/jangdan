"""Turns the drawn pictures in art/new/ into the game's pictures in assets/gfx/.

python tools/art.py [--sheet preview.jpg] [--stand-in]
Puppets are drawn on flat magenta: that is taken away, also behind the punched holes, with its tint in the soft edges. A sheet holds six things in 3 columns and 2 rows; each is cut to itself.
--stand-in: plain shapes take the place of drawings that do not exist yet, to try the game out (never for a release: bundleRelease stops at the mark it leaves, assets/gfx/stand-in.txt).
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy.ndimage import binary_dilation, gaussian_filter, label
ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art/new"; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); made = []; missing = []

def clear(name):
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32); ground = np.median(rgb[:6].reshape(-1, 3), axis=0)
    # How magenta a place is: red and blue both well over green.
    pink = np.clip((np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]) / max(1.0, min(ground[0], ground[2]) - ground[1]), 0, 1); a = 1 - np.clip((pink - .3) / .5, 0, 1)
    out = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .08), 0, 255)
    edge = binary_dilation(a < .98, iterations=2); spill = np.maximum(0, np.minimum(out[..., 0], out[..., 2]) - out[..., 1]) * edge; out[..., 0] -= spill * .8; out[..., 2] -= spill
    a[a < .05] = 0; return np.dstack([out, a * 255]).astype(np.uint8)
def save(im, name): im.save(OUT / f"{name}.png", optimize=True); made.append((name, im.size, (OUT / f"{name}.png").stat().st_size // 1024))
def cells(sheet):
    px = clear(sheet); h, w = px.shape[:2]; solid = px[..., 3] > 40; marks, n = label(solid); sizes = np.bincount(marks.ravel()); ys, xs = np.indices(solid.shape); cut = []
    middle = {k: (xs[marks == k].mean(), ys[marks == k].mean()) for k in range(1, n + 1) if sizes[k] > 60}
    for k in range(6):
        mine = [m for m, (x, y) in middle.items() if int(x * 3 / w) == k % 3 and int(y * 2 / h) == k // 3]; keep = np.isin(marks, mine); q = px.copy(); q[~keep] = 0; yy, xx = np.where(keep)
        cut.append(Image.fromarray(q, "RGBA").crop((int(xx.min()) - 1, int(yy.min()) - 1, int(xx.max()) + 2, int(yy.max()) + 2)))
    return cut
def smaller(c, size): f = size / max(c.size); return c.resize((max(1, round(c.width * f)), max(1, round(c.height * f))), Image.LANCZOS)
def six(sheet, names, size):
    """The six things of a sheet, each to its longest side."""
    for c, name in zip(cells(sheet), names): save(smaller(c, size), name)
def several(sheet, names, size):
    """One thing, or two side by side."""
    q = clear(sheet); w = q.shape[1] // len(names)
    for k, name in enumerate(names): c = q[:, k * w:(k + 1) * w]; yy, xx = np.where(c[..., 3] > 40); save(smaller(Image.fromarray(c[yy.min():yy.max() + 1, xx.min():xx.max() + 1], "RGBA"), size), name)

RED, GREEN, BLUE, AMBER, DARK, PAPER = (194, 50, 31), (46, 122, 78), (36, 86, 140), (232, 162, 30), (27, 18, 16), (244, 226, 190)
def stand(name, w, h, kind, col, word=""):
    """A stand-in: the shape in plain dyes with a dark rim, cut twice as large and made small."""
    im = Image.new("RGBA", (w * 2, h * 2), (0, 0, 0, 0)); d = ImageDraw.Draw(im); W, H = w * 2, h * 2; o = dict(outline=DARK, width=12)
    def oval(x0, y0, x1, y1, c, **k): d.ellipse((x0 * W, y0 * H, x1 * W, y1 * H), fill=c, **(k or o))
    def limb(x0, y0, x1, y1, c, wide=.12): d.line((x0 * W, y0 * H, x1 * W, y1 * H), fill=DARK, width=int(wide * W) + 20); d.line((x0 * W, y0 * H, x1 * W, y1 * H), fill=c, width=int(wide * W))
    def dots(x0, y0, x1, y1, n): [d.ellipse(((x0 + (x1 - x0) * k / (n - 1)) * W - 5, (y0 + (y1 - y0) * k / (n - 1)) * H - 5, (x0 + (x1 - x0) * k / (n - 1)) * W + 5, (y0 + (y1 - y0) * k / (n - 1)) * H + 5), fill=(0, 0, 0, 0)) for k in range(n)]
    if kind == "tiger":
        pose = int(word); up = {0: (.24, .22), 1: (.60, .22), 2: (.22, .60), 3: (.60, .60), 4: (.06, .06), 5: (.86, .86)}[pose]
        limb(.40, .80, .34, .97, BLUE, .09); limb(.60, .80, .66, .97, BLUE, .09); d.polygon([(x * W, y * H) for x, y in ((.36, .42), (.64, .42), (.70, .86), (.30, .86))], fill=RED, outline=DARK, width=12); d.line((.36 * W, .46 * H, .68 * W, .80 * H), fill=AMBER, width=int(.05 * W))
        d.polygon([(x * W, y * H) for x, y in ((.18, .52), (.46, .61), (.54, .61), (.82, .52), (.82, .74), (.54, .65), (.46, .65), (.18, .74))], fill=RED, outline=DARK, width=12); [oval(x, .51, x + .07, .75, PAPER) for x in (.145, .785)]
        oval(.30, .14, .70, .48, AMBER); [d.polygon([(x * W, .20 * H), ((x + s * .06) * W, .16 * H), ((x + s * .02) * W, .27 * H)], fill=DARK) for x, s in ((.36, 1), (.64, -1))]; [oval(x, .10, x + .09, .20, AMBER) for x in (.29, .62)]
        [d.line(((.5 + s * x) * W, y * H, (.5 + s * (x + .06)) * W, (y - .02) * H), fill=DARK, width=14) for s in (-1, 1) for x, y in ((.12, .34), (.13, .39))]; [oval(x, .26, x + .05, .30, PAPER, outline=DARK, width=16) for x in (.41, .54)]; oval(.465, .32, .535, .35, DARK); d.chord((.40 * W, .33 * H, .60 * W, .45 * H), 0, 180, fill=(90, 20, 20), outline=DARK, width=10); d.rectangle((.34 * W, .11 * H, .66 * W, .15 * H), fill=DARK); d.rectangle((.42 * W, .04 * H, .58 * W, .13 * H), fill=DARK)
        for s, y in ((-1, up[0]), (1, up[1])): limb(.5 + s * .13, .48, .5 + s * .30, y + .06, AMBER, .08); d.line(((.5 + s * .30) * W, (y + .06) * H, (.5 + s * (.40 if y < .5 else .42)) * W, (y - .04) * H), fill=(120, 70, 36), width=16)
    elif kind == "goblin":
        limb(.42, .70, .30, .95, col); limb(.58, .70, .72, .90, col); oval(.24, .30, .78, .80, col); dots(.34, .62, .70, .62, 7); oval(.34, .05, .82, .48, col); [d.polygon([(x * W, .12 * H), ((x + .05) * W, -.02 * H), ((x + .10) * W, .10 * H)], fill=PAPER, outline=DARK) for x in ((.5,) if word != "2" else (.42, .62))]
        oval(.60, .16, .72, .28, PAPER); oval(.66, .19, .71, .25, DARK); d.chord((.52 * W, .24 * H, .80 * W, .44 * H), 0, 180, fill=PAPER, outline=DARK, width=8); limb(.70, .50, .88, .40, col, .09)
        if word == "gold": oval(.56, .44, .92, .80, AMBER); d.line((.60 * W, .54 * H, .88 * W, .54 * H), fill=RED, width=14)
        elif word == "hop": [limb(.34, .72, x, y, col, .07) for x, y in ((.08, .52), (.30, .95))]
        else: d.line((.88 * W, .44 * H, .96 * W, .14 * H), fill=(110, 66, 34), width=int(.09 * W))
    elif kind == "fat":
        limb(.35, .78, .30, .95, col); limb(.65, .78, .70, .95, col); limb(.24, .46, .04, .30, col); limb(.76, .46, .96, .30, col); oval(.14, .28, .86, .88, col); dots(.26, .68, .74, .68, 11); oval(.28, .04, .72, .44, col); [d.polygon([(x * W, .10 * H), ((x + s * .06) * W, -.02 * H), ((x + s * .10) * W, .12 * H)], fill=PAPER, outline=DARK) for x, s in ((.38, -1), (.62, 1))]; [oval(x, .15, x + .10, .25, PAPER) for x in (.36, .54)]; [oval(x, .18, x + .04, .23, DARK) for x in (.40, .57)]; d.chord((.36 * W, .20 * H, .64 * W, .40 * H), 0, 180, fill=PAPER, outline=DARK, width=8)
    elif kind == "cat": limb(.22, .52, .12, .12, DARK, .07); [limb(x, .66, x + .02, .94, c, .07) for x, c in ((.28, PAPER), (.42, DARK), (.58, PAPER), (.70, DARK))]; oval(.18, .38, .78, .74, PAPER); oval(.24, .38, .46, .62, DARK); oval(.60, .16, .96, .54, PAPER); [d.polygon([(x * W, .24 * H), ((x + .04) * W, .08 * H), ((x + .12) * W, .20 * H)], fill=DARK) for x in (.62, .80)]; oval(.80, .28, .86, .36, DARK); limb(.62, .56, .80, .56, RED, .04)
    elif kind == "toad": oval(.04, .30, .96, .98, GREEN); [oval(x, .08, x + .24, .40, GREEN) for x in (.14, .62)]; [oval(x, .14, x + .12, .30, PAPER) for x in (.20, .68)]; oval(.20, .48, .80, .94, AMBER); d.arc((.20 * W, .20 * H, .80 * W, .50 * H), 10, 170, fill=DARK, width=14); dots(.28, .70, .72, .70, 9)
    elif kind == "cloud": [oval(x, y, x + s, y + s * 1.6, col) for x, y, s in ((.02, .34, .26), (.72, .34, .26), (.24, .10, .30), (.48, .08, .32))]; d.rounded_rectangle((.08 * W, .44 * H, .92 * W, .84 * H), 60, fill=col); dots(.16, .66, .84, .66, 13)
    elif kind == "lantern": oval(.16, .12, .84, .78, RED); d.rectangle((.36 * W, .04 * H, .64 * W, .14 * H), fill=DARK); d.rectangle((.36 * W, .76 * H, .64 * W, .84 * H), fill=DARK); limb(.5, .84, .5, .98, RED, .06); [d.arc((x * W, .12 * H, (1 - x) * W, .78 * H), 0, 360, fill=DARK, width=6) for x in (.30, .42)]
    elif kind == "chief":
        hi = word == "1"; limb(.40, .80, .36, .98, BLUE, .12); limb(.60, .80, .64, .98, BLUE, .12); oval(.18, .06, .82, .56, DARK); d.polygon([(x * W, y * H) for x, y in ((.24, .42), (.76, .42), (.86, .88), (.14, .88))], fill=BLUE, outline=DARK, width=12); [dots(.24, y, .76, y, 15) for y in (.58, .68, .78)]; oval(.28, .12, .72, .50, RED); [d.polygon([(x * W, .16 * H), ((x + .03) * W, -.01 * H), ((x + .08) * W, .14 * H)], fill=PAPER, outline=DARK) for x in (.32, .46, .60)]; [oval(x, .22, x + .09, .29, PAPER) for x in (.37, .54)]; [oval(x, .24, x + .035, .28, DARK) for x in (.40, .57)]; d.chord((.36 * W, .24 * H, .64 * W, (.50 if hi else .44) * H), 0, 180, fill=(70, 14, 14), outline=DARK, width=10)
        for s in (-1, 1): limb(.5 + s * .24, .48, .5 + s * (.10 if hi else .36), .06 if hi else .60, RED, .10)
        d.line((.5 * W, .10 * H, .92 * W, .02 * H) if hi else (.86 * W, .60 * H, .92 * W, .16 * H), fill=(110, 66, 34), width=int(.13 * W))
    elif kind == "man":
        limb(.42, .66, .32, .95, PAPER, .11); limb(.58, .66, .70, .88, PAPER, .11); d.polygon([(x * W, y * H) for x, y in ((.36, .34), (.64, .34), (.70, .72), (.30, .72))], fill=PAPER, outline=DARK, width=10); d.line((.36 * W, .38 * H, .66 * W, .68 * H), fill=col, width=int(.09 * W)); oval(.36, .12, .64, .38, (222, 176, 130)); d.pieslice((.28 * W, .0, .72 * W, .30 * H), 180, 360, fill=col, outline=DARK, width=10); limb(.36, .42, .14, .30, PAPER, .09); limb(.64, .42, .84, .52, PAPER, .09); oval(.70, .42, 1.0, .66, AMBER)
    elif kind == "drum": d.polygon([(x * W, y * H) for x, y in ((.08, .04), (.44, .38), (.56, .38), (.92, .04), (.92, .96), (.56, .62), (.44, .62), (.08, .96))], fill=col, outline=DARK, width=12); [oval(x, .02, x + .14, .98, PAPER) for x in (.01, .85)]
    else: oval(.06, .06, .94, .94, col); dots(.22, .5, .78, .5, 8)
    im = im.resize((w, h), Image.LANCZOS); save(im, name)
def have(n): e = (ART / f"{n}.png").exists(); (None if e else missing.append(n)); return e

# A sheet: its name, what is on it, how long the longest side of each is to be.
SHEETS = [("tiger", [f"tiger{k}" for k in range(6)], 760), ("goblins1", ["imp0", "imp1", "imp2", "imp3", "gold", "hop"], 300), ("goblins2", ["fat0", "fat1", "cat", "toad", "cloud", "lantern"], 380), ("chief", ["chief0", "chief1"], 760), ("band1", [f"man{k}" for k in range(6)], 330), ("band2", [f"man{k}" for k in range(6, 12)], 330), ("things", ["gear0", "gear1", "gear2", "gear3", "gear4", "coin"], 260), ("drums", [f"drum{k}" for k in range(6)], 380)]
for sheet, names, size in SHEETS:
    if have(sheet):
        if len(names) == 6: six(sheet, names, size)
        else: several(sheet, names, size)
if have("key-a"): save(Image.open(ART / "key-a.png").convert("RGB"), "title")
for k in range(4):
    if have(f"scene{k}"): save(Image.open(ART / f"scene{k}.png").convert("RGB").resize((853, 1280), Image.LANCZOS), f"scene{k}")
mark = OUT / "stand-in.txt"; mark.unlink(missing_ok=True)
if missing: print("not drawn yet:", ", ".join(missing))
if missing and "--stand-in" in sys.argv:
    def scene(name, glow, edge, k):
        w, h = 576, 864; y, x = np.mgrid[0:h, 0:w].astype(float); g = np.exp(-(((x / w - .5) / .46) ** 2 + ((y / h - .62) / .42) ** 2)); q = np.array(edge) * (1 - g[..., None]) + np.array(glow) * g[..., None]; r = np.random.default_rng(k); q += gaussian_filter(r.standard_normal((h, w)), (.7, 5))[..., None] * 9 + gaussian_filter(r.standard_normal((h, w)), (5, .7))[..., None] * 9
        for n in range(3): line = h * (.60 + .10 * n) + (np.abs((x / w * (3 + n) + n * .37 + k * .2) % 1 - .5) - .25) * h * .16 * (1 if k != 3 else -.6); q = np.where((y > line)[..., None], q * (.93 - .05 * n), q)
        m = ((x / w - .74) ** 2 + ((y / h - .20) * h / w) ** 2 < .10 ** 2)[..., None]; q = np.where(m & (k != 1), q * .5 + np.array((255, 240, 200)) * .5, q); Image.fromarray(q.clip(0, 255).astype(np.uint8), "RGB").save(OUT / f"{name}.png")
    for k, (glow, edge) in enumerate((((255, 212, 130), (150, 84, 36)), ((255, 196, 108), (160, 64, 30)), ((236, 226, 150), (54, 92, 84)), ((255, 190, 104), (122, 26, 26)))):
        if f"scene{k}" in missing: scene(f"scene{k}", glow, edge, k)
    if "key-a" in missing: scene("title", (255, 208, 124), (92, 38, 22), 0)
    COL = (RED, GREEN, BLUE, AMBER)
    def shape(n):
        k = int(n[-1]) if n[-1].isdigit() else 0
        if n[:5] == "tiger": return (620, 760, "tiger", AMBER, str(k))
        if n[:3] == "imp": return (240, 280, "goblin", (GREEN, RED, BLUE, AMBER)[k], str(k + 1))
        if n in ("gold", "hop"): return (240, 280, "goblin", GREEN if n == "gold" else RED, n)
        if n[:3] == "fat": return (380, 360, "fat", (RED, BLUE)[k])
        if n[:5] == "chief": return (640, 760, "chief", RED, str(k))
        if n[:3] == "man": return (230, 330, "man", COL[int(n[3:]) % 4])
        if n[:4] == "drum": return (380, 210, "drum", ((150, 90, 50), (214, 170, 110), (210, 220, 224), AMBER, (110, 120, 60), (40, 32, 34))[k])
        return dict(cat=(320, 270, "cat", PAPER), toad=(360, 320, "toad", GREEN), cloud=(380, 170, "cloud", (120, 70, 44)), lantern=(230, 330, "lantern", RED), coin=(200, 200, "coin", AMBER)).get(n) or (240, 240, "icon", COL[k % 4])
    for sheet, names, size in SHEETS:
        if sheet in missing:
            for n in names: stand(n, *shape(n))
    mark.write_text("Some pictures are stand-ins: " + ", ".join(missing) + "\n", newline="\n")
if missing and "--stand-in" not in sys.argv: mark.write_text("Not drawn yet: " + ", ".join(missing) + "\n", newline="\n"); print("NOT DRAWN YET: " + ", ".join(missing))
print("\n".join(f"{n} {s} {k} KB" for n, s, k in made if "--stand-in" not in sys.argv))
if "--sheet" in sys.argv:
    W = 1600; board = Image.new("RGB", (W, 2400), (120, 120, 110)); x = y = row = 0
    for n in dict.fromkeys(m[0] for m in made):
        im = Image.open(OUT / f"{n}.png").convert("RGBA"); im.thumbnail((190, 190))
        if x + im.width > W: x = 0; y += row; row = 0
        board.paste(im, (x, y), im); x += im.width + 8; row = max(row, im.height + 8)
    board.crop((0, 0, W, y + row)).save(sys.argv[sys.argv.index("--sheet") + 1], quality=88)
