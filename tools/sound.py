"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: the hourglass drum, gongs, zithers, reeds and flute of a farmers' band, goblins and a lamp are worked out here. While the game is played there is no finished piece of music: the band and the player make it out of these, beat by beat.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(3)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, order=2):
    lo = max(lo, 20); hi = min(hi, R / 2 - 200); return sosfilt(butter(order, [lo, hi], "band", fs=R, output="sos"), x)
def low(x, f, order=2): return sosfilt(butter(order, f, "low", fs=R, output="sos"), x)
def high(x, f, order=2): return sosfilt(butter(order, f, "high", fs=R, output="sos"), x)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.5, wet=.25, tone=3500):
    ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def grains(s, count, lo, hi, k, shape=lambda u: 1):
    """Many tiny clicks: thick at first, then thinning out."""
    out = np.zeros(int(R * s))
    for _ in range(count):
        u = rng.random() ** 1.8; at = int(u * s * R * .9); f = rng.uniform(lo, hi); d = rng.uniform(.01, .05); g = np.sin(2 * np.pi * f * t(d) + rng.random() * 6) * decay(d, k / d, .0004) * rng.uniform(.3, 1) * shape(u); end = min(len(out), at + len(g)); out[at:end] += g[:end - at]
    return out
def boom(f0, f1, s, k): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * 14); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .003)
def pluck(f, s, bright=.5, damp=.996):
    """A string, plucked (Karplus and Strong)."""
    n = int(R / f); buf = low(rng.uniform(-1, 1, n), 800 + bright * 7000); out = np.empty(int(R * s)); prev = 0.0
    whole = len(out) // n + 1; line = buf.copy(); parts = []
    for _ in range(whole): parts.append(line); line = damp * .5 * (line + np.roll(line, 1))
    return np.concatenate(parts)[:len(out)] * np.minimum(1, t(s)[:len(out)] / .001)
def bar(f, s, k=7): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-k * x) + .35 * np.sin(2 * np.pi * f * 3.93 * x) * np.exp(-k * 3 * x) + .1 * np.sin(2 * np.pi * f * 9.2 * x) * np.exp(-k * 7 * x)) * np.minimum(1, x / .0015)
def hz(n): return 440 * 2 ** ((n - 69) / 12)

def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(len(x), 900); x[-n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.05), -1, 1) * 32000).astype("<i2").tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {len(x) / R:5.2f} s {path.stat().st_size // 1024:4} KB")

def smack(hard=1.0, deep=1.0):
    """Something flat dropped on wood: the crack, the air under it, the wood."""
    s = .24; return mix((0, high(noise(.02), 2600) * decay(.02, 190, .0002), 1.1 * hard), (0, band(noise(.07), 700, 3600) * decay(.07, 60, .0004), .9), (.001, boom(210 * deep, 84 * deep, s, 24), .9), (.004, bar(330 * deep, .12, 34), .35))
def wood(f=900, s=.12, k=38, hollow=.5): x = t(s); return mix((0, np.sin(2 * np.pi * f * x) * np.exp(-k * x) + hollow * np.sin(2 * np.pi * f * 1.47 * x) * np.exp(-k * 1.6 * x) + .3 * np.sin(2 * np.pi * f * 2.9 * x) * np.exp(-k * 3 * x), 1), (0, band(noise(.012), 1500, 7000) * decay(.012, 260, .0002), .6))
def coin(f=1.0, s=.34): x = t(s); return (np.sin(2 * np.pi * 2480 * f * x) * np.exp(-13 * x) + .6 * np.sin(2 * np.pi * 3710 * f * x) * np.exp(-17 * x) + .4 * np.sin(2 * np.pi * 5920 * f * x) * np.exp(-26 * x)) * np.minimum(1, x / .0006)
def whoosh(s, lo, hi): x = np.linspace(0, 1, int(R * s)); return (band(noise(s), lo, hi)) * np.sin(np.pi * x) ** 1.6
def voice(freq, s, form, breath=.08):
    """A throat: a buzzing tone through formants that move. `freq`, `form`: values over the length."""
    n = int(R * s); at = np.linspace(0, 1, n); f = np.interp(at, np.linspace(0, 1, len(freq)), freq); p = 2 * np.pi * np.cumsum(f) / R; y = sum(np.sin(h * p) / h ** .75 for h in range(1, 16)); y += noise(s)[:n] * breath * 4; out = np.zeros(n)
    for w, up in ((1, 1), (.6, 2.1)):
        for i, u in enumerate(form): out += band(y, u * up * .82, u * up * 1.2) * np.clip(1 - abs(at * (len(form) - 1) - i), 0, 1) * w
    return out * np.minimum(1, at / .08) * np.minimum(1, (1 - at) / .25)
def glide(f0, f1, s, shape=1.0): x = np.linspace(0, 1, int(R * s)); f = f0 * (f1 / f0) ** (x ** shape); return np.sin(2 * np.pi * np.cumsum(f) / R)
def swell(s, up=.1, down=.3): x = np.linspace(0, 1, int(R * s)); return np.minimum(1, x / up) * np.minimum(1, (1 - x) / down)
def clap(g=1.0): return mix(*[(d, band(noise(.05), 900, 5200) * decay(.05, 80, .0004), a * g) for d, a in ((0, .5), (.011, .6), (.021, 1.0))])
def whistle(n, s): x = t(s); v = .16 * np.minimum(1, np.maximum(0, x - .12) / .2) * np.sin(2 * np.pi * 5.6 * x); f = hz(n) * 2 ** ((v - .5 * np.exp(-x * 40)) / 12); p = 2 * np.pi * np.cumsum(f) / R; return (np.sin(p) + .06 * np.sin(2 * p) + band(noise(s), 1500, 6000) * .05) * np.minimum(1, x / .03) * np.minimum(1, (s - x) / .06).clip(0, 1)

def jingle(s=.16, k=26): x = t(s); return sum(a * np.sin(2 * np.pi * f * x + f) for f, a in ((4120, 1), (5230, .8), (6480, .7), (7710, .5), (9150, .4))) * np.exp(-k * x) * np.minimum(1, x / .001) * (.8 + .2 * np.sin(2 * np.pi * 31 * x))
def skin(f, s, k, bend=.35):
    """A stretched skin: the note falls as it dies, with the uneven overtones of a drum."""
    x = t(s); g = 1 + bend * np.exp(-x * 26); p = 2 * np.pi * np.cumsum(f * g) / R; return (np.sin(p) * np.exp(-k * x) + .5 * np.sin(1.59 * p) * np.exp(-k * 1.9 * x) + .32 * np.sin(2.14 * p) * np.exp(-k * 2.6 * x) + .2 * np.sin(2.65 * p) * np.exp(-k * 3.4 * x)) * np.minimum(1, x / .0012)
def left(s=.62): return mix((0, skin(88, s, 8.5, .55), 1.15), (0, low(noise(.06), 700) * decay(.06, 60, .0006), .7), (.002, boom(140, 60, .3, 11), .5))
def right(s=.26): return mix((0, high(noise(.012), 3000) * decay(.012, 300, .0002), 1.0), (0, skin(392, s, 21, .12), .85), (0, band(noise(.09), 900, 4200) * decay(.09, 46, .0004), .75), (.001, wood(1260, .07, 60), .3))
def brass(f, s, k, wild=1.0):
    """A small gong struck with a wooden mallet: crowded, singing, a little sour."""
    x = t(s); wob = 1 + .006 * np.sin(2 * np.pi * 7 * x); return sum(a * np.sin(2 * np.pi * f * h * x * wob + h * 5) * np.exp(-k * d * x) for h, a, d in ((1, 1, 1), (1.19, .5, 1.3), (1.52, .75, 1.2), (2.03, .62, 1.6), (2.71, .5 * wild, 2.1), (3.46, .4 * wild, 2.8), (4.6, .28 * wild, 3.9), (6.3, .2 * wild, 6))) * np.minimum(1, x / .0008) + mix((0, high(noise(.02), 3500) * decay(.02, 180, .0003), .5), (0, np.zeros(len(x)), 0))[:len(x)]
def gong(s=3.4): x = t(s); f = 104 * (1 - .035 * np.exp(-x * 2.2)); p = 2 * np.pi * np.cumsum(f) / R; return (sum(a * np.sin(h * p + h) * np.exp(-d * x) for h, a, d in ((1, 1, 1.0), (1.5, .5, 1.3), (2.02, .55, 1.6), (2.74, .3, 2.2), (3.9, .2, 3.2), (5.3, .12, 5))) * (1 + .22 * np.sin(2 * np.pi * 3.1 * x))) * np.minimum(1, x / .02) + mix((0, low(noise(.12), 500) * decay(.12, 28, .004), .8), (0, np.zeros(len(x)), 0))[:len(x)]
def zither(n, s=1.1, press=0.0, bright=.42):
    """Twelve silk strings (gayageum): plucked with the flesh of the finger, the note pressed and let sing."""
    y = pluck(hz(n), s, bright, .9968); x = t(s)
    if press: v = press * np.minimum(1, np.maximum(0, x - .10) / .14) * np.sin(2 * np.pi * 5.4 * x); at = np.clip(np.cumsum(2 ** (v / 12)), 0, len(y) - 1); y = np.interp(at, np.arange(len(y)), y)
    return mix((0, low(y, 5200) * np.exp(-2.4 * x), 1), (0, wood(300, .05, 80), .22))
def deep(n, s=.9): return mix((0, low(pluck(hz(n), s, .3, .995), 1500) * np.exp(-3.0 * t(s)), 1), (0, boom(hz(n) * 1.3, hz(n), s, 6), .45), (0, low(noise(.03), 1800) * decay(.03, 120, .0004), .5))
def reed(n, s, sway=.35):
    """The conical oboe (taepyeongso): loud, nasal, never quite still."""
    x = t(s); v = -.9 * np.exp(-x * 26) + sway * np.minimum(1, np.maximum(0, x - .10) / .12) * np.sin(2 * np.pi * 6.1 * x); p = 2 * np.pi * np.cumsum(hz(n) * 2 ** (v / 12)) / R; y = sum(np.sin(h * p + h * .3) / h ** .62 for h in range(1, 14)); y = band(y, 750, 3300) + .45 * band(y, 1200, 1900) + band(noise(s), 2000, 7000) * .05; return y * np.minimum(1, x / .016) * np.minimum(1, (s - x) / .05).clip(0, 1)
def bowed(n0, n1, s):
    """Two strings and a bow (haegeum), sliding from one note to another."""
    x = t(s); u = np.clip((x / s - .25) / .25, 0, 1); n = n0 + (n1 - n0) * u * u * (3 - 2 * u) + .28 * np.sin(2 * np.pi * 5.7 * x) * np.minimum(1, x / .2); p = 2 * np.pi * np.cumsum(440 * 2 ** ((n - 69) / 12)) / R; y = sum(np.sin(h * p) / h ** .9 for h in range(1, 18)) + noise(s) * .16; return (band(y, 500, 2600) + .5 * band(y, 900, 1400)) * np.minimum(1, x / .05) * np.minimum(1, (s - x) / .12).clip(0, 1)
def flute(n, s): x = t(s); return whistle(n, s) * .9 + band(noise(s), hz(n) * 1.8, hz(n) * 5) * .16 * np.minimum(1, x / .05) * np.minimum(1, (s - x) / .1).clip(0, 1)
def crowd(s, count, lo=180, hi=420, form=(700, 1200, 900)): """Many people calling out at once."""; return mix(*[(rng.random() * .07, voice([f * .9, f * 1.25, f * 1.05], s - .08, [v * rng.uniform(.88, 1.12) for v in form], .07), rng.uniform(.5, 1)) for f in rng.uniform(lo, hi, count)])

S = {}
S["left"] = lambda: (left(), .9)
S["right"] = lambda: (right(), .85)
S["low"] = lambda: (zither(60, 1.2, .22), .62)
S["high"] = lambda: (zither(72, 1.0, .26, .5), .60)
S["deep"] = lambda: (deep(43), .75)
S["tick"] = lambda: (mix((0, wood(1750, .06, 80), .8), (0, wood(1180, .05, 70), .4)), .5)
S["soe"] = lambda: (brass(742, .8, 7), .55)
S["shut"] = lambda: (brass(742, .13, 32), .5)
S["jing"] = lambda: (gong(), .75)
S["buk"] = lambda: (mix((0, skin(74, .7, 7, .3), 1.1), (0, wood(210, .1, 40, .8), .5), (0, low(noise(.04), 900) * decay(.04, 80, .0008), .5)), .85)
S["sogo"] = lambda: (mix((0, skin(236, .2, 26, .1), .9), (0, band(noise(.05), 600, 3200) * decay(.05, 70, .0004), .6)), .6)
S["pipe"] = lambda: (reed(72, .42), .42)
S["bells"] = lambda: (mix((0, jingle(.26, 12), .8), (.03, jingle(.2, 16), .5)), .3)
S["bow"] = lambda: (bowed(64, 67, .8), .36)
S["clap"] = lambda: (mix((0, wood(980, .16, 34, .8), .9), (.012, wood(1240, .14, 38, .7), .7), (.022, wood(870, .16, 34, .8), .6), (0, clap(), .3)), .55)
S["hey"] = lambda: (room(crowd(.34, 7, 170, 330, (640, 1150, 820)), .3, .18), .5)
S["fizz"] = lambda: (mix((0, grains(.9, 160, 2500, 9000, 7), .7), (0, high(noise(.9), 5000) * decay(.9, 5, .05), .25)), .35)
S["trill"] = lambda: (mix(*[(k * .055, flute(76 + (2 if k % 2 else 0), .09), .5) for k in range(6)]), .34)
S["growl"] = lambda: (mix((0, voice([95, 130, 80], .4, [420, 620, 380], .3), 1), (0, low(noise(.4), 300) * swell(.4, .2, .5), .4)), .5)
S["yelp"] = lambda: (mix((0, voice([620, 940, 500], .15, [900, 1700, 1100], .06), .8), (0, smack(.7, 1.3), .5)), .5)
S["thump"] = lambda: (mix((0, smack(1.1, .8), 1), (0, boom(170, 60, .3, 14), 1), (.02, voice([300, 420, 190], .26, [600, 900, 500], .1), .5)), .8)
S["gold"] = lambda: (mix((0, coin(1.0, .26), .7), (.05, coin(1.19, .26), .6), (.1, coin(1.42, .3), .6)), .5)
S["coin"] = lambda: (mix((0, coin(1.0, .26), .7), (.045, coin(1.26, .26), .6)), .5)
S["giggle"] = lambda: (mix(*[(k * .085, voice([560 - 40 * k, 700 - 50 * k, 480 - 40 * k], .08, [1100, 1900, 1200], .1), .8) for k in range(4)], (.0, whoosh(.3, 200, 1200), .5)), .55)
S["meow"] = lambda: (voice([520, 860, 780, 420], .5, [700, 1500, 1200, 600], .05), .5)
S["purr"] = lambda: (low(noise(.45), 420) * (.5 + .5 * np.sign(np.sin(2 * np.pi * 25 * t(.45)))) * swell(.45, .2, .4), .3)
S["croak"] = lambda: (mix(*[(k * .013, voice([120, 170], .06, [380, 640], .2), 1) for k in range(12)]), .6)
S["burst"] = lambda: (room(mix((0, boom(260, 50, .5, 9), 1.1), (0, noise(.12) * decay(.12, 34, .0005), .7), *[(.05 + k * .045, coin(rng.uniform(.9, 1.5), .22), .3) for k in range(9)]), .4, .25), .8)
S["swap"] = lambda: (mix((0, glide(420, 980, .16, .7) * swell(.16, .06, .5), .6), (0, whoosh(.2, 600, 3200), .6)), .45)
S["throw"] = lambda: (mix((0, wood(320, .12, 34, .8), .9), (0, whoosh(.22, 300, 2200), .7), (0, boom(150, 80, .16, 20), .6)), .6)
S["row"] = lambda: (room(mix((0, crowd(.45, 9, 170, 400, (620, 980, 1180)), .7), (.0, brass(742, .5, 9), .25)), .35, .2), .6)
S["full"] = lambda: (room(mix(*[(k * .07, zither(n, .7, 0, .6), .5) for k, n in enumerate((60, 64, 67, 72, 76))], (.0, whoosh(.5, 400, 4000), .3)), .4, .22), .65)
S["fever"] = lambda: (room(mix((0, gong(1.8), .9), (0, brass(742, .9, 5), .55), (0, left(), .9), (.02, crowd(.7, 12, 170, 420, (600, 1000, 1250)), .8), *[(k * .09, reed(n, .16), .28) for k, n in enumerate((67, 69, 72, 76, 79))]), .5, .22), .85)
S["won"] = lambda: (room(mix(*[(a, reed(n, d), .30) for a, n, d in ((0, 67, .16), (.18, 69, .16), (.36, 72, .16), (.54, 76, .34), (.90, 74, .16), (1.08, 76, .8))], *[(a, left(), .7) for a in (0, .54, 1.08)], *[(a, right(), .5) for a in (.18, .36, .72, .90)], (1.08, brass(742, .9, 6), .4), (1.1, crowd(.7, 10), .5), (0, gong(2.0), .5)), .5, .22), .8)
S["lost"] = lambda: (room(mix((0, gong(2.4), .7), (0, whoosh(.9, 120, 900), .8), (.15, bowed(67, 60, .9), .4), (1.0, bowed(62, 55, 1.1), .4), (1.7, left(), .5)), .6, .25), .8)
S["over"] = lambda: (room(mix(*[(a, zither(n, 1.1, .2), .5) for a, n in ((0, 60), (.2, 64), (.4, 67), (.6, 72), (.6, 60))], (.6, gong(1.8), .35)), .6, .22), .7)
S["join"] = lambda: (room(mix((0, brass(742, .5, 9), .3), (0, crowd(.3, 6), .5), (.12, zither(72, .8, .2, .6), .5), (.2, zither(76, .8, .2, .6), .5)), .35, .2), .65)
S["wrong"] = lambda: (mix((0, wood(240, .14, 26, .9), .9), (.1, wood(200, .16, 24, .9), .8)), .55)
S["button"] = lambda: (mix((0, low(noise(.05), 1100) * decay(.05, 70, .001), .8), (0, wood(560, .07, 58), .6)), .5)
S["pop"] = lambda: (mix((0, glide(280, 980, .09, .7) * swell(.09, .08, .4), .9), (.05, wood(900, .05, 70), .3)), .55)
S["whoosh"] = lambda: (whoosh(.4, 260, 2400), .7)

def slow():
    """At the title: a slow gutgeori in the yard before the play begins: silk strings, a bamboo flute, the drum under the breath."""
    global rng; rng = np.random.default_rng(4); beat = 60 / 58; bars = 8; total = int(R * beat * 4 * bars); out = np.zeros(total + R * 5)
    def at(b, q, x, g): i = max(0, int(((b * 4 + q) * beat + rng.normal(0, .006)) * R)); out[i:i + len(x)] += x[:len(out) - i] * g * rng.uniform(.9, 1.06)
    third = 1 / 3; string = [[(0, 60), (1, 64), (1 + 2 * third, 67), (2, 69), (3, 67)], [(0, 64), (2 * third, 62), (1, 60), (2, 57), (3, 60)], [(0, 62), (1, 64), (2, 67), (2 + third, 69), (2 + 2 * third, 72), (3, 69)], [(0, 67), (1, 64), (1 + 2 * third, 62), (2, 60)],
        [(0, 72), (2 * third, 69), (1, 67), (2, 69), (3, 72)], [(0, 76), (1, 74), (1 + 2 * third, 72), (2, 69), (3, 67)], [(0, 69), (third, 72), (2 * third, 69), (1, 67), (2, 64), (3, 62)], [(0, 60), (1, 57), (2, 60)]]
    wind = {1: (72, 2.4, 1.5), 3: (67, 2.6, 1.2), 4: (76, 3.2, .5), 5: (79, 2.0, 1.8), 7: (72, 3.0, .8)}
    for b in range(bars):
        at(b, 0, deep((48, 45, 43, 48, 48, 45, 43, 48)[b], 1.6), .34); at(b, 2, deep((43, 45, 50, 43, 41, 45, 43, 48)[b], 1.4), .24)
        at(b, 0, left(), .30); at(b, 1, right(), .07); at(b, 2, left(), .20); at(b, 3, right(), .08); at(b, 3 + 2 * third, right(), .04)
        for q, n in string[b]: at(b, q, zither(n, 1.9, .24), .30)
        if b in wind: n, d, q = wind[b]; at(b, q, flute(n, d), .11)
        if b % 4 == 0: at(b, 0, gong(3.4), .12)
    ir = low(noise(1.1) * np.exp(-5 * t(1.1)), 3600); ir /= np.sqrt((ir ** 2).sum()); out = out + fftconvolve(out, ir)[:len(out)] * .32; loop = out[:total].copy(); tail = out[total:]; m = min(len(tail), len(loop)); loop[:m] += tail[:m]; return loop
def yard():
    """What is heard behind the play: crickets, the lamp that crackles, people sitting close together."""
    global rng; rng = np.random.default_rng(9); s = 12.0; n = int(R * s); x = t(s); out = low(noise(s), 260) * .5 + band(noise(s), 240, 700) * .10
    for f, rate, g in ((4300, 2.6, .10), (4720, 3.3, .06), (3900, 1.9, .05)): out += np.sin(2 * np.pi * f * x) * np.clip(np.sin(2 * np.pi * 33 * x), 0, 1) * (np.sin(2 * np.pi * round(rate * s) / s * x) > .1) * g
    for _ in range(60): i = rng.integers(0, n - 3000); g = grains(.05, 5, 1500, 6000, 9); out[i:i + len(g)] += g * rng.uniform(.1, .5)
    k = int(R * .5); out[:k] = out[:k] * np.linspace(0, 1, k) + out[-k:] * np.linspace(1, 0, k); return out[:-k]
S["room"] = lambda: (slow(), .6, True, 3)
S["play"] = lambda: (yard(), .4, True, 2)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or S: x, peak, *more = S[name](); save(name, x, peak, *more)
