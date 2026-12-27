"""Cuts everything that is not a puppet: the leather plates behind words and buttons (nearly white, dyed in the game; the light shines through their punched holes), the sheets of lit paper, the name of the game, the paper of the screen and the dark around the lamp.

python tools/cut.py [plates|logo|screen]
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import distance_transform_edt, gaussian_filter, map_coordinates
ROOT = Path(__file__).resolve().parent.parent; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); rng = np.random.default_rng(21)

def noise(h, w, s): a = gaussian_filter(rng.standard_normal((h, w)), s, mode="wrap"); return a / a.std()
def fibre(h, w): """The fibres of paper: short threads lying every way."""; return np.maximum(np.clip(noise(h, w, (.7, 5)) - 1.7, 0, 2), np.clip(noise(h, w, (5, .7)) - 1.7, 0, 2)) + np.clip(noise(h, w, 2.4) - 1.9, 0, 2) * .7
def save(rgb, a, name): rgb = np.repeat(rgb[..., None], 3, 2) if rgb.ndim == 2 else rgb; Image.fromarray(np.dstack([rgb.clip(0, 255), np.clip(a, 0, 1) * 255]).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True); print(name, (OUT / f"{name}.png").stat().st_size // 1024, "KB")
def outline(w, h, r, notch=0, pad=8, wobble=1.5):
    """A piece cut with a knife: corners cut in (as on old trays), edges not quite straight. How far inside each point is."""
    k = 2; im = Image.new("L", (w * k, h * k), 0); d = ImageDraw.Draw(im); d.rounded_rectangle((pad * k, pad * k, (w - pad) * k - 1, (h - pad) * k - 1), r * k, fill=255)
    if notch: [d.ellipse(((x - notch) * k, (y - notch) * k, (x + notch) * k, (y + notch) * k), fill=0) for x in (pad, w - pad) for y in (pad, h - pad)]
    a = np.asarray(im.resize((w, h), Image.LANCZOS)) / 255; y, x = np.mgrid[0:h, 0:w].astype(float); a = map_coordinates(a, [y + noise(h, w, 30) * wobble, x + noise(h, w, 30) * wobble], order=1); return a, distance_transform_edt(a > .5)
def holes(d, inset, gap, r, w, h):
    """A row of small punched holes, so far from the edge. Follows the outline."""
    band = np.abs(d - inset) < .8; pts = np.argwhere(band); mask = np.zeros((h, w))
    if len(pts) == 0: return mask
    c = np.array([h / 2, w / 2]); order = np.argsort(np.arctan2((pts[:, 0] - c[0]) / h, (pts[:, 1] - c[1]) / w)); pts = pts[order]; last = None; y, x = np.mgrid[0:h, 0:w]; got = []
    for p in pts:
        if all((p[0] - q[0]) ** 2 + (p[1] - q[1]) ** 2 > gap ** 2 * .92 for q in got[-6:] + got[:3]): got.append(p)
    for p in got: y0, y1, x0, x1 = max(0, p[0] - 8), p[0] + 9, max(0, p[1] - 8), p[1] + 9; yy, xx = y[y0:y1, x0:x1], x[y0:y1, x0:x1]; mask[y0:y1, x0:x1] = np.maximum(mask[y0:y1, x0:x1], np.clip(r + .5 - np.hypot(yy - p[0], xx - p[1]), 0, 1))
    return mask
def leather(name, w, h, r, notch, inset, gap, hole, dark=.52):
    """Dyed leather with a dark rim and a row of holes that the lamp shines through."""
    a, d = outline(w, h, r, notch); y, x = np.mgrid[0:h, 0:w].astype(float); tone = 226 + noise(h, w, 40) * 7 + noise(h, w, 3) * 3 + noise(h, w, .8) * 2.4 + 16 * np.exp(-(((x / w - .5) / .42) ** 2 + ((y / h - .5) / .6) ** 2)); rim = np.exp(-(d / 5.0) ** 2) * dark; tone *= 1 - rim; lit = holes(d, inset, gap, hole, w, h); rgb = np.repeat(tone[..., None], 3, 2); warm = np.array([255, 244, 214.]); rgb = rgb * (1 - lit[..., None]) + warm * lit[..., None]; save(rgb, np.clip(a * 1.5 - .25, 0, 1), name)
def paper(name, w, h, r, notch):
    """A sheet of lit paper held in a dark leather frame with a cut pattern."""
    a, d = outline(w, h, r, notch); y, x = np.mgrid[0:h, 0:w].astype(float); glow = np.exp(-(((x / w - .5) / .62) ** 2 + ((y / h - .5) / .66) ** 2)); base = np.array([236, 190, 118.]) + glow[..., None] * np.array([18, 44, 74.]) + noise(h, w, 50)[..., None] * 3; base += fibre(h, w)[..., None] * np.array([-22, -26, -30.]); frame = np.clip((15 - d) * 1.2, 0, 1); hole = holes(d, 7.5, 17, 2.3, w, h); frame = frame * (1 - hole); line = np.exp(-((d - 20) / 1.1) ** 2) * .55; k = np.maximum(frame, line)[..., None]; rgb = base * (1 - k) + np.array([38, 22, 18.]) * k; save(rgb, np.clip(a * 1.5 - .25, 0, 1), name)

def plates():
    leather("bar", 720, 168, 20, 22, 15, 17, 2.6); leather("chip", 360, 168, 40, 0, 15, 17, 2.6); leather("tape", 900, 170, 10, 34, 16, 18, 2.8); paper("slab", 720, 900, 18, 30); paper("note", 900, 260, 16, 24)
    n = 300; y, x = np.mgrid[0:n, 0:n].astype(float) - n / 2; edge = 140 + 3 * np.cos(np.arctan2(y, x) * 12); d = np.clip(edge - np.hypot(x, y), 0, None); tone = 228 + noise(n, n, 30) * 7 + noise(n, n, 1) * 3; tone *= 1 - np.exp(-(d / 6) ** 2) * .5; lit = holes(d, 18, 19, 3, n, n); rgb = np.repeat(tone[..., None], 3, 2) * (1 - lit[..., None]) + np.array([255, 244, 214.]) * lit[..., None]; save(rgb, np.clip(edge - np.hypot(x, y), 0, 1), "lump")

def logo():
    """The name cut out of leather, dyed, with waves and dots punched into it and the lamp behind."""
    n = 820; im = Image.new("RGBA", (1560, 900), (0, 0, 0, 0)); parts = []; whole = np.zeros((900, 1560))
    for ch, cx, cy, turn, size, col in (("장", 440, 450, 4, 700, (196, 44, 28)), ("단", 1120, 450, -4, 700, (34, 88, 146))):
        font = ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), size); q = Image.new("L", (n, n), 0); b = font.getbbox(ch); ImageDraw.Draw(q).text(((n - b[0] - b[2]) / 2, (n - b[1] - b[3]) / 2), ch, 255, font); y, x = np.mgrid[0:n, 0:n].astype(float); soft = np.asarray(q).astype(float) / 255; soft = map_coordinates(soft, [y + noise(n, n, 22) * 1.8, x + noise(n, n, 22) * 1.8], order=1); fat = gaussian_filter(soft, 9) > .20; core = soft > .5; d = distance_transform_edt(core); rim = distance_transform_edt(fat)
        rgb = np.zeros((n, n, 3)) + np.array([30, 18, 16.]); glow = .80 + .34 * np.exp(-((x - n / 2) ** 2 + (y - n * .55) ** 2) / (n * .42) ** 2) + noise(n, n, 34) * .035 + noise(n, n, 1.2) * .02; dye = np.array(col, float) * glow[..., None]; inside = np.clip((d - 6) * .8, 0, 1)[..., None]; rgb = rgb * (1 - inside) + dye * inside
        dots = holes(d, 17, 27, 4.6, n, n); wave = np.clip(1.5 - np.abs(((y + 13 * np.sin(x / 17)) % 58) - 29) * .8, 0, 1) * (d > 32); lit = np.maximum(dots, wave)[..., None]; rgb = rgb * (1 - lit) + np.array([255, 232, 172.]) * lit; al = np.clip(gaussian_filter(fat.astype(float), .9) * 1.6 - .3, 0, 1); p = Image.fromarray(np.dstack([rgb.clip(0, 255), al * 255]).astype(np.uint8), "RGBA").rotate(turn, Image.BICUBIC); parts.append((p, cx - n // 2, cy - n // 2)); a = np.asarray(p)[..., 3] / 255; x0, y0 = cx - n // 2, cy - n // 2; ys, xs = max(0, y0), max(0, x0); sub = a[ys - y0:ys - y0 + 900, xs - x0:xs - x0 + 1560]; whole[ys:ys + sub.shape[0], xs:xs + sub.shape[1]] = np.maximum(whole[ys:ys + sub.shape[0], xs:xs + sub.shape[1]], sub)
    halo = np.clip(gaussian_filter(whole, 26) * .75, 0, .75); base = np.dstack([np.full(whole.shape, 255.), np.full(whole.shape, 214.), np.full(whole.shape, 128.), halo * 255]).clip(0, 255).astype(np.uint8); im = Image.fromarray(base, "RGBA")
    for p, x, y in parts: q = Image.new("RGBA", im.size, (0, 0, 0, 0)); q.paste(p, (x, y)); im.alpha_composite(q)
    im = im.crop(im.getbbox()); im.thumbnail((1150, 760), Image.LANCZOS); im.save(OUT / "logo.png", optimize=True); print("logo", im.size, (OUT / "logo.png").stat().st_size // 1024, "KB")

def screen():
    """The dark around the lamp: clear in the middle, black at the edges. And the ribbon of the hat, a piece to be laid end to end."""
    n = 512; y, x = np.mgrid[0:n, 0:n].astype(float) / (n / 2) - 1; r = np.hypot(x, y); a = np.clip((r - .30) / .62, 0, 1); a = a * a * (3 - 2 * a); save(np.zeros((n, n, 3)) + np.array([16, 8, 8.]), a, "dark")
    g = np.clip(1 - r, 0, 1) ** 1.6; save(np.zeros((n, n, 3)) + np.array([255, 206, 118.]), g, "lamp")

if __name__ == "__main__":
    only = sys.argv[1:]
    for f in (plates, logo, screen):
        if not only or f.__name__ in only: f()
