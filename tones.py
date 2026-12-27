# ١٠ ئاوازی زەنگ لە میلۆدی کلاسیکی (مافی گشتی)، لە کاتی build دا دروست دەکرێن
# ١-٤ کلاسیک، ٥-٨ دەنگ بەرز، ٩-١٠ هێمن
import math, os, random, struct, wave

R = 32000
TAU = 2 * math.pi
rnd = random.Random(7)
cache = {}

def freq(n): return 440 * 2 ** ((n - 69) / 12)

def voice(kind, n, dur):
    key = (kind, n, round(dur, 3))
    if key in cache: return cache[key]
    f = freq(n)
    tail = {'kick': .25, 'snare': .2, 'hat': .05}.get(kind)
    length = tail or dur + {'piano': .9, 'music': 1.2, 'strings': .25, 'brass': .12}[kind]
    out, prev, low = [], 0.0, 0.0
    harm = [(h, f * h * math.sqrt(1 + .0004 * h * h)) for h in range(1, 13)]
    harm = [(h, g) for h, g in harm if g < R * .45]
    for i in range(int(R * length)):
        t = i / R
        if kind == 'kick':
            s = math.sin(TAU * (50 * t + 3 * (1 - math.exp(-t * 30)))) * math.exp(-t * 12)
        elif kind in ('snare', 'hat'):
            x = rnd.uniform(-1, 1); s = x - prev; prev = x
            s = s * .6 * math.exp(-t * 20) + .4 * math.sin(TAU * 190 * t) * math.exp(-t * 30) if kind == 'snare' else s * .4 * math.exp(-t * 90)
        elif kind == 'piano':   # هەر هارمۆنیکێک بە خێرایی خۆی کز دەبێت
            s = sum(math.sin(TAU * g * t) * math.exp(-t * (1.6 + .9 * h + f / 500)) / h ** 1.25 for h, g in harm)
            s *= min(1, t / .003) * (1 if t < dur else math.exp(-(t - dur) * 7))
        elif kind == 'music':   # سندووقی مۆسیقا
            s = math.sin(TAU * f * t) * math.exp(-t * 3) + .25 * math.sin(TAU * f * 3 * t) * math.exp(-t * 9)
            s *= min(1, t / .002) * min(1, (length - t) / .05)
        else:                   # کەمانچە / فوو
            vib = .0045 * min(1, t * 3) * math.sin(TAU * 5.6 * t)
            p = TAU * (f * t + vib * f / (TAU * 5.6))
            bright = 8 if kind == 'brass' else 6
            s = sum(math.sin(p * h) / h for h in range(1, bright + 1) if f * h < R * .45)
            attack = .02 if kind == 'brass' else .06
            s *= .6 * min(1, t / attack) * (1 if t < dur else max(0, 1 - (t - dur) / (length - dur)))
        out.append(s)
    cache[key] = out
    return out

def seq(text):
    "«76:1 0:2» واتە نۆتە:درێژی، 0 = بێدەنگی"
    return [tuple(map(int, x.split(':'))) for x in text.split()]

def render(unit, tracks, room=.12, loud=1.4):
    events, end = [], 0
    for kind, gain, notes, shift in tracks:
        at = 0
        for n, d in notes:
            if n: events.append((at, kind, n + shift if kind not in ('kick', 'snare', 'hat') else 60, d, gain))
            at += d
        end = max(end, at)
    total = int(R * (unit * end + .7))
    buf = [0.0] * total
    for at, kind, n, d, gain in events:
        start = int(R * unit * at)
        for i, v in enumerate(voice(kind, n, unit * d)[:total - start]): buf[start + i] += v * gain
    for delay, fb in ((1117, .62), (1481, .58), (1777, .54)):   # دەنگی هۆڵ
        line, low = [0.0] * delay, 0.0
        for i in range(total):
            old = line[i % delay]; low += .45 * (old - low)
            line[i % delay] = buf[i] + low * fb
            buf[i] += old * room
    top = max(map(abs, buf)) or 1
    out = [math.tanh(loud * v / top) / math.tanh(loud) for v in buf]
    fade = int(R * .25)
    for i in range(fade): out[-1 - i] *= i / fade
    return out

def bach():
    notes = []
    for c in ([60, 64, 67, 72, 76], [60, 62, 69, 74, 77], [59, 62, 67, 74, 77], [60, 64, 67, 72, 76]):
        notes += [(c[k], 1) for k in (0, 1, 2, 3, 4, 2, 3, 4)] * 2
    return render(.125, [('piano', 1, notes, 0), ('piano', .35, [(n, 8) for n in (48, 48, 48, 48, 47, 47, 48, 48)], 0)], .15)

# هەمان ستایلی پرێلوودی باخ: ئارپیجیۆی ڕەوانی پیانۆ لەسەر چوار ئەکۆرد
UP = (0, 1, 2, 3, 4, 2, 3, 4)          # وەک باخ
WAVE = (0, 2, 4, 3, 4, 2, 3, 1)
FALL = (4, 3, 2, 1, 3, 2, 1, 0)
ROLL = (0, 2, 1, 3, 2, 4, 3, 2)

def flow(chs, pattern, unit=.125, loud=1.4, room=.15, shine=0):
    notes = []
    for c in chs: notes += [(c[k], 1) for k in pattern] * 2
    bass = [(c[0] - 12, 16) for c in chs]
    tracks = [('piano', 1, notes, 0), ('piano', .35, bass, 0)]
    if shine: tracks.append(('piano', shine, notes, 12))
    return render(unit, tracks, room, loud)

C, Am, Dm, G7 = [60, 64, 67, 72, 76], [57, 64, 69, 72, 76], [57, 62, 69, 74, 77], [55, 62, 67, 71, 77]
F, G, Em = [53, 60, 65, 69, 72], [55, 62, 67, 71, 74], [52, 59, 64, 67, 71]
E, Bb, D = [52, 59, 64, 68, 71], [58, 62, 65, 70, 74], [50, 57, 62, 66, 69]

TONES = [
    lambda: flow([Am, F, C, G], WAVE),
    lambda: flow([D, G, Em, D], UP),
    lambda: flow([F, G, Em, Am], ROLL),
    bach,
    lambda: flow([C, G, Am, F], UP, .1, 3, .1, .5),
    lambda: flow([Am, G, F, E], FALL, .1, 3, .1, .5),
    lambda: flow([D, Bb, C, D], ROLL, .1, 3, .1, .5),
    lambda: flow([Am, Dm, G7, C], WAVE, .095, 3, .1, .5),
    lambda: flow([C, Am, F, G], FALL, .19, 1.2, .2),
    lambda: flow([Am, Em, F, C], UP, .21, 1.2, .2),
]

# ١١: ئاوازی تایبەتی پەیوەند (میلۆدی خۆمانە)
def peywend():
    bed, bass = [], []
    for c in (C, G, Am, F, C):
        bed += [(c[k], 1) for k in UP] * 2
        bass.append((c[0] - 12, 16))
    hook = seq('79:3 76:1 79:4 84:4 83:2 79:2 81:3 79:1 74:4 79:8 '
               '76:3 72:1 76:4 81:4 79:2 76:2 77:3 81:1 84:4 83:4 86:4 '
               '84:16')
    return render(.13, [('piano', .45, bed, 0), ('piano', .35, bass, 0), ('piano', 1, hook, 0),
                        ('music', .35, hook, 12), ('strings', .18, hook, -12)], .17, 1.8)

TONES.append(peywend)

# ١٢-٢١: لەحنی نامە، نەرم و نزم، هەریەکە دەنگێکی جیاواز
def note(kind, n, t):
    f, sin = freq(n), math.sin
    if kind == 'water':     # دڵۆپی ئاو
        return sin(TAU * f * (t + 1.4 * t * t)) * math.exp(-t * 14)
    if kind == 'bubble':    # بڵق
        return sin(TAU * f * (.6 * t + 4 * t * t)) * math.exp(-t * 18)
    if kind == 'wood':      # دار
        return (sin(TAU * f * t) + .5 * sin(TAU * f * 2.57 * t) * math.exp(-t * 60)) * math.exp(-t * 28)
    if kind == 'marimba':
        return (sin(TAU * f * t) + .2 * sin(TAU * f * 4 * t) * math.exp(-t * 35)) * math.exp(-t * 9)
    if kind == 'kalimba':
        return sin(TAU * f * t + 1.2 * math.exp(-t * 25) * sin(TAU * f * 3 * t)) * math.exp(-t * 6)
    if kind == 'vibe':      # لەرەلەرێکی هێمن
        return sin(TAU * f * t) * (1 + .35 * sin(TAU * 7 * t)) * math.exp(-t * 3.5)
    if kind == 'flute':
        return (sin(TAU * f * t) + .08 * sin(TAU * f * 2 * t)) * min(1, t / .07) * math.exp(-max(0, t - .2) * 9)
    if kind == 'gong':      # زەنگی قووڵ
        return (sin(TAU * f * t) + .4 * sin(TAU * f * 2.01 * t) + .2 * sin(TAU * f * 2.98 * t) * math.exp(-t * 5)) * math.exp(-t * 3)
    if kind == 'harp':
        return sum(sin(TAU * f * h * t) * math.exp(-t * 4 * h) / h for h in (1, 2, 3))
    return math.tanh(3 * sin(TAU * f * t * (1 - .8 * t))) * math.exp(-t * 30)   # knock: لێدان

def soft(kind, seconds, notes):
    "notes: (کاتی دەستپێک بە چرکە، نۆتە)"
    def tone():
        out = [0.0] * int(R * seconds)
        for at, n in notes:
            start = int(R * at)
            for i in range(len(out) - start):
                t = i / R
                out[start + i] += note(kind, n, t) * min(1, t / .006)
        top = max(map(abs, out)) or 1
        fade = int(R * .15)
        for i in range(fade): out[-1 - i] *= i / fade
        return [math.tanh(2.6 * v / top) / math.tanh(2.6) * 1.05 for v in out]
    return tone

TONES += [soft('water', .5, [(0, 67), (.14, 74)]),
          soft('bubble', .45, [(0, 62), (.11, 69), (.22, 74)]),
          soft('wood', .4, [(0, 67), (.13, 67)]),
          soft('marimba', .8, [(0, 60), (.12, 67)]),
          soft('kalimba', .9, [(0, 69), (.1, 64), (.2, 72)]),
          soft('vibe', 1.1, [(0, 65), (.0, 69)]),
          soft('flute', .8, [(0, 64), (.22, 69)]),
          soft('gong', 1.2, [(0, 55)]),
          soft('harp', .9, [(0, 55), (.07, 59), (.14, 62), (.21, 67)]),
          soft('knock', .45, [(0, 50), (.17, 50)])]

def make(folder):
    os.makedirs(folder, exist_ok=True)
    for i, tone in enumerate(TONES, 1):
        data = tone()
        with wave.open('%s/tone%d.wav' % (folder, i), 'wb') as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
            w.writeframes(struct.pack('<%dh' % len(data), *(int(v * (27000 if i in (9, 10) else 31000)) for v in data)))
