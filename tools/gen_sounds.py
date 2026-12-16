"""Genera los sonidos .ogg del mod (síntesis con numpy) + recorta los audios del usuario."""
import os
import subprocess
import sys

import numpy as np
from scipy.signal import butter, sosfilt

SR = 44100
OUT = sys.argv[1]
UP = sys.argv[2]
os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(7)


def t(d):
    return np.arange(int(SR * d)) / SR


def env(n, a=0.01, r=0.3, shape=2.0):
    x = np.ones(n)
    na = max(1, int(a * SR))
    x[:na] = np.linspace(0, 1, na)
    tail = np.linspace(1, 0, n - na) ** shape
    x[na:] *= tail
    return x


def lp(x, f, o=4):
    return sosfilt(butter(o, f, 'low', fs=SR, output='sos'), x)


def hp(x, f, o=4):
    return sosfilt(butter(o, f, 'high', fs=SR, output='sos'), x)


def bp(x, lo, hi, o=3):
    return sosfilt(butter(o, [lo, hi], 'band', fs=SR, output='sos'), x)


def noise(d):
    return rng.standard_normal(int(SR * d))


def bell(f, d, decay=3.0, partials=((1, 1), (2.76, .45), (5.4, .25), (8.93, .12))):
    tt = t(d)
    s = sum(a * np.sin(2 * np.pi * f * m * tt) * np.exp(-tt * decay * (1 + m * .35)) for m, a in partials)
    s[:40] *= np.linspace(0, 1, 40)
    return s


def reverb(x, d=1.2, mix=.35):
    n = int(SR * d)
    ir = rng.standard_normal(n) * np.exp(-np.linspace(0, 7, n))
    ir = lp(ir, 6000)
    wet = np.fft.irfft(np.fft.rfft(x, len(x) + n) * np.fft.rfft(ir, len(x) + n), len(x) + n)
    out = np.concatenate([x, np.zeros(n)])
    wet = wet / (np.max(np.abs(wet)) + 1e-9) * np.max(np.abs(x))
    return out * (1 - mix) + wet * mix


def pad(x, d):
    n = int(SR * d)
    return np.concatenate([x, np.zeros(max(0, n - len(x)))])[:max(n, len(x))]


def mix(*parts):
    n = max(len(p) for p in parts)
    return sum(pad(p, n / SR) for p in parts)


def save(name, x, gain=0.9):
    x = np.asarray(x, dtype=np.float64)
    x = x - np.mean(x)
    x = x / (np.max(np.abs(x)) + 1e-9) * gain
    fade = min(len(x), 400)
    x[-fade:] *= np.linspace(1, 0, fade)
    raw = os.path.join(OUT, name + '.raw')
    (x.astype(np.float32)).tofile(raw)
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', raw,
                    '-c:a', 'libvorbis', '-q:a', '6', os.path.join(OUT, name + '.ogg')], check=True)
    os.remove(raw)


def sweep_tone(f0, f1, d, wave='sin'):
    tt = t(d)
    f = np.geomspace(f0, f1, len(tt))
    ph = 2 * np.pi * np.cumsum(f) / SR
    return np.sin(ph) if wave == 'sin' else np.sign(np.sin(ph)) * .5


# ---------------------------------------------------------------- rueda
d = 0.9
sh = bp(noise(d), 2500, 9000) * np.linspace(0, 1, int(SR * d)) ** 2 * env(int(SR * d), .6, .3)
chord = sum(bell(f, d, 4) for f in (880, 1318.5, 1760))
save('wheel_open', reverb(mix(sh * .5, sweep_tone(300, 1500, d) * env(int(SR * d), .5, .4) * .25, chord * np.linspace(0, 1, int(SR * d)) * .5), .8, .4))

save('wheel_tick', mix(bell(2637, .12, 30) * .8, hp(noise(.02), 4000) * .3), .6)

d = 1.2
save('wheel_select', reverb(mix(*(bell(f, d, 3.5) * (1 - i * .15) for i, f in enumerate((1046.5, 1318.5, 1568, 2093)))), 1.0, .4))

d = .35
save('spell_deny', lp(sweep_tone(220, 140, d, 'sq'), 1800) * env(int(SR * d), .005, .3, 1.5), .6)

# ---------------------------------------------------------------- aprender hechizo (libro)
d = 2.6
tt = t(d)
pad_ = sum(np.sin(2 * np.pi * f * tt + np.sin(2 * np.pi * 5 * tt) * .3) for f in (261.6, 329.6, 392, 523.3, 659.3))
pad_ *= env(len(tt), .4, 1, 1.5)
sparkle = np.zeros(len(tt))
for k in range(18):
    st = int(rng.uniform(.0, 1.6) * SR)
    b = bell(rng.choice([1568, 2093, 2637, 3136]), .6, 6) * rng.uniform(.2, .5)
    sparkle[st:st + len(b)] += b[:len(sparkle) - st]
rise = bp(noise(d), 1500, 7000) * np.sin(np.pi * np.clip(tt / 1.2, 0, 1)) * .3
save('spell_learn', reverb(mix(pad_ * .25, sparkle, rise), 1.8, .45))

# ---------------------------------------------------------------- sanación
d = 2.4
tt = t(d)
choir = np.zeros(len(tt))
for f in (220, 277.2, 329.6, 440, 554.4, 659.3):
    for det in (-1.5, 0, 1.6):
        choir += np.sin(2 * np.pi * (f + det) * tt + np.sin(2 * np.pi * 4.5 * tt) * .2)
choir = lp(choir, 2500) * env(len(tt), .25, 1, 1.3)
chimes = np.zeros(len(tt))
for k, f in enumerate((1760, 2217, 2637, 3520, 2637, 2217)):
    st = int((.05 + k * .12) * SR)
    b = bell(f, 1.0, 4) * .5
    chimes[st:st + len(b)] += b[:len(chimes) - st]
save('heal_cast', reverb(mix(choir * .2, chimes), 1.6, .45))

# ---------------------------------------------------------------- fuego
d = 1.4
roar = lp(noise(d), 900) * (.6 + .4 * np.sin(2 * np.pi * 7 * t(d)))
crackle = np.zeros(int(SR * d))
for k in range(70):
    st = int(rng.uniform(0, d - .02) * SR)
    crackle[st:st + 60] += rng.standard_normal(60) * np.exp(-np.arange(60) / 10) * rng.uniform(.3, 1)
save('fire_charge', mix(roar * env(int(SR * d), .3, .5, 1), hp(crackle, 2000) * .7))

d = .9
wh = bp(noise(d), 300, 3000) * np.sin(np.pi * np.clip(t(d) / d, 0, 1)) ** 1.5
save('fire_launch', mix(wh, lp(noise(d), 200) * env(int(SR * d), .02, .5) * .8))

d = 3.0
boom = lp(noise(d), 160, 6) * env(int(SR * d), .005, 1, 2.5) * 3
sub = sweep_tone(90, 32, d) * env(int(SR * d), .003, 1, 2) * 1.2
mid = bp(noise(d), 200, 2500) * env(int(SR * d), .002, 1, 4)
crk = np.zeros(int(SR * d))
for k in range(160):
    st = int(rng.uniform(.1, d - .05) * SR)
    crk[st:st + 80] += rng.standard_normal(80) * np.exp(-np.arange(80) / 12) * rng.uniform(.2, .8) * (1 - st / (SR * d))
save('fire_explode', np.tanh(mix(boom, sub, mid * .7, hp(crk, 2500) * .6) * 1.5))

# ---------------------------------------------------------------- hielo
d = 1.3
tt = t(d)
frost = hp(noise(d), 5000) * env(len(tt), .2, 1, 2) * .4
cr = np.zeros(len(tt))
for k in range(25):
    st = int(rng.uniform(0, .5) * SR)
    b = bell(rng.uniform(2500, 6000), .25, 25, ((1, 1), (2.3, .6), (4.1, .3)))
    cr[st:st + len(b)] += b[:len(cr) - st] * rng.uniform(.3, 1)
save('ice_cast', reverb(mix(frost, cr * .6, bell(1975, d, 2.5) * .4), 1.2, .35))

d = .5
crack = hp(noise(d), 1500) * env(int(SR * d), .001, 1, 6)
save('ice_spike', mix(crack, bell(3200, d, 14, ((1, 1), (1.7, .7), (3.3, .4))) * .5, lp(noise(d), 300) * env(int(SR * d), .001, 1, 5) * .8))

d = 1.0
sh_ = np.zeros(int(SR * d))
for k in range(60):
    st = int(rng.uniform(0, .5) * SR)
    b = bell(rng.uniform(3000, 8000), .3, 18, ((1, 1), (2.7, .5)))
    sh_[st:st + len(b)] += b[:len(sh_) - st] * rng.uniform(.2, 1)
save('ice_shatter', mix(sh_, hp(noise(d), 3000) * env(int(SR * d), .001, 1, 4) * .6))

# ---------------------------------------------------------------- tierra
d = 1.8
rum = lp(noise(d), 120, 6) * (0.7 + 0.3 * np.sin(2 * np.pi * 11 * t(d))) * env(int(SR * d), .15, 1, 1.2) * 4
grit = bp(noise(d), 300, 1500) * env(int(SR * d), .05, 1, 2) * .5
save('earth_rumble', np.tanh(mix(rum, grit) * 1.4))

d = 1.2
tt = t(d)
f = 60 + 160 * (tt / d)
ph = 2 * np.pi * np.cumsum(f) / SR
whirr = bp(noise(d), 200, 2500) * (.5 + .5 * np.sin(ph * 2))
save('earth_spin', mix(whirr * env(len(tt), .2, .3, 1), np.sin(ph) * .3 * env(len(tt), .2, .3, 1)))

d = 1.0
save('earth_launch', np.tanh(mix(bp(noise(d), 150, 4000) * env(int(SR * d), .005, 1, 2.5) * 1.5,
                                 sweep_tone(120, 40, d) * env(int(SR * d), .002, 1, 2)) * 1.3))

# ---------------------------------------------------------------- impacto genérico (impact frame)
d = 1.6
imp = mix(lp(noise(d), 200, 6) * env(int(SR * d), .001, 1, 3) * 3, sweep_tone(140, 35, d) * env(int(SR * d), .001, 1, 2),
          hp(noise(d), 3000) * env(int(SR * d), .0005, 1, 12) * .8)
save('impact_hit', np.tanh(imp * 1.8))

# ---------------------------------------------------------------- tormenta
d = 2.5
tt = t(d)
drone = sum(np.sin(2 * np.pi * f * tt + np.sin(2 * np.pi * .7 * tt) * 2) for f in (55, 82.4, 110.5))
drone = lp(drone, 400) * env(len(tt), .5, 1, 1)
zap = np.zeros(len(tt))
for k in range(40):
    st = int(rng.uniform(0, d - .1) * SR)
    n_ = int(rng.uniform(.01, .05) * SR)
    zap[st:st + n_] += hp(rng.standard_normal(n_), 2500) * rng.uniform(.2, .8)
save('storm_charge', mix(drone * .5, zap * .6, lp(noise(d), 500) * .15))


# ---------------------------------------------------------------- audios del usuario
def cut(src, dst, start, dur=None, mono=False):
    cmd = ['ffmpeg', '-loglevel', 'error', '-y', '-ss', str(start), '-i', os.path.join(UP, src)]
    if dur:
        cmd += ['-t', str(dur)]
    cmd += ['-vn', '-af', 'afade=t=in:d=0.03', '-ar', '44100']
    if mono:
        cmd += ['-ac', '1']
    cmd += ['-c:a', 'libvorbis', '-q:a', '6', os.path.join(OUT, dst + '.ogg')]
    subprocess.run(cmd, check=True)


# Crimson Moon -> impact frame de la Tormenta (se quita el silencio inicial)
cut('HD_-_Anime_Crimson_Moon_Sound_Effect__0H5TRpkK3Cg_.mp3', 'storm_impact', 0.10)
# Megumin Explosion -> solo la explosión, que empieza después del segundo 7
cut('Megumin_Explosion__Sound_Redesign___7gmDImsOTAg_.mp3', 'storm_explosion', 7.10)
print('ok')
