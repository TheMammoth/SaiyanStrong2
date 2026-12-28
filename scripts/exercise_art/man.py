"""Draws the man of an exercise as a map of colours: 0 empty or an ink line, 1 man and weights, 2 main muscle, 3 machine, 4 helping muscle."""
import ctypes, json, os, struct
import cv2, numpy as np
from skimage.morphology import skeletonize
DATA = os.environ['TALKTOFIT'] + '/data/'
RAS = ctypes.CDLL(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'raster.so'))
CAT = {e['id']: e for e in json.load(open(DATA + 'catalog.json'))}
ptr = lambda x: x.ctypes.data_as(ctypes.c_void_p)
unit = lambda v: v / (np.linalg.norm(v) + 1e-12)

def _arr(b, l, k, t): o, n = l[k]; return np.frombuffer(b[o:o + n], t)
_c, _r, _e = {}, {}, {}
def clip(n):
    if n not in _c:
        b = open(f'{DATA}clips/{n}-male.bin', 'rb').read(); p = struct.unpack('<I', b[4:8])[0]; _c.clear(); _c[n] = json.loads(b[8:p].decode().rstrip(' \0')), b[p:]
    return _c[n]
def rig(n):
    if n not in _r:
        h = json.load(open(f'{DATA}rigs/{n}.json')); b = open(f'{DATA}rigs/{n}.bin', 'rb').read(); l = h['layout']; sp = _arr(b, l, 'spans', 'u1'); own = np.repeat(np.arange(len(sp)), sp); bones = _arr(b, l, 'bones', 'u1'); bind = _arr(b, l, 'bind', '<f4').reshape(-1, 4)
        main = np.zeros(len(sp), int); o = np.argsort(bind[:, 3], kind='stable'); main[own[o]] = bones[o]
        _r[n] = h, _arr(b, l, 'weld', '<u2'), _arr(b, l, 'indices', '<u2').reshape(-1, 3), own, bones, bind, len(sp), main
    return _r[n]
def equip(n):
    if n not in _e:
        h = json.load(open(f'{DATA}equipment/{n}.json')); b = open(f'{DATA}equipment/{n}.bin', 'rb').read(); l = h['layout']; _e[n] = _arr(b, l, 'positions', '<f4').reshape(-1, 3).astype(float), _arr(b, l, 'indices', '<u2').reshape(-1, 3).astype(int)
    return _e[n]
def turn(q, v):
    x, y, z, w = unit(np.array(q, float)); return v @ np.array([[1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)], [2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)], [2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)]]).T
def between(X, t): i = t * (len(X) - 1); a = int(i); f = i - a; return X[a] * (1 - f) + X[min(a + 1, len(X) - 1)] * f
def solid(kind, A, B, w, d):
    ax = unit(B - A); q = unit(np.cross(ax, [0, 0, 1.] if abs(ax[2]) < .9 else [1., 0, 0])); r = np.cross(ax, q); n = 4 if kind == 1 else 18; th = (np.arange(n) + (.5 if n == 4 else 0)) * 2 * np.pi / n; R = .7071 if n == 4 else .5
    ring = np.cos(th)[:, None] * q * max(w, .012) * R + np.sin(th)[:, None] * r * max(d or w, .012) * R; i = np.arange(n); j = (i + 1) % n; z = np.zeros(n - 2, int); cap = np.stack([z, i[1:-1], j[1:-1]], 1)
    return np.vstack([A + ring, B + ring]), np.vstack([np.stack([i, j, i + n], 1), np.stack([j, j + n, i + n], 1), cap, cap + n])

def scene(n, t, plate=None):
    """Everything in the picture: [(points, triangles, class)], the man first; and where the plates are."""
    h, b = clip(n); l = h['layout']; rh, weld, idx, own, bones, bind, ns, main = rig(h['rig']); J = rh['joints']; M = between(_arr(b, l, 'good', '<f4').reshape(-1, len(J), 3, 4), t)
    v = np.zeros((ns, 3)); np.add.at(v, own, np.einsum('nij,nj->ni', M[bones], bind)); c = [x // 3 for x in h['counts'][1:]]; mus = CAT[n]['muscles']; red = sum(m['share'] >= .8 for m in mus) or 1
    tri = weld[idx]; cls = np.ones(len(tri), int); f = _arr(b, l, 'faces', '<u2'); cls[f[:sum(c[:red])]] = 2; out = [(v, tri, cls)]; weights = []
    add = lambda vt, k: out.append((vt[0], vt[1], np.full(len(vt[1]), k)))
    if h.get('prop'):
        P = equip(h['prop'])
        if h.get('propJoints'): [add((P[0] @ M[J.index(g)][:, :3].T + M[J.index(g)][:, 3], P[1]), 1) for g in h['propJoints']]
        elif 'goodBar' in l:
            B = between(_arr(b, l, 'goodBar', '<f4').reshape(-1, 3), t); add((P[0] + B, P[1]), 1)
            if h['prop'] in ('bar', 'bar-heavy'): weights = [B + np.array([s * .78, 0, 0]) for s in (-1, 1)]
    for p in h.get('pieces') or []: P = equip(p[0]); add((turn(p[4:], P[0]) + p[1:4], P[1]), 3)
    if h.get('stationary'): add(equip(h['stationary']), 3)
    if h.get('rigid'):
        for nm, p in zip(h['rigid'], between(_arr(b, l, 'goodRigid', '<f4').reshape(-1, len(h['rigid']), 7), t)): P = equip(nm); add((turn(p[3:], P[0]) + p[:3], P[1]), 3)
    parts = h.get('parts') or []; mv = [p for p in parts if len(p) < 10]; W = iter(between(_arr(b, l, 'goodParts', '<f4').reshape(-1, len(mv), 6), t)) if mv else iter(())
    for p in parts:
        e = np.array(p[4:10], float) if len(p) >= 10 else next(W)
        if np.linalg.norm(e[3:] - e[:3]) > 1e-4 and p[0] != 2: add(solid(p[0], e[:3], e[3:], p[1], p[2]), 3)
    if plate:
        med = lambda j: np.median(v[main == J.index(j)], 0); q = (med('pelvis') + med('chest')) / 2 if plate == 'back' else med('pelvis'); near = v[np.hypot(v[:, 0] - q[0], v[:, 2] - q[2]) < .1]; A = np.array([q[0], near[:, 1].max() - .006, q[2]]); add(solid(0, A, A + [0, .05, 0], .42, .42), 1)
    return out, weights

class Camera:
    """az: 90 = from his left side, 0 = from the front. dist: metres, small = strong perspective."""
    def __init__(s, az, el, dist=2.4): a, e = np.radians(az), np.radians(el); s.f = np.array([np.sin(a)*np.cos(e), np.sin(e), np.cos(a)*np.cos(e)]); s.r = unit(np.cross([0, 1, 0], s.f)); s.u = np.cross(s.f, s.r); s.d = dist; s.c = np.array([0, .9, 0]); s.mid = np.zeros(2); s.span = 2.
    def flat(s, V): q = V - s.c; z = q @ s.f; w = s.d / np.maximum(s.d - z, .3); return (q @ s.r) * w, (q @ s.u) * w, z, w
    def fit(s, scenes, pad=1.05, machine=False):
        P = [];
        for sc, _ in scenes: P += [v[np.unique(t)] for v, t, c in sc if machine or c[0] != 3]
        P = np.vstack(P); s.c = (P.min(0) + P.max(0)) / 2; x, y, _, _ = s.flat(P); s.mid = np.array([(x.min()+x.max())/2, (y.min()+y.max())/2]); s.size = np.ptp(x), np.ptp(y); s.span = max(s.size) * pad; return s
    def px(s, V, S): x, y, z, w = s.flat(V); k = S / s.span; return S/2 + (x - s.mid[0])*k, S/2 - (y - s.mid[1])*k, z, w * k

SLIM, GROOVE = .7, (21, 11)   # how much thinner the lines get than the grooves are; a line starts where the skin bends this much (1/m) and goes on until that much
ell = lambda n: cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (int(n) | 1, int(n) | 1))
def big(m, area): n, lb, st, _ = cv2.connectedComponentsWithStats(m.astype(np.uint8), connectivity=8); ok = st[:, 4] > area; ok[0] = False; return ok[lb]
def patch(m, body, S):
    """A muscle without holes and crumbs."""
    m = cv2.morphologyEx((m & body).astype(np.uint8) * 255, cv2.MORPH_CLOSE, ell(S * .021)); edge = cv2.dilate((~body).astype(np.uint8), ell(5)) > 0; n, lb, st, _ = cv2.connectedComponentsWithStats(((m == 0) & body).astype(np.uint8))
    hole = st[:, 4] < (S * .055)**2; hole[0] = False; hole &= np.bincount(lb.ravel(), (edge & (lb > 0)).ravel(), minlength=n) < st[:, 4] * .12; m[hole[lb]] = 255
    return (cv2.GaussianBlur(big(m > 0, (S * .02)**2).astype(np.uint8) * 255, (0, 0), S * .005) > 120) & body

def draw(sc, cam, size, paint, s=3, gap=.03, slim=SLIM):
    """paint: class per triangle of the man, see body.py."""
    S = size * s; pts, face, tris, cls, part = [], [], [], [], []; o = 0
    for i, (v, t, c) in enumerate(sc):
        x, y, z, _ = cam.px(v, S); a = np.zeros((len(v), 3))
        if i == 0:
            f = np.cross(v[t[:, 1]] - v[t[:, 0]], v[t[:, 2]] - v[t[:, 0]]); n = np.zeros_like(v); [np.add.at(n, t[:, k], f) for k in range(3)]; n /= np.linalg.norm(n, axis=1, keepdims=True) + 1e-12; a = np.stack([n @ cam.r, n @ cam.u, n @ cam.f], 1); c = paint
        pts.append(np.stack([x, y, z], 1)); face.append(a); tris.append(t + o); cls.append(c); part.append(np.full(len(t), i)); o += len(v)
    P, A = (np.ascontiguousarray(np.vstack(q).astype(np.float32)) for q in (pts, face)); T = np.ascontiguousarray(np.vstack(tris).astype(np.int32)); C = np.concatenate(cls).astype(np.uint8); part = np.concatenate(part)
    D = np.full(S*S, -9., np.float32); I = np.zeros(S*S, np.uint8); J = np.full(S*S, -1, np.int32); O = np.zeros((S*S, 3), np.float32); RAS.ras(ptr(P), ptr(A), ptr(T), ptr(C), len(T), S, ptr(D), ptr(I), ptr(J), ptr(O)); D = D.reshape(S, S); I = I.reshape(S, S); O = O.reshape(S, S, 3); body = (J.reshape(S, S) >= 0) & (part[np.maximum(J, 0)].reshape(S, S) == 0)
    main = patch(I == 2, body, S); helps = patch(I == 4, body, S) & ~main; I[body] = 1; I[helps] = 4; I[main] = 2
    # Ink in the grooves between the muscles. One size for the man, however big he is in the picture: m = pixels of a metre.
    m = S / cam.span; W = body.astype(np.float32); g = max(1.2, .0055 * m); near = np.maximum(cv2.GaussianBlur(W, (0, 0), g), 1e-3); nx, ny = (cv2.GaussianBlur(O[..., k] * W, (0, 0), g) / near for k in (0, 1))
    bend = -(cv2.Sobel(nx, cv2.CV_32F, 1, 0, ksize=3) - cv2.Sobel(ny, cv2.CV_32F, 0, 1, ksize=3)) / 8 * m; bend[cv2.erode(body.astype(np.uint8), ell(max(3, .006 * m))) == 0] = 0
    n, lb = cv2.connectedComponents((bend > GROOVE[1]).astype(np.uint8), connectivity=8); keep = np.zeros(n, bool); keep[np.unique(lb[bend > GROOVE[0]])] = True; keep[0] = False
    ink = cv2.GaussianBlur(big(keep[lb], .02 * m * max(1.5, .004 * m)).astype(np.float32), (0, 0), max(.8, .0022 * m)) > .42
    if slim: ink &= (cv2.distanceTransform(ink.astype(np.uint8), cv2.DIST_L2, 5) > slim * .0042 * m) | (cv2.dilate(skeletonize(ink).astype(np.uint8), ell(max(3, .0036 * m))) > 0)
    I[ink & body] = 0
    j = ((cv2.dilate(D, ell(2*s + 1)) - D) > gap) & (I > 0); I[big(j, S * .09) & j] = 0
    return I
def color(I, size, day=False):
    pal = np.array([(255, 255, 255), (17, 17, 17), (48, 16, 240), (138, 148, 155), (160, 140, 255)] if day else [(22, 24, 26), (233, 242, 246), (68, 44, 255), (123, 135, 143), (163, 147, 255)], np.uint8); return cv2.resize(pal[I], (size, size), interpolation=cv2.INTER_AREA)
def auto(n):
    """The angle the makers chose for the exercise."""
    x, y, z = clip(n)[0]['camera']['from']; return np.degrees(np.arctan2(x, z)), np.degrees(np.arcsin(np.clip(y, -1, 1)))
def round_trip(n):
    """True when the way back is the way there, so half of it is enough."""
    h, b = clip(n); X = _arr(b, h['layout'], 'good', '<f4').reshape(-1, len(rig(h['rig'])[0]['joints']), 3, 4)[..., 3]; return all(np.abs(between(X, t) - between(X, 1 - t)).max() < .06 for t in (.12, .25, .38))
def camera_of(r):
    a, e = auto(r['clip']); a = a if a >= -20 else a % 360; return Camera(r.get('az', a), r.get('el', min(e, 14) - (12 if r['kind'] != 'calm' else 6)))
