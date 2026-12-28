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


def pulse(x, rate):
    """A wobble whose speed may change: what makes wind sound like it is turning."""
    return np.sin(2 * np.pi * np.cumsum(rate) / R)


def rasengan_charge():
    """A tight roaring whirl that winds up: rushing air round a whine near 600 to 900 hertz."""
    d = 1.3
    x = t(d)
    k = x / d
    turn = 0.68 + 0.32 * pulse(x, 14 + 30 * k)
    rush = band(d, 90, 700) * 0.9 + band(d, 700, 5200) * 0.55
    whine = 0.3 * tone(560 + 340 * k ** 1.5) + 0.16 * tone(1125 + 640 * k ** 1.5)
    return env((rush + whine) * turn * (0.3 + 0.7 * np.sqrt(k)), 0.04, 0.14)


def rasengan_hit():
    """The ball driven in: grinding, with a low drone under it."""
    d = 0.9
    x = t(d)
    grind = (band(d, 150, 900) + 0.7 * band(d, 900, 4500)) * (0.6 + 0.4 * np.sign(pulse(x, np.full(len(x), 38.0))))
    drone = 0.55 * tone(np.full(len(x), 105.0)) + 0.3 * tone(np.full(len(x), 212.0))
    return env((grind + drone) * (0.55 + 0.45 * np.minimum(1, x / 0.25)), 0.02, 0.25)


def rasengan_burst():
    """The landing: a deep blast, a long rumble, and the spiral winding away."""
    d = 2.2
    x = t(d)
    boom = tone(135 * np.exp(-x * 2.2) + 42) * np.exp(-x * 2.2)
    blast = band(d, 70, 2600) * np.exp(-x * 4.0)
    rumble = band(d, 40, 320) * np.exp(-x * 1.3)
    wind = band(d, 500, 3800) * (0.6 + 0.4 * pulse(x, 26 - 9 * x)) * np.exp(-x * 2.0)
    return env(boom * 1.3 + blast + rumble * 0.9 + wind * 0.65, 0.004, 0.45)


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
    """The shrill ring of countless tiny blades, chopping as it turns."""
    d = 1.6
    x = t(d)
    k = x / d
    chop = 0.6 + 0.4 * pulse(x, 20 + 16 * k)
    ring = 0.3 * tone(3100 + 1200 * k) + 0.18 * tone(4150 + 500 * k) + 0.14 * tone(1180 + 600 * k)
    air = 0.6 * band(d, 1800, 9000) + 0.55 * band(d, 150, 900)
    return env((ring + air) * chop * (0.45 + 0.55 * np.minimum(1, x * 1.8)), 0.06, 0.15)


def shuriken_burst():
    """A rising ring for the 0.6 seconds before the sphere is born, then the blast and a long tearing storm."""
    d = 4.0
    x = t(d)
    born = 0.6
    rise = np.minimum(1, x / born)
    ring = (tone(2600 + 1900 * rise) * 0.55 + tone(3900 + 1500 * rise) * 0.3) * np.where(x < born, rise, np.exp(-(x - born) * 7))
    y = np.maximum(0, x - born)
    on = (x >= born).astype(float)
    boom = tone(120 * np.exp(-y * 1.8) + 34) * np.exp(-y * 1.5) * on
    blast = band(d, 60, 3000) * np.exp(-y * 3.2) * on
    hold = np.clip((3.6 - x) / 0.9, 0, 1) * on
    storm = (band(d, 50, 450) * 0.8 + band(d, 450, 2200) * 0.4) * (0.7 + 0.3 * pulse(x, np.full(len(x), 17.0))) * hold
    cuts = band(d, 3500, 11000) * (rng.random(len(x)) > 0.86) * hold * 1.3
    return env(ring + boom * 1.5 + blast + storm + cuts, 0.03, 0.4)


ALL = [rasengan_charge, rasengan_hit, rasengan_burst, chidori, shuriken_spin, shuriken_burst]
for f in ALL:
    save(f.__name__, f())
with open('src/main/resources/assets/arcane_additions/sounds.json', 'w') as out:
    json.dump({f.__name__: {'sounds': ['arcane_additions:' + f.__name__]} for f in ALL}, out)
