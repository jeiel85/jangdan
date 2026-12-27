"""Strikes the drum by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder> [play | shell]
Two parts that do not need each other (CI runs them side by side): "play" is the yard itself; "shell" is what is around it (see tools/shell.py): the title and its pages, the pause, the ads, the release build. Without a part named, both.
While a piece is struck the screen changes all the time, and a screen-reader dump (uiautomator) waits for a quiet second that never comes.
So a piece is read from what the debug build writes to the log (tag "jangdan": "pads lx ly rx ry" (where the two heads are on the screen), "pick 1", "go" (a piece sets out),
"strike 1 4625 fine 7" (the head, the piece's time in milliseconds, what it was: fine, near, half or stray, and the note it was for), "lost 9 3" (the last note lost, how many by now),
"over 61 28 5 3 19" (score, fine, near, lost, longest row), "again", "held", "resumed", "goes 5400" (a round was counted after a stop, and it is played again from this time on)), and the screen itself only where it stands still.
This part opens the yard at once, with a piece that lies ready until the drum is struck, and without ads (--ez waits true --ez ads false).
A touch takes the emulator about half a second: the script cannot keep time. It strikes whenever it can, and then works out for itself, from the times the app
says the strokes came at and the same patterns as the app's, what each stroke should have been, and compares.
"""
import queue, re, subprocess, sys, threading, time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent)); import shell

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else ""
PKG = "com.jeiel85.jangdan.debug"
OUT.mkdir(parents=True, exist_ok=True)
HAPPENED = ("pick", "go", "strike", "lost", "over", "again", "held", "resumed", "goes", "leave")
HINT, RULES, DRUM = "북을 치면 시작해요", "장구를 장단에 맞춰", "장구. 왼쪽은 쿵, 오른쪽은 덕"
# The rhythms, as in core/Jangdan.kt: name, beats, split, milliseconds a cell, rounds, the plain pattern and the turned one.
JANGDAN = [("세마치", 3, 3, 222, 16, "D--D-TKT-", "D-TD-TKT-"), ("자진모리", 4, 3, 200, 14, "D--K--K-TK--", "D-TK-TK-TK--"), ("굿거리", 4, 3, 286, 10, "D-TK--K-TK--", "D-TK-TK-TK-T"), ("휘모리", 4, 2, 250, 16, "D-T-KTK-", "D-TTKTK-")]
FINE, NEAR, TAIL = 80, 160, 700
STROKE, SAID = {"D": 3, "K": 1, "T": 2}, {"D": "덩", "K": "쿵", "T": "덕"}

def chart(j):
    """Every note of a piece: (time, heads wanted)."""
    name, beats, split, cell, rounds, plain, turned = j; whole = beats * split * cell
    return [((r + 1) * whole + c * cell, STROKE[ch]) for r in range(rounds) for c, ch in enumerate(turned if r % 4 == 3 or r >= rounds - 2 else plain) if ch != "-"]
def whole_round(j): return j[1] * j[2] * j[3]
def length(j): return (j[4] + 1) * j[1] * j[2] * j[3] + TAIL
def called(j): return " / ".join(" ".join(SAID[c] for c in j[5][i:i + j[2]] if c != "-") or "-" for i in range(0, len(j[5]), j[2]))

class Judge:
    """What core/Jangdan.kt's Piece does, written again: the script's own count of a piece."""
    def __init__(self, j): self.notes = chart(j); n = len(self.notes); self.fate = [""] * n; self.got = [0] * n; self.off = [0] * n; self.first = 0; self.row = self.longest = self.fine = self.near = self.lost = self.stray = 0
    def lose(self, i): self.fate[i] = "lost"; self.lost += 1; self.row = 0
    def passed(self, at):
        while self.first < len(self.notes) and (self.fate[self.first] or self.notes[self.first][0] + NEAR < at):
            if not self.fate[self.first]: self.lose(self.first)
            self.first += 1
    def lost_to(self, i):
        """The app says note i was lost (time went by between strokes): it and every note before it that is still to be played."""
        for k in range(self.first, i + 1):
            if not self.fate[k]: self.lose(k)
        self.passed(-10**9)
    def back(self):
        """The piece was stopped and is taken up again: of a note of both heads that had one struck, both are to be struck again. Gives the time of the next note still to be played."""
        ahead = [i for i in range(self.first, len(self.notes)) if not self.fate[i]]
        for i in ahead: self.got[i] = self.off[i] = 0
        return self.notes[ahead[0]][0] if ahead else None
    def strike(self, side, at):
        self.passed(at)
        for i in range(self.first, len(self.notes)):
            t, want = self.notes[i]
            if t - at > NEAR: break
            if self.fate[i] or not want & side or self.got[i] & side or abs(t - at) > NEAR: continue
            self.got[i] |= side; self.off[i] = max(self.off[i], abs(t - at))
            if self.got[i] != want: return "half", i
            self.row += 1; self.longest = max(self.longest, self.row)
            if self.off[i] <= FINE: self.fate[i] = "fine"; self.fine += 1; return "fine", i
            self.fate[i] = "near"; self.near += 1; return "near", i
        self.stray += 1; self.row = 0; return "stray", None

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true") if PKG.endswith(".debug") else ""

class Log:
    """What the debug build says as it happens, each word with the moment it arrived here."""
    def __init__(self):
        subprocess.run(["adb", "logcat", "-c"], check=False, timeout=60)
        self.p = subprocess.Popen(["adb", "logcat", "-v", "raw", "-s", "jangdan:D"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        self.q = queue.Queue(); self.all = []; self.box = None
        threading.Thread(target=self.read, daemon=True).start()
    def read(self):
        for line in self.p.stdout: self.q.put((time.time(), line.decode("utf-8", "replace").split()))
    def take(self, wait=0.0):
        """Takes in what was said since the last call; waits up to `wait` seconds for the first of it."""
        got = []
        try:
            got.append(self.q.get(timeout=wait) if wait > 0 else self.q.get_nowait())
            while True: got.append(self.q.get_nowait())
        except queue.Empty: pass
        for t, w in got:
            if not w: continue
            if w[0] == "pads" and len(w) == 5: self.box = tuple(int(v) for v in w[1:])
            elif w[0] in HAPPENED: self.all.append((t, w))
    def said(self, word, since=0.0, until=None): self.take(); return [w for t, w in self.all if w[0] == word and t >= since and (until is None or t < until)]
    def wait(self, word, seconds, since):
        """The first time `word` is said after the moment `since`, waited for up to some seconds from now; None if it is not said."""
        end = time.time() + seconds
        while True:
            x = self.said(word, since)
            if x or time.time() >= end: return x[0] if x else None
            self.take(.3)

def screen(tries=4):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the yard: it is told to wait. A screen that could not be read is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if m and tries: x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1); return screen(tries - 1)
    if "<node" not in xml and tries: time.sleep(.3); return screen(tries - 1)
    return xml
def tap(p, rest=.15): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(rest)
def check(ok, what, seconds=8):
    """ok may be a function: it is then asked again for a few seconds."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.4); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        shot("failed"); xml = screen(); (OUT / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", says(xml)[:30], "| saved:", saved(), "| the log's last words:", [" ".join(w) for t, w in log.all[-25:]], flush=True)
        raise SystemExit(what)
def nodes(xml):
    out = []
    for n in re.findall(r"<node [^>]*>", xml):
        words = re.search(r'content-desc="([^"]+)"', n) or re.search(r'text="([^"]+)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if words and b: out.append((words[1], tuple(int(v) for v in b.groups())))
    return out
def says(xml=None): return [w for w, b in nodes(xml or screen())]
def middle(b): return ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
def find(words, xml=None, starts=False):
    b = next((b for w, b in nodes(xml or screen()) if (w.startswith(words) if starts else w == words)), None)
    return middle(b) if b else None
def named(words, xml=None, starts=False): return find(words, xml, starts) is not None
def yard(xml=None):
    """The yard as a still screen tells it: the rhythm, the score, and which panel is up. None while it cannot be read."""
    xml = xml or screen(); g = {"xml": xml, "score": None, "which": None, "panel": None}; names = [j[0] for j in JANGDAN]
    for w in says(xml):
        if x := re.fullmatch(r"점수 (\d+)", w): g["score"] = int(x[1])
        elif w in names and g["which"] is None: g["which"] = names.index(w)
        elif w == "계속하기": g["panel"] = "held"
        elif re.fullmatch(r"얼쑤 \d+ · 좋다 \d+ · 놓침 \d+", w): g["panel"] = "end"
        elif w.startswith(RULES): g["panel"] = "rules"
        elif w.startswith("세마치. "): g["panel"] = "pick"
    return g if g["score"] is not None and g["which"] is not None else None
def saved():
    """What is written down (the debug build only): pieces played, the best of each rhythm; and the rhythm chosen."""
    s = save(); b = re.search(r'name="best">1;([\d;]+)<', s); w = re.search(r'name="which" value="(\d+)"', s)
    return ([int(v) for v in b[1].split(";")] if b else None, int(w[1]) if w else None)
def start(fresh=False):
    """Opens the yard, `fresh` with nothing written down at all. Gives the yard as it came up."""
    sh("input keyevent 3"); time.sleep(.6); sh(f"am force-stop {PKG}")
    if fresh: subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'rm -f shared_prefs/play.xml'"], check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.jangdan.ui.MainActivity --ez waits true --ez ads false"); began = time.time(); g = yard()
    while not g:
        if time.time() - began > 40: check(False, "the yard came up")
        time.sleep(1); g = yard()
    return g
def rhythms(xml):
    """The rhythms to choose from on the title: (what is said of each, whether it is the one chosen, where it is)."""
    out = []
    for n in re.findall(r"<node [^>]*>", xml):
        m = re.search(r'content-desc="([^"]+)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if m and b and any(m[1].startswith(j[0] + ". ") for j in JANGDAN): out.append((m[1], 'checked="true"' in n or 'selected="true"' in n, tuple(int(v) for v in b.groups())))
    return out
def title():
    """Opens the game as a player does, and gives the rhythms on its title."""
    sh("input keyevent 3"); time.sleep(.6); sh(f"am force-stop {PKG}"); sh(f"am start -W -n {PKG}/com.jeiel85.jangdan.ui.MainActivity --ez ads false"); r = []
    def up(): r[:] = rhythms(screen()); return len(r) == len(JANGDAN)
    check(up, "the title comes up with its rhythms", 40); return r
def head(side): b = log.box; return (b[0], b[1]) if side == 1 else (b[2], b[3])
def strike(side):
    """Strikes a head, or both at once (3): two touches sent side by side, as near together as the emulator takes them."""
    if side != 3: tap(head(side)); return
    both = [threading.Thread(target=tap, args=(head(s),)) for s in (1, 2)]
    for t in both: t.start()
    for t in both: t.join()
def panel(which): return lambda: (yard() or {"panel": ""})["panel"] == which

if PART in ("", "play"):
    adb("install", "-r", DEBUG); log = Log(); shell.G = shell.Game(tag="jangdan", name="장단", out=OUT, debug=DEBUG, release=RELEASE, how=[], rules=RULES, begin=None, finish=None); shell.log = None
    shell.settle(); WIDE, HIGH = (int(v) for v in re.search(r"(\d+)x(\d+)", sh("wm size")).groups())
    # The yard with a piece that waits.
    g = start(fresh=True); shot("1-start"); log.take()
    check(g["score"] == 0 and g["which"] == 0 and g["panel"] is None and any(HINT in w for w in says(g["xml"])) and named(DRUM, g["xml"]), "a piece lies ready: no points, the first rhythm, and what is to be done")
    check(log.box is not None and log.box[0] < WIDE / 2 < log.box[2] and saved() == (None, None), f"the two heads are told where they are ({log.box}), and nothing is written down yet")
    time.sleep(2); check(not log.said("go") and not log.said("strike"), "nothing goes before the first stroke")

    # The rhythms to choose from on the title, each with how it is called out; the last one is chosen, and is still chosen when the game is opened again.
    r = title(); shot("2-rhythms")
    check([w for w, on, b in r] == [f"{j[0]}. {called(j)}. 기록 없음" for j in JANGDAN] and [on for w, on, b in r] == [True, False, False, False], f"the four rhythms, called out, and the first one chosen: {r}")
    check(all(0 <= b[0] < b[2] <= WIDE and b[3] - b[1] >= 44 * 2.625 for w, on, b in r) and all(p[2][2] <= q[2][0] + 2 for p, q in zip(r, r[1:])), "side by side on the screen, each high enough to be touched")
    tap(middle(r[3][2])); check(lambda: [on for w, on, b in rhythms(screen())] == [False, False, False, True] and saved()[1] == 3, "the last one is chosen, and written down")
    check([on for w, on, b in title()] == [False, False, False, True], "and still chosen when the game is opened again")
    g = start(); log.take(); check(g["which"] == 3, "it is the one in the yard")

    # Off. The first stroke only sets the piece off; then it is struck whenever a touch gets through, one head, the other, both. (While the first round is counted a stroke only sounds, and is not told.)
    J = JANGDAN[3]; t0 = time.time(); strike(1); check(log.wait("go", 3, t0) is not None, "a stroke sets the piece off")
    for n in range(8): strike((1, 2, 3)[n % 3])
    shot("3-going")
    def goes_on(what, how):
        """Sends a stopped piece on: a round is counted, and it is played again."""
        t = time.time(); how(); check(log.wait("resumed", 6, t) is not None, f"{what}: resumed"); x = log.wait("goes", 8, t); check(x is not None, f"{what}: counted, and played again from {x}")
    # Out of sight the piece is stopped, and it is still stopped when the yard is back.
    home = time.time(); sh("input keyevent 3"); check(log.wait("held", 6, home) is not None, "leaving the yard stops the piece"); away = time.time(); time.sleep(4); sh(f"am start -W -n {PKG}/com.jeiel85.jangdan.ui.MainActivity"); time.sleep(2)
    check(panel("held"), "back in the yard it is still stopped"); shot("4-held"); tap(head(1)); log.take(); during = [w for t, w in log.all if w[0] in ("strike", "lost", "over", "goes") and t > away]; check(not during, f"nothing went on meanwhile, and a touch beside the panel does nothing ({during[:3]})")
    goes_on("after coming back", lambda: tap(find("계속하기")))
    for n in range(4): strike((3, 1, 2)[n % 3])
    # Back stops it too; the rules can be read meanwhile.
    t = time.time(); sh("input keyevent 4"); check(log.wait("held", 6, t) is not None, "back stops the piece"); check(panel("held"), "and says so"); tap(find("놀이 방법")); check(panel("rules"), "the rules open over it"); shot("5-rules")
    sh("input keyevent 4"); check(panel("held"), "back closes them, and it is still stopped"); goes_on("after the rules", lambda: sh("input keyevent 4"))
    n = 0
    while not log.said("over", t0) and time.time() - t0 < 300: strike((1, 2, 3, 2, 1, 3)[n % 6]); n += 1
    over = log.wait("over", 8, t0); check(over is not None, f"the piece is over: {over}"); score, fine, near, lost, longest = (int(v) for v in over[1:])

    # The script's own count: every stroke, in the order the app told them, judged again from its time; the notes the app said were lost in between are lost here too.
    log.take(); judge = Judge(J); wrong = []; early = []; strokes = 0; beat = J[2] * J[3]; next_one = None; due = whole_round(J)
    for at, w in log.all:
        if at < t0: continue
        if w[0] == "lost": judge.lost_to(int(w[1]))
        elif w[0] == "resumed": next_one = judge.back(); due = None
        elif w[0] == "goes":
            # From a beat on, never before the first round is counted, and with everything that is still to be struck after it.
            due = int(w[1]); check(due % beat == 0 and due >= whole_round(J) and (next_one is None or due <= next_one), f"played again from a beat ({due} ms), before the next note to be struck ({next_one} ms)")
        elif w[0] == "strike":
            strokes += 1; what, note = judge.strike(int(w[1]), int(w[2]))
            if what != w[3] or (note is not None and str(note) != w[4]): wrong.append((w, what, note))
            if due is not None and int(w[2]) < due - NEAR: early.append(w)
    judge.passed(length(J) + NEAR + 1)
    check(not wrong, f"each of the {strokes} strokes was what its time makes it: {wrong[:3]}"); check(not early, f"none was counted while only the beat was: {early[:3]}")
    check((fine, near, lost, longest) == (judge.fine, judge.near, judge.lost, judge.longest) and score == 2 * fine + near and fine + near + lost == len(judge.notes), f"the end agrees with that count: {over[1:]} against {(judge.fine, judge.near, judge.lost, judge.longest)}")
    # (How many notes a blind stroke meets is not known: at least one must have been played.)
    check(strokes >= 20 and fine + near >= 1, f"{strokes} strokes, {fine + near} notes played")
    # Both heads at once: a note of both heads played whole. A touch alone takes half a second, so that only happens when the two touches sent side by side
    # come in as two fingers down together. (If the emulator does not take them so, this has to be shown another way: it must not pass on a half.)
    both = [w for t, w in log.all if w[0] == "strike" and t >= t0 and w[3] in ("fine", "near") and judge.notes[int(w[4])][1] == 3]
    check(len(both) >= 1, f"a note of both heads was played whole by two touches together: {len(both)}")
    check(panel("end"), "the end panel comes up"); g = yard(); shot("6-end"); most = 2 * len(judge.notes)
    check(named(f"{score} / {most}점", g["xml"]) and g["score"] == score and named(f"얼쑤 {fine} · 좋다 {near} · 놓침 {lost}", g["xml"]) and named(f"가장 길게 이어 친 수 {longest}", g["xml"]) and named(f"최고 {score}점", g["xml"]) and not named("새 기록", g["xml"]), "the panel says how the piece went; a first piece beats nothing")
    check(lambda: saved() == ([1, 0, 0, 0, score], 3), "written down")
    t = time.time(); tap(head(1)); time.sleep(1.5); check(not [w for w in HAPPENED if log.said(w, t)] and panel("end")(), "after the end a touch on the drum does nothing")
    # Another rhythm, chosen from the end panel: its piece sets out by itself, and the choice is written down.
    tap(find("장단 고르기")); check(panel("pick"), "the rhythms open"); g = yard(); shot("7-pick")
    for j in JANGDAN: check(named(f"{j[0]}. {called(j)}. " + (f"최고 {score} / {most}" if j is J and score > 0 else "기록 없음"), g["xml"]), f"{j[0]} is there, with its best")
    sh("input keyevent 4"); check(panel("end"), "back closes them"); tap(find("장단 고르기")); check(panel("pick"), "opened again")
    t = time.time(); tap(find("굿거리. ", starts=True)); check(log.wait("pick", 4, t) == ["pick", "2"] and log.wait("go", 4, t) is not None, "the third is chosen, and its piece sets out"); check(lambda: saved()[1] == 2, "written down")
    t = time.time(); sh("input keyevent 4"); check(log.wait("held", 6, t) is not None, "stopped"); check(lambda: (yard() or {"which": None})["which"] == 2, "it is the third rhythm's")
    check([w for w, on, b in title()][3] == f"휘모리. {called(J)}. " + (f"최고 {score}점" if score > 0 else "기록 없음"), "the title says the best beside its rhythm")

    # Other shapes of screen: opened anew in each, both heads are on the screen, left and right of the middle, and a piece waits.
    def whole(what, wide, high):
        """(Turned on its side, the game first comes up upright, as the home screen stands, and is turned a moment later, saying anew where its heads are:
        what counts is how it stands once it is still, so it is asked again for some seconds.)"""
        log.take(); log.box = None; start()
        def fits():
            log.take(); b = log.box; g = yard()
            return b is not None and g is not None and 0 < b[0] < wide / 2 < b[2] < wide and 0 < b[1] < high and g["panel"] is None and any(HINT in w for w in says(g["xml"])) and named("잠깐 멈춤", g["xml"])
        good = fits(); end = time.time() + 12
        while not good and time.time() < end: time.sleep(.5); good = fits()
        shot(what.replace(" ", "-")); check(good, f"{what}: the heads are on the screen ({log.box}) and a piece waits")
    sh("wm size 720x1280; wm density 320"); time.sleep(2); whole("a small phone", 720, 1280)
    sh("wm size reset; wm density reset"); time.sleep(2); shell.turn(1); time.sleep(3); whole("on its side", HIGH, WIDE)
    shell.turn(0); time.sleep(3); sh("settings put system font_scale 1.3"); time.sleep(2); whole("large letters", WIDE, HIGH)
    sh("settings put system font_scale 1.0"); time.sleep(1)
    # (Only this app's crashes: another app of the emulator may well have crashed meanwhile.)
    crashes = adb("logcat", "-b", "crash", "-d"); bad = [l for l in crashes.splitlines() if "com.jeiel85.jangdan" in l]
    check(not bad, f"nothing crashed: {bad[:3]}")

if PART in ("", "shell"):
    # A piece sets out by itself as soon as it is asked for, and left alone it loses its notes and is over in some 35 seconds: there is nothing to be done for either.
    # (The drum is not struck here: while the score changes the screen cannot be read.)
    def begin(): time.sleep(.6)
    def finish(): shell.check(lambda: shell.named("다시 치기"), "left to itself, the piece ends", 75)
    def released():
        shell.sh("input keyevent 4"); shell.check(lambda: shell.paused(), "back stops the piece in the release build too"); shell.tap(shell.find("계속하기")); shell.check(lambda: not shell.paused() and shell.named(DRUM), "and it goes on")
    shell.run(shell.Game(tag="jangdan", name="장단", out=OUT, debug=DEBUG, release=RELEASE, how=["왼쪽은 쿵, 오른쪽은 덕", "금빛 막대는 덩", "처음 한 마디는 박만 세요"], rules=RULES, begin=begin, finish=finish,
                         close="닫기", again="다시 치기", playing=lambda xml: shell.named(DRUM, xml), released=released))
print("all good", flush=True)
