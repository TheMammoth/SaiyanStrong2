"""Makes the lifter of the eight levels: python3 levels.py <folder>. Pictures without a background, 1536 × 1536 px = 256 × 256 units of the app's drawings; the middle of the picture is x = 0, his feet stand on y = 0 at 250 units from the top."""
import sys, os
import scipy.sparse as sp
import man; from man import *; import body; from table import ROWS
OUT = sys.argv[1] if len(sys.argv) > 1 else '../out'
UNITS, SIZE, SS = 256, 1536, 2; S = 439 * 7; U = S / UNITS   # U = pixels of a unit while drawing
r4 = next(r for r in ROWS if r['id'] == 4); CLIP = r4['clip']; RIG = clip(CLIP)[0]['rig']; T, own = body.skin(RIG); G = body.RG.Rig(RIG); N = len(G.rest); J = {j: i for i, j in enumerate(G.joints)}
E = np.vstack([T[:, [0, 1]], T[:, [1, 2]], T[:, [2, 0]]]); A = sp.coo_matrix((np.ones(len(E) * 2), (np.r_[E[:, 0], E[:, 1]], np.r_[E[:, 1], E[:, 0]])), (N, N)).tocsr(); A.data[:] = 1; NEXT = sp.diags(1 / np.maximum(np.asarray(A.sum(1)).ravel(), 1)) @ A
def blur(x, k):
    for _ in range(k): x = .5 * x + .5 * (NEXT @ x)
    return x
count = np.bincount(T.ravel(), minlength=N).clip(1)
def on_points(x): o = np.zeros(N); [np.add.at(o, T[:, k], x) for k in range(3)]; return o / count
OF = {m: blur(on_points(own[m]).clip(0, 1), 12) for m in own}
# Head, hands and feet keep their size.
SOFT = blur(1 - np.clip(1.3 * sum(G.weight[:, J[q]] for q in ('head', 'gripL', 'gripR', 'footL', 'footR', 'fore2L', 'fore2R')), 0, 1), 6)
def normals(v): f = np.cross(v[T[:, 1]] - v[T[:, 0]], v[T[:, 2]] - v[T[:, 0]]); n = np.zeros_like(v); [np.add.at(n, T[:, k], f) for k in range(3)]; return n
UPPER = ['Traps', 'Front Delts', 'Side Delts', 'Rear Delts', 'Chest', 'Lats', 'Upper Back', 'Biceps', 'Triceps', 'Forearms']; LOWER = ['Quads', 'Hamstrings', 'Calves', 'Glutes', 'Adductors']
def grown(v, upper, lower, core=0., fat=0., calm=0, more={}):
    """His muscles grow by this many metres. calm = how much of the detail is smoothed away."""
    g = {**{m: upper for m in UPPER}, **{m: lower for m in LOWER}, 'Core': core, 'Obliques': core, **more}; n = blur(normals(v), 8); n /= np.linalg.norm(n, axis=1, keepdims=True) + 1e-12
    d = fat * SOFT
    for m, x in g.items(): d = d + OF[m] * x * SOFT
    x = v + n * blur(d, 6)[:, None]
    return x * (1 - SOFT[:, None]) + blur(x, calm) * SOFT[:, None] if calm else x
SMALL = 0
PLANET = 16
# name, bar (see bar), how he grows, where ink begins and ends (see GROOVE), how thin it is
LEVELS = [('human', (1, 0.55, 0), dict(upper=-.006, lower=-.005, core=-.002, fat=.003, calm=34), (38, 24), .8), ('peak_human', (1, 1, 0), dict(upper=-.002, lower=-.001, core=-.003, calm=9), (26, 15), .75), ('enhanced_human', (2, 1, 0), dict(upper=.005, lower=.004, core=-.002), (21, 11), .7),
    ('superhuman', (3, 1, 0.01), dict(upper=.013, lower=.010, core=-.002, more={'Side Delts': .018, 'Lats': .018}), (19, 10), .6), ('titan', (4, 1, 0.03), dict(upper=.022, lower=.019, core=.006, more={'Side Delts': .028, 'Lats': .030, 'Traps': .03}), (18, 9), .45),
    ('mythic', (5, 1.04, 0.05), dict(upper=.029, lower=.025, core=.004, more={'Side Delts': .037, 'Lats': .042, 'Traps': .038, 'Chest': .032}), (17, 9), .45), ('planetary', (6, 1.08, 0.075), dict(upper=.037, lower=.032, core=.006, more={'Side Delts': .046, 'Lats': .054, 'Traps': .046, 'Chest': .040}), (16, 8), .4),
    ('cosmic', (7, 1.12, 0.1), dict(upper=.045, lower=.039, core=.008, more={'Side Delts': .056, 'Lats': .068, 'Traps': .055, 'Chest': .047}), (15, 8), .35)]
c = G.rest[T].mean(1) / G.h; SHORTS = (c[:, 1] < .545) & (c[:, 1] > .40) & (G.weight[T].mean(1)[:, [J[q] for q in ('pelvis', 'thighL', 'thighR')]].sum(1) > .6)
hexc = lambda h: np.array([int(h[i:i+2], 16) for i in (5, 3, 1)], np.float32)
ROW, COL = np.mgrid[:S, :S].astype(np.float32); X, Y = COL / U - UNITS / 2, ROW / U - 250

def bar(load, base):
    """load = plates on each side, how big they are, and how far the ends of the bar hang down (metres)."""
    plates, big, sag = load; v, t, k = base; v = v.copy(); r = np.hypot(v[:, 1] - 2.0471, v[:, 2] + .0175); disc = (np.abs(v[:, 0]) > .66) & (np.abs(v[:, 0]) < .80) & (r > .045); of = disc[t].any(1) & (np.abs(v[t][:, :, 0]) > .66).all(1)
    v[disc, 1] = 2.0471 + (v[disc, 1] - 2.0471) * big; v[disc, 2] = -.0175 + (v[disc, 2] + .0175) * big; out = [(v, t, k)]
    for i in range(1, plates): out.append((v + np.sign(v[:, :1]) * np.array([.052 * i, 0, 0]), t[of], k[of]))
    for j in range(SMALL):   # the ranks: one small plate more for II, two for III; two small ones are the big one of the next level
        w = v.copy(); w[:, 1] = 2.0471 + (w[:, 1] - 2.0471) * .62; w[:, 2] = -.0175 + (w[:, 2] + .0175) * .62; w[:, 0] += np.sign(w[:, 0]) * (.052 * (plates - 1) + .046 * (j + 1)); out.append((w, t[of], k[of]))
    hang = lambda q: q - np.array([0, 1, 0]) * (sag * (np.clip(np.abs(q[:, :1]) - .28, 0, None) / .82)**2)
    return [(hang(q), t, k) for q, t, k in out]
def noise(rg, k, oc=4):
    o = np.zeros((S, S), np.float32)
    for i in range(oc): o += cv2.resize(rg.random((int(k * 2**i) + 2,) * 2).astype(np.float32), (S, S), interpolation=cv2.INTER_CUBIC) / 2**i
    return o
wide = lambda m, u: cv2.dilate(m.astype(np.uint8), ell(2 * u * U + 1)) > 0
def dots(step, r): y = np.floor(Y / step); return ((X + (y % 2) * step / 2) % step - step / 2)**2 + (Y % step - step / 2)**2 < r * r

class Paper:
    def __init__(s): s.c = np.zeros((S, S, 3), np.float32); s.a = np.zeros((S, S), bool)
    def put(s, m, col): s.c[m] = col if np.ndim(col) < 3 else col[m]; s.a |= m
    def save(s, name):
        a = cv2.resize(s.a.astype(np.float32), (SIZE, SIZE), interpolation=cv2.INTER_AREA); c = cv2.resize(s.c * s.a[..., None], (SIZE, SIZE), interpolation=cv2.INTER_AREA) / np.maximum(a, 1e-3)[..., None]
        cv2.imwrite(f'{OUT}/levels/{name}.webp', np.dstack([c.clip(0, 255), a * 255]).round().astype(np.uint8), [cv2.IMWRITE_WEBP_QUALITY, 86])

def layers(i):
    _, load, grow, groove, slim = LEVELS[i]; sc, _ = scene(CLIP, .5); v = grown(sc[0][0], **grow); parts = [(v, T, sc[0][2])] + bar(load, sc[1])
    cam = Camera(0, -4, 6); cam.c = np.array([0, 1.1, 0]); cam.mid = np.zeros(2); cam.span = 2.62; big = grown(sc[0][0], **LEVELS[7][2]); _, y, _, _ = cam.flat(v); cam.mid[1] = y.min() - (250 - UNITS / 2) / UNITS * -cam.span
    man.GROOVE = groove; I = draw(parts, cam, 439, np.ones(len(T), np.uint8), s=7, slim=slim)
    n = normals(v); n /= np.linalg.norm(n, axis=1, keepdims=True) + 1e-12; P, F, K, C = [], [], [], []; o = 0
    for k, (q, t, _) in enumerate(parts): x, y, z, _ = cam.px(q, S); P.append(np.stack([x, y, z], 1)); F.append(np.stack([n @ cam.r, n @ cam.u, n @ cam.f], 1) if k == 0 else np.zeros((len(q), 3))); K.append(t + o); C.append(np.where(SHORTS, 3, 1) if k == 0 else np.full(len(t), 2)); o += len(q)
    P, F = (np.ascontiguousarray(np.vstack(q).astype(np.float32)) for q in (P, F)); K = np.ascontiguousarray(np.vstack(K).astype(np.int32)); C = np.concatenate(C).astype(np.uint8); D = np.full(S*S, -9., np.float32); M = np.zeros(S*S, np.uint8); Q = np.full(S*S, -1, np.int32); O = np.zeros((S*S, 3), np.float32)
    RAS.ras(ptr(P), ptr(F), ptr(K), ptr(C), len(K), S, ptr(D), ptr(M), ptr(Q), ptr(O)); M = M.reshape(S, S); O = O.reshape(S, S, 3); skin = (M == 1) | (M == 3); iron = M == 2
    head = v[G.weight[:, J['head']] > .8]; hx, hy, _, _ = cam.px(np.array([[0, head[:, 1].max(), 0.]]), S)
    return dict(skin=skin, iron=iron, ink=skin & (I == 0), iron_ink=iron & (I == 0), light=cv2.GaussianBlur(O @ np.array([-.45, .6, .66], np.float32), (0, 0), .7 * U), shorts=(cv2.GaussianBlur((M == 3).astype(np.float32), (0, 0), 1.7 * U) > .5) & skin, top=(hx[0] / U - UNITS / 2, hy[0] / U - 250))

def shape(*p): m = np.zeros((S, S), np.uint8); cv2.fillPoly(m, [np.round((np.array(p) + [UNITS / 2, 250]) * U).astype(np.int32)], 1); return m > 0
def cloak(l):
    """The cape hangs from his shoulders, behind him."""
    sh = shape((-30, -150), (30, -150), (48, -100), (64, -48), (82, -6), (62, -13), (50, 3), (34, -9), (16, 3), (0, -9), (-16, 3), (-34, -9), (-50, 3), (-62, -13), (-82, -6), (-64, -48), (-48, -100))
    fold = np.zeros((S, S), np.uint8)
    for a, b in ((38, 58), (34, 42), (-38, -58), (-34, -42)): cv2.line(fold, (int((a + UNITS / 2) * U), int(140 * U)), (int((b + UNITS / 2) * U), int(236 * U)), 1, int(2.4 * U))
    return sh, (fold > 0) & sh
def bolts(u):
    m = np.zeros((S, S), np.uint8)
    for x, y, a, n in ((-104, -128, 1.2, 62), (102, -138, 1.9, 66), (-100, -66, .9, 34), (102, -60, 2.2, 32)):
        q = [(x, y)] + [(x + np.cos(a) * n * i / 4 - np.sin(a) * o, y + np.sin(a) * n * i / 4 + np.cos(a) * o) for i in range(1, 5) for o in [0 if i == 4 else (1 if i % 2 else -1) * n / 4 * .42]]
        cv2.polylines(m, [np.round((np.array(q) + [UNITS / 2, 250]) * U).astype(np.int32)], False, 1, int(u * U))
    return m > 0
def eyes(l): x, y = l['top']; y += 12.2; return (shape((x - 1.6, y + 1.2), (x - 6.6, y - 1.6), (x - 5.6, y + 1.7)) | shape((x + 1.6, y + 1.2), (x + 6.6, y - 1.6), (x + 5.6, y + 1.7))) & l['skin']

def paint(i, night=True):
    l = layers(i); p = Paper(); rg = np.random.default_rng(3); skin, iron, ink, li = l['skin'], l['iron'], l['ink'], l['light']; whole = skin | iron; lines = ink | l['iron_ink']; near = lambda u: wide(ink, u) & skin
    BLACK, WHITE = hexc('#111111'), hexc('#ffffff'); INK, PANEL, MUTED = (hexc('#f6f2e9'), hexc('#1a1816'), hexc('#c9c2b4')) if night else (hexc('#111111'), hexc('#ffffff'), hexc('#55514a'))
    if i == 0:   # pencil
        p.put(whole, PANEL * .9 + MUTED * .1); p.put(((X * .87 + Y * .5) % 4.6 < .5) & skin & (li < .6), PANEL * .5 + MUTED * .5); p.put(l['shorts'], PANEL * .68 + MUTED * .32); edge = whole & ~(cv2.erode(whole.astype(np.uint8), ell(2.1 * U)) > 0)
        p.put(edge | (lines & ~l['shorts']) | (wide(l['shorts'], .5) & skin & ~l['shorts']) | (wide(skin, .5) & iron), MUTED)
    elif i == 1:   # ink
        p.put(wide(whole, 1.6), PANEL); p.put(whole, INK); p.put(lines | (wide(skin, .7) & iron), PANEL); sh = l['shorts']; p.put(sh, PANEL * .5 if night else PANEL); inner = cv2.erode(sh.astype(np.uint8), ell(2.2 * U)) > 0; p.put(sh & ~inner, INK); p.put(wide(sh, .8) & skin & ~sh, PANEL)
        if not night: p.put(inner, hexc('#d9d4ca'))
    elif i == 2:   # solid, with shade
        p.put(wide(whole, 2.6), PANEL); p.put(whole, INK); p.put(skin & (li < .2), INK * .8 + PANEL * .2 if night else INK * .74 + PANEL * .26); p.put(lines | (wide(skin, .7) & iron), PANEL)
    else:
        out, hot = {3: (WHITE, None), 4: (WHITE, None), 5: (hexc('#fff3c4'), None), 6: (WHITE, None), 7: (hexc('#ff5fb4'), 1)}[i]
        if hot: p.put(wide(whole, 6), hexc('#7a2bd8'))
        if i == 3: sh, fold = cloak(l); p.put(wide(sh, 1.6), BLACK); p.put(sh, hexc('#d8001f')); p.put(fold, hexc('#8d0014')); p.put(bolts(8), BLACK); p.put(bolts(3.6), WHITE)
        p.put(wide(whole, 4), out); p.put(wide(whole, 1.5), WHITE if hot else BLACK)
        if i == 3:
            p.put(skin, hexc('#1976d8')); p.put(skin & (li < .42) & dots(5, 1.5), hexc('#0f4fa0')); p.put(skin & (li > .86), hexc('#4fa6f5')); p.put(near(.75), hexc('#ffe98a')); p.put(ink, hexc('#fffdf0')); p.put(eyes(l), hexc('#fffdf0'))
        if i == 4:
            at = rg.random((520, 2)) * S; k = 6; small = S // k + 1; g = np.stack(np.meshgrid(np.arange(small), np.arange(small)), -1).reshape(-1, 2) * k
            from scipy.spatial import cKDTree
            near2, which = cKDTree(at).query(g, 2); cell = cv2.resize(which[:, 0].reshape(small, small).astype(np.float32), (S, S), interpolation=cv2.INTER_NEAREST).astype(int); seam = cv2.resize((near2[:, 1] - near2[:, 0]).reshape(small, small).astype(np.float32), (S, S)) < .55 * U
            stone = np.stack([hexc(q) for q in ('#a9a398', '#8f897f', '#7a746b', '#bdb7ab')])[rg.integers(0, 4, 520)][cell] * np.clip(.62 + .5 * li, .45, 1.12)[..., None]; p.put(skin, stone); p.put(skin & seam, hexc('#5d5850')); p.put(near(1.), hexc('#c43c0a')); p.put(near(.45), hexc('#ff7a14')); p.put(ink, hexc('#ffd24a')); p.put(wide(eyes(l), .8) & skin, hexc('#ff5a14')); p.put(eyes(l), hexc('#ffd21f'))
        if i == 5:
            p.put(skin, hexc('#ffc61a')); p.put(skin & (li < .35), hexc('#d98a00')); p.put(skin & (li > .9), hexc('#fff6cf')); p.put(ink, hexc('#7a4300')); p.put(eyes(l), WHITE); x, y = l['top']; y += 5
            crown = shape(*[(x + a, y + b) for a, b in ((-12, 0), (-15, -16), (-7.5, -8.5), (0, -20), (7.5, -8.5), (15, -16), (12, 0))]); p.put(wide(crown, 2.4), BLACK); p.put(crown, hexc('#fff3c4')); p.put(crown & (Y > y - 3.4), hexc('#e9b52a'))
        if i == 6:
            rg = np.random.default_rng(PLANET); q = noise(rg, 9); land = q > np.quantile(q[skin], .56); p.put(skin, hexc('#1c86e0')); p.put(skin & (li < .4), hexc('#1468b8')); p.put(skin & land, hexc('#3fae49')); p.put(skin & land & (li < .4), hexc('#0b6a3a')); q = noise(rg, 11); p.put(skin & (q > np.quantile(q[skin], .92)), WHITE); p.put(ink, hexc('#072b52')); p.put(eyes(l), WHITE)
        if i == 7:
            p.put(skin, hexc('#150a52') + np.clip(li, 0, 1)[..., None] * np.array([70, 15, 40], np.float32)); q = noise(rg, 8); p.put(skin & (q > np.quantile(q[skin], .8)), hexc('#6b2bd0')); st = np.zeros((S, S), np.uint8)
            for _ in range(560): cv2.circle(st, tuple(int(k) for k in rg.random(2) * S), int(rg.uniform(.18, .75) * U), 1, -1)
            p.put(skin & (st > 0), WHITE); p.put(near(.8), hexc('#ff5fb4')); p.put(ink, hexc('#fff0fb')); p.put(eyes(l), WHITE)
        p.put(wide(skin, .8) & iron, WHITE); p.put(iron & ~(wide(skin, .8)), hexc('#0d0630') if i == 7 else BLACK); p.put(l['iron_ink'], WHITE)
    return p

if __name__ == '__main__':
    os.makedirs(f'{OUT}/levels', exist_ok=True)
    for i, L in enumerate(LEVELS):
        if len(sys.argv) > 2 and str(i) not in sys.argv[2:]: continue
        for SMALL in range(1 if i == 7 else 3):
            end = ['', '_2', '_3'][SMALL]
            if i < 3: paint(i).save(L[0] + end + '_night'); paint(i, False).save(L[0] + end + '_day')
            else: paint(i).save(L[0] + end)
