"""Turns the pictures in art/ into the game's resources.

python tools/art.py [--preview sheet.png]
Each picture was drawn on one plain colour: that colour is taken away (see-through), the picture is cut to the thing itself and made small.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art"; RES = ROOT / "app/src/main/res/drawable-nodpi"
RES.mkdir(parents=True, exist_ok=True)

def cut(name, longest, square=False):
    """The thing of a picture without the plain colour around it: see-through where the colour is the ground's, with the ground's tint taken out of the soft edge."""
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32)
    edge = np.concatenate([rgb[:12].reshape(-1, 3), rgb[-12:].reshape(-1, 3), rgb[:, :12].reshape(-1, 3), rgb[:, -12:].reshape(-1, 3)]); ground = np.median(edge, axis=0)
    far = np.sqrt(((rgb - ground) ** 2).sum(axis=2)); a = np.clip((far - 18) / 30, 0, 1); a = a * a * (3 - 2 * a)
    clear = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .05), 0, 255)
    ys, xs = np.where(a > .04); x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    if square:  # a round thing keeps its middle in the middle
        half = max(x1 - x0, y1 - y0) // 2 + 4; cx, cy = (x0 + x1) // 2, (y0 + y1) // 2; x0, x1, y0, y1 = cx - half, cx + half, cy - half, cy + half
    im = Image.fromarray(np.dstack([clear, a * 255]).astype(np.uint8), "RGBA").crop((int(x0), int(y0), int(x1), int(y1)))
    scale = longest / max(im.size); im = im.resize((round(im.width * scale), round(im.height * scale)), Image.LANCZOS)
    out = RES / f"{name.replace('-', '_')}.webp"; im.save(out, "WEBP", quality=90, method=6)
    print(f"{name}: ground #{int(ground[0]):02X}{int(ground[1]):02X}{int(ground[2]):02X}, {im.size}, {out.stat().st_size // 1024} KB"); return im

made = [cut("janggu", 760), cut("tiger-up", 380), cut("tiger-down", 380), cut("lantern", 260)]
if "--preview" in sys.argv:
    # Laid on a light and on a dark ground, to see the cut edges.
    sheet = Image.new("RGB", (1900, 900), "#F6E7C8"); sheet.paste(Image.new("RGB", (1900, 450), "#1E2248"), (0, 450))
    for top in (15, 465):
        x = 15
        for im in made: sheet.paste(im, (x, top), im); x += im.width + 12
    sheet.save(sys.argv[sys.argv.index("--preview") + 1])
