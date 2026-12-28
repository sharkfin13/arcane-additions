"""Our own sounds for the jutsu, built from noise and tones."""
import json, os
import numpy as np
import soundfile as sf

D = 'src/main/resources/assets/arcane_additions/sounds/'
os.makedirs(D, exist_ok=True)
R = 32000
rng = np.random.default_rng(5)


def t(sec):
    return np.arange(int(sec * R)) / R


def band(sec, lo, hi):
    """Noise kept between two frequencies."""
    n = int(sec * R)
    s = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / R)
    s[(f < lo) | (f > hi)] = 0
    x = np.fft.irfft(s, n)
    return x / (np.abs(x).max() + 1e-9)


def tone(freq):
    """A sine whose pitch may change over time."""
    return np.sin(2 * np.pi * np.cumsum(freq) / R)


def env(x, attack, release):
    n = len(x)
    e = np.ones(n)
    a, r = int(attack * R), int(release * R)
    e[:a] = np.linspace(0, 1, a)
    e[n - r:] *= np.linspace(1, 0, r)
    return x * e


def save(name, x):
    x = x / (np.abs(x).max() + 1e-9) * 0.85
    sf.write(D + name + '.ogg', x.astype(np.float32), R, format='OGG', subtype='VORBIS')


def rasengan_charge():
    d = 1.0
    x = t(d)
    spin = 0.6 + 0.4 * np.sin(2 * np.pi * np.cumsum(6 + 16 * x) / R)
    return env((band(d, 250, 2500) * 0.8 + 0.35 * tone(180 + 260 * x) + 0.2 * tone(362 + 520 * x)) * spin * (0.35 + 0.65 * x), 0.05, 0.12)


def rasengan_hit():
    d = 1.1
    x = t(d)
    grind = band(d, 120, 3500) * (0.55 + 0.45 * np.sign(np.sin(2 * np.pi * 34 * x))) * np.exp(-x * 1.6)
    boom = tone(120 * np.exp(-x * 2.4) + 35) * np.exp(-x * 3)
    burst = band(d, 80, 6000) * np.exp(-((x - 0.42) / 0.09) ** 2)
    return env(grind + boom + burst * 1.3, 0.005, 0.2)


def chidori():
    """A thousand birds: many short high chirps over crackling."""
    d = 1.3
    out = np.zeros(int(d * R))
    for _ in range(230):
        n = int(rng.uniform(0.012, 0.045) * R)
        at = int(rng.uniform(0, d * R - n))
        f0 = rng.uniform(2600, 6500)
        f = f0 * (1 + rng.uniform(-0.45, 0.45) * np.linspace(0, 1, n))
        out[at:at + n] += tone(f) * np.hanning(n) * rng.uniform(0.2, 0.7)
    crack = band(d, 1500, 9000) * (rng.random(int(d * R)) > 0.93)
    x = t(d)
    return env(out + crack * 2.5 + 0.25 * band(d, 90, 400) * (0.5 + 0.5 * np.sin(2 * np.pi * 57 * x)), 0.03, 0.2)


def shuriken_spin():
    d = 1.6
    x = t(d)
    chop = 0.55 + 0.45 * np.sin(2 * np.pi * np.cumsum(18 + 14 * x) / R)
    whine = tone(900 + 700 * x) * 0.4 + tone(1337 + 1000 * x) * 0.25
    return env((band(d, 900, 7000) + whine) * chop * (0.4 + 0.6 * np.minimum(1, x * 1.6)), 0.08, 0.15)


def shuriken_burst():
    d = 2.6
    x = t(d)
    boom = tone(90 * np.exp(-x * 1.5) + 28) * np.exp(-x * 1.4)
    roar = band(d, 60, 1400) * np.exp(-x * 1.1)
    needles = band(d, 3000, 11000) * (rng.random(int(d * R)) > 0.9) * np.exp(-x * 0.9) * 2
    return env(boom * 1.4 + roar + needles, 0.004, 0.5)


ALL = [rasengan_charge, rasengan_hit, chidori, shuriken_spin, shuriken_burst]
for f in ALL:
    save(f.__name__, f())
with open('src/main/resources/assets/arcane_additions/sounds.json', 'w') as out:
    json.dump({f.__name__: {'sounds': ['arcane_additions:' + f.__name__]} for f in ALL}, out)
