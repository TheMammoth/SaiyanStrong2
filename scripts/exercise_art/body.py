"""Which part of the skin belongs to which muscle, and which muscles an exercise uses (the app's own list, so picture and hard sets agree)."""
import json, os, sys
import numpy as np, scipy.sparse as sp
from man import CAT, clip
sys.path.insert(0, os.environ['TALKTOFIT'] + '/motions')
import muscles as MU, rig as RG
HERE = os.path.dirname(os.path.abspath(__file__))
APP = os.environ.get('MECHANICS', os.path.join(HERE, '../../app/src/main/assets/exercise_mechanics.json'))
USES = {e['id']: e['muscles'] for e in json.load(open(APP, encoding='utf-8'))}
AREA = {m: m.replace('_', ' ').title() for e in USES.values() for m in e}; AREA['ABS'] = 'Core'
_s = {}

def skin(name):
    """Triangles of a body, and per muscle how much each of them belongs to it (0 to 1). The borders are pulled into the grooves between the muscles."""
    if name in _s: return _s[name]
    g = RG.Rig(name); T = g.tri; P = g.rest; n = np.cross(P[T[:, 1]] - P[T[:, 0]], P[T[:, 2]] - P[T[:, 0]]); n /= np.linalg.norm(n, axis=1, keepdims=True) + 1e-12; c = P[T].mean(1)
    E = np.sort(np.vstack([T[:, [0, 1]], T[:, [1, 2]], T[:, [2, 0]]]), 1); F = np.tile(np.arange(len(T)), 3); key = E[:, 0].astype(np.int64) * len(P) + E[:, 1]; o = np.argsort(key, kind='stable'); k = key[o]
    s = np.nonzero(k[1:] == k[:-1])[0]; a, b = F[o[s]], F[o[s + 1]]; m = len(T); both = lambda w: sp.coo_matrix((np.r_[w, w], (np.r_[a, b], np.r_[b, a])), (m, m)).tocsr(); G = both(np.ones(len(a))); N = n
    for _ in range(3): N = N + G @ N; N = N / (np.linalg.norm(N, axis=1, keepdims=True) + 1e-12)
    d = c[b] - c[a]; L = np.linalg.norm(d, axis=1) + 1e-9; groove = np.einsum('ij,ij->i', N[a] - N[b], d) / L / L; W = both(np.exp(-np.clip(groove, 0, None) / 12)); W = sp.diags(1 / np.maximum(np.asarray(W.sum(1)).ravel(), 1e-9)) @ W; out = {}
    areas = MU.areas(g)
    # The shoulder is one cap, split by the angle around the arm (90 = front, 0 = outside, -90 = back), or the side can hardly be seen.
    turn = np.zeros(m); cap = areas['Front Delts'] | areas['Side Delts'] | areas['Rear Delts']
    for sign, k in ((-1, 'L'), (1, 'R')):
        half = c[:, 0] * sign > 0; at = g.at['shoulder' + k]; arm = g.at['elbow' + k] - at; arm = arm / np.linalg.norm(arm); q = c[half] - at; r = q - np.outer(q @ arm, arm); way = np.array([sign, 0, 0.]) - arm * arm[0] * sign
        turn[half] = np.degrees(np.arctan2(r[:, 2], r @ (way / np.linalg.norm(way))))
    parts = {'Front Delts': turn > 58, 'Side Delts': (turn <= 58) & (turn >= -52), 'Rear Delts': turn < -52}; areas = {q: x for q, x in areas.items() if q not in parts}; areas['Cap'] = cap
    for q, mask in areas.items():
        x = y = mask.astype(float)
        for _ in range(160): y = .985 * (W @ y) + .015 * x
        out[q] = y
    whole = out.pop('Cap'); out.update({q: whole * x for q, x in parts.items()})
    _s[name] = T, out; return _s[name]

def paint(rig, main, helpers):
    """Class per triangle of the skin: 1 body, 2 main muscle, 4 helping muscle."""
    T, own = skin(rig); c = np.ones(len(T), np.uint8); best = np.full(len(T), .5)
    for names, k in ((helpers, 4), (main, 2)):
        if k == 2: best = np.minimum(best, .5)
        b = np.full(len(T), .5)
        for m in names: u = own[AREA[m]] > b; c[u] = k; b[u] = own[AREA[m]][u]
    return c
def uses(i): u = USES[i]; return [m for m, w in u.items() if w >= 1], [m for m, w in u.items() if w < 1]
def paint_of(r): return paint(clip(r['clip'])[0]['rig'], *uses(r['id']))
