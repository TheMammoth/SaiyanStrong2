"""A small plate slides onto the bar: a short scrape, iron on iron, a dull knock. python3 plate_on.py <folder>"""
import sys, wave
import numpy as np
sr = 44100; L = int(sr * .75); t = np.arange(L) / sr; rg = np.random.default_rng(4); hit = .11; u = np.clip(t - hit, 0, None); on = t >= hit
y = np.zeros(L)
for f, a, d in ((412, .5, 9), (683, .45, 11), (1118, .5, 13), (1640, .32, 17), (2390, .28, 22), (3310, .16, 30)): y += on * a * np.sin(2 * np.pi * f * u) * np.exp(-u * d)
y += on * .9 * np.sin(2 * np.pi * (88 * u + 2.2 * (1 - np.exp(-u * 40)))) * np.exp(-u * 17)
n = rg.normal(size=L); n = n - np.convolve(n, np.ones(9) / 9, 'same'); y += .5 * on * n * np.exp(-u * 160) + .05 * n * (t < hit) * (t / hit)**2
v = u - .055; y += .3 * (v > 0) * np.sin(2 * np.pi * 930 * v) * np.exp(-np.clip(v, 0, None) * 28)   # it bounces once
y = np.tanh(1.3 * y); y *= .62 / np.abs(y).max(); y[-2000:] *= np.linspace(1, 0, 2000)
w = wave.open(sys.argv[1] + '/plate_on.wav', 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(sr); w.writeframes((y * 32767).astype(np.int16).tobytes())
