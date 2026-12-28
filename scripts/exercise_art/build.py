"""Makes the drawings of all exercises: python3 build.py <folder>. Needs the repo talktofit-3d-exercises, see README.md."""
import sys, json, os
from man import *; from table import ROWS; import body
from concurrent.futures import ProcessPoolExecutor
OUT = sys.argv[1] if len(sys.argv) > 1 else '../out'
W, H, Z, COLS = 240, 250, 480, 5
HIT = {13: .43, 58: None, 111: .42, 112: .60, 113: None, 148: .41}   # when in the round the hit comes, for lifts that aren't there and back
FINE = .3   # how far a line may be off, in units of the drawing
PANEL = [(16, 52), (466, 40), (462, 436), (12, 428)]

def peak(n):
    h, b = clip(n); X = _pos(h, b); d = [np.abs(between(X, t) - X[0]).sum() for t in np.linspace(0, 1, 101)]; return np.argmax(d) / 100
def _pos(h, b): l = h['layout']; o, k = l['good']; return np.frombuffer(b[o:o + k], '<f4').reshape(-1, len(rig(h['rig'])[0]['joints']), 3, 4)[..., 3]
def depth(n): h, b = clip(n); o, k = h['layout']['depth']; return np.frombuffer(b[o:o + k], '<f4')

def paths(I, scale, ox, oy, fine=FINE):
    """The areas of a colour map as SVG paths: machine, body, helping muscles, main muscles."""
    out = []
    for tone, m in (('machine', I == 3), ('body', (I == 1) | (I == 2) | (I == 4)), ('helper', I == 4), ('muscle', I == 2)):
        if tone in ('helper', 'muscle') and not any(q['tone'] == 'body' for q in out): continue
        cs, hi = cv2.findContours(m.astype(np.uint8), cv2.RETR_CCOMP, cv2.CHAIN_APPROX_NONE); d = ''
        for i, c in enumerate(cs):
            area = cv2.contourArea(c) * scale * scale
            if area < (.35 if hi[0][i][3] < 0 else .25): continue
            p = cv2.approxPolyDP(c, .0 + fine / scale, True)[:, 0].astype(float) + .5
            if len(p) < 3: continue
            a2 = np.sum(p[:, 0] * np.roll(p[:, 1], -1) - np.roll(p[:, 0], -1) * p[:, 1]); hole = hi[0][i][3] >= 0
            if (a2 > 0) == hole: p = p[::-1]
            q = np.round((p * scale + [ox, oy]) * 10).astype(int); q = q[np.any(q != np.roll(q, 1, 0), axis=1)]
            if len(q) < 3: continue
            f = lambda v: ('%.1f' % (v / 10)).rstrip('0').rstrip('.').replace('-0.', '-.') if abs(v) >= 10 or v % 10 == 0 else ('-' if v < 0 else '') + '.%d' % abs(v)
            d += f'M{f(q[0][0])} {f(q[0][1])}l' + ' '.join(f'{f(x)} {f(y)}' for x, y in np.diff(q, axis=0)) + 'z'
        if d: out.append(dict(tone=tone, path=d))
    return out

def vector(scenes, cam, size, s, paint, fine=FINE):
    """Pictures of one camera: the lowest point stands on the floor, y = 0."""
    cam.fit(scenes, 1.0); w, h = cam.size; span = max(w / (W - 8), h / (H - 6)); cam.span = span * W * 1.10; res = []
    for sc, _ in scenes:
        I = draw(sc, cam, size, paint, s); S = I.shape[0]; k = W * 1.10 / S; oy = -(S / 2 * k) - h / span / 2 - 1; ox = -S / 2 * k
        x0 = int((-W / 2 - ox) / k); x1 = int((W / 2 - ox) / k); y1 = min(S, int(-oy / k)); m = I == 3; m[:, x0:x1] = False; I = I.copy(); I[m] = 0; I[y1:] = 0; res.append(paths(I, k, ox, oy, fine))
    return res

def one(job):
    key, r = job; n = r['clip']; plate = r.get('plate'); cycle = r['kind'] == 'cycle'; D = depth(n)
    if cycle: N = 30; ts = [float(D[int(i * len(D) / N)]) for i in range(N)]
    else: N = 20; p = peak(n); ts = list(np.linspace(0, p, N))
    scenes = [scene(n, t, plate) for t in ts]; hf = None; paint = body.paint_of(r)
    if r['id'] in HIT: y = np.array([wt[0][1] if wt else 0 for _, wt in scenes]); hf = round(HIT[r['id']] * N) if HIT[r['id']] else int(np.argmax(y > y.max() - .02))
    big = r['kind'] != 'calm'; cam = camera_of(r)
    # moving
    cam.fit(scenes, 1.05); fr = []; at = []
    for sc, wt in scenes:
        I = draw(sc, cam, Z, paint); fr.append(cv2.resize(np.stack([(I == 3) * 255, ((I == 2) | (I == 4)) * 255, ((I == 1) | (I == 4)) * 255], 2).astype(np.uint8), (Z, Z), interpolation=cv2.INTER_AREA) & 0xE0)
        at.append([[round(float(v)) for v in (*np.array(cam.px(q[None], Z))[:2, 0], .225 * cam.px(q[None], Z)[3][0])] for q in wt])
    sh = np.vstack([np.hstack(fr[k:k + COLS]) for k in range(0, N, COLS)]); cv2.imencode('.webp', sh, [cv2.IMWRITE_WEBP_QUALITY, 101])[1].tofile(f'{OUT}/exercise_motion/{key}.webp')
    meta = dict(kind=r['kind'], frames=N)
    if cycle: meta['seconds'] = round(len(D) / 30, 2)
    if hf is not None: meta['hit'] = hf
    if any(at) and big: meta['weights'] = at
    if r['word']:
        f = hf if hf is not None else 0 if r['kind'] in ('floor', 'drive') else N - 1; m = fr[f].sum(2) > 60; ww = 110 if len(r['word']) > 2 else 94
        best = min(((m[y - 44:y + 44, x - ww:x + ww].mean() + (.03 if y < 200 else 0), x, y) for x in (12 + ww + 4, 462 - ww - 4) for y in (104, 372)), key=lambda q: q[0]); meta['word'] = r['word']; meta['wordAt'] = [best[1], best[2]]
    # still
    a, b = (0, N - 1) if not cycle else (0, hf if hf is not None else int(np.argmax([np.abs(between(_pos(*clip(n)), t) - _pos(*clip(n))[0]).sum() for t in ts])))
    st, fi = vector([scenes[a], scenes[b]], camera_of(r), Z, 4, paint)
    main = 'start' if r['kind'] == 'floor' or (r['kind'] == 'drive' and any(w in n for w in ('press', 'push-up', 'dip'))) or 'dragon' in n else 'finish'
    tile, = vector([scenes[a if main == 'start' else b]], camera_of(r), 200, 7, paint, .5)
    return key, dict(main=main, start=st, finish=fi, tile=tile), meta

def muscle_map():
    """The man from the front and the back, and the place of every muscle on him. Units: 100 wide each, 200 high, the top left is 0."""
    name = 'body-grip-male'; T, own = body.skin(name); P = body.RG.Rig(name).rest; out = {}
    for side, az in (('front', 0), ('back', 180)):
        sc = [(P, T, np.ones(len(T), int))]; cam = Camera(az, 2, 30).fit([(sc, None)], 1.02); h = 196 / 200; S = 480 * 4; k = 200 * 1.0 / S
        man = draw(sc, cam, 480, np.ones(len(T), np.uint8), 4); o = -(200 - 100) / 2
        one = dict(body=next(q['path'] for q in paths(man, k, o, 0) if q['tone'] == 'body'), muscles={})
        for m in body.AREA:
            I = draw(sc, cam, 480, body.paint(name, [m], []), 4); I[I == 1] = 0; d = [q['path'] for q in paths(np.where(I == 2, 1, 0), k, o, 0) if q['tone'] == 'body']
            if d: one['muscles'][m] = d[0]
        out[side] = one
    return dict(width=100, height=200, **out)
def key_of(r): return r['clip'].removeprefix('z-') + ('-plate' if r.get('plate') else '') + ('-' + r['own'] if r.get('own') else '')
if __name__ == '__main__':
    os.makedirs(f'{OUT}/exercise_motion', exist_ok=True); jobs = {}
    for r in ROWS:
        k = key_of(r)
        if k in jobs: assert jobs[k]['kind'] == r['kind'] and body.uses(jobs[k]['id']) == body.uses(r['id']), (k, r)   # own=... in the table gives an exercise its own picture
        jobs.setdefault(k, r)
    with ProcessPoolExecutor(2) as p: R = list(p.map(one, jobs.items()))
    json.dump(muscle_map(), open(f'{OUT}/muscle_map.json', 'w'), separators=(',', ':'))
    ids = {str(r['id']): key_of(r) for r in ROWS}
    json.dump(dict(width=240, height=255, drawings={k: d for k, d, _ in R}, exercises=ids), open(f'{OUT}/exercise_drawings.json', 'w'), separators=(',', ':'))
    json.dump(dict(size=Z, columns=COLS, motions={k: m for k, _, m in R}), open(f'{OUT}/exercise_motion.json', 'w'), separators=(',', ':'), ensure_ascii=False)
    print(len(R), 'drawings', os.path.getsize(f'{OUT}/exercise_drawings.json') // 1024, 'KB lines', sum(os.path.getsize(f'{OUT}/exercise_motion/{f}') for f in os.listdir(f'{OUT}/exercise_motion')) // 1024, 'KB moving')
