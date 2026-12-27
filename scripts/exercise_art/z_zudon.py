"""Movements made for ZUDON, with the same tools."""
from lib import *
import numpy as np
from sets.a_squat import UP_, SIDES_
from sets.h_press import push, OHP, STAND, SPLIT, SP, IN, two, CK, bar_ohp
from sets.j_arms import curl, c, U, over, SW, BI, KB
from sets.i_raise import landmine, LMS
from sets.f_bench import fly, bar_press, CH, FLY
from sets.m_core import floor, FEET, HEAD, matf, sidep, eplank, ep, captain
from sets.p_straps import slope
from gear import FRAME, STEEL, PAD, DARK, RUBBER, WOOD
Z_ = lambda e: ALL[-1].update(e)
OHPB = [dict(OHP[0]), {**OHP[0], 'drop': .075, 'lean': 3}, dict(OHP[1])]
push('Z Push Press', OHPB, 'bar', arm='bar', barf='front2', base={'gw': .152})
curl('Z EZ Bar Curl', keys=c(*U, (.16, 0, -1), (.16, 0, -1), tw=(14, 14)), prop='ez')
over('Z Barbell Overhead Tricep', None, tw=172, base={**SW, 'lean': 0, 'u': (.02, 1, .10)}, prop='ez', root='bal')
# double cable curl, hands at the height of the shoulders
curl('Z High Cable Curl', keys=[dict(u=(1, .03, .10), el=(0, -1, 0), eb=10, tw=2), dict(u=(1, .10, .10), el=(0, -1, 0), eb=125, tw=2)], base={**SPLIT}, prop=None, root='high', gear=two(1.62, x=1.35), camera=(.4, .2, 1))
ex('Z Landmine Twist', 'ob co.9 fd.5', [dict(h=(-.14, .06, .50), twist=0), dict(hL=(.16, -.26, .42), hR=(-.44, -.26, .42), twist=32, look=-10), dict(h=(-.14, .06, .50), twist=0), dict(hR=(.16, -.26, .42), hL=(-.44, -.26, .42), twist=-32, look=10)], 4.4, [0, .25, .5, .75], {**LMS, 'fzR': 0, 'fzL': 0, 'fpL': 0, 'fw': .13, 'th': (.2, 1, .3), 'el': (.9, -.6, .1)}, arm='ik', root='high', rig='grip', gear=landmine(), camera=(1, .22, .8), flow=True)
floor('Z Oblique Crunch', 'ob co.7', [dict(bend=0), dict(bend=36, lean=-85, twist=30, nod=10)], 2.8, REP, {**FEET, **HEAD})
fly('Z Incline Cable Fly', 'ch fd.7', a=30, prop=None, held=None, rig='grip', gear=ALL_CABLES if 'ALL_CABLES' in globals() else next(e for e in ALL if e['name'] == 'Cable Bench Chest Fly')['gear'])
bar_press('Z Pin Press', CH)
_g = ALL[-1]['gear']
def pins(g, old=_g):
    old(g); y = min(b[1] for b in g.bars) - .028; z = g.bars[len(g.bars) // 2][2]
    for s in (-1, 1): [g.beam([s * .58, 0, z + d], [s * .58, 1.75, z + d], .06) for d in (-.32, .32)]; g.beam([s * .58, y - .02, z - .36], [s * .58, y - .02, z + .36], .035); g.beam([s * .58, 1.75, z - .35], [s * .58, 1.75, z + .35], .06)
ALL[-1]['gear'] = pins
e = next(e for e in ALL if e['name'] == "Captain's Chair Knee Raise"); import copy
q = copy.deepcopy({k: v for k, v in e.items() if k not in ('gear',)}); 
ex("Z Captains Leg Raise", 'co hf.9', [dict(hf=-1, kb=5), dict(hf=88, kb=6, bend=8, lean=-3)], 3.0, REP, {'hip': (0, 1.12, 0), 'u': (.30, -1, .04), 'el': (.10, 0, -1), 'eb': 90, 'tw': 90, 'ha': 2, 'ap': 24, 'sh': (0, .035, 0)}, root='fix', leg='fk', rig='grip', gear=captain, camera=(.9, .16, .9))
# ab wheel: the knees are the hinge
from sets.k_rows import KN, KNEEL
def wheel(g): g.rod(lambda i: g.grip('L', i) - X * .06, lambda i: g.grip('R', i) + X * .06, .015, STEEL); g.move(0, .19, .19, RUBBER, lambda i: g.mid(i) - X * .03, lambda i: g.mid(i) + X * .03)
ex('Z Ab Wheel', 'co la.6 ob.4', [dict(lean=66, hf=62, h=(-.06, .095, .52)), dict(lean=74, hf=0, bend=0, kb=18, h=(-.06, .095, 1.30))], 3.6, REP, {**KN, 'th': (-1, 0, 0), 'el': (1, -.4, 0), 'nod': -6}, **{**KNEEL, 'arm': 'ik', 'hand': 'w', 'soft': True, 'rig': 'grip', 'gear': wheel, 'camera': (1, .2, .5)})
# hack squat machine, long legs, up on the toes
from sets.s_machines import Piece, pads, seat_on, UP
def behind_neck():
    P = Piece('lat-pulldown', turn=180); seat = P.spot('^seat pad', 'uphol'); ends = P.spots('^lat bar', 'grips'); pull = lambda k, sw: {'pull': sw}
    sit = pads(P, (('pelvis', 'thigh'), seat, UP, None)) + [('hips', lambda sw, p: V(0, 0, -.37), (0, 0, 1))]; base = dict(hip=(0, .62, -.37), fw=.13, fo=12, fz=.02, kn=(.25, .4, 1), nod=10)
    ex('Z Behind Neck Pulldown', 'la ub.9 rd.6 bi.5', [dict()], 3.4, REP, {}, rig='grip')
    ALL[-1]['set'] = 'z_zudon'; seat_on('Z Behind Neck Pulldown', P, [dict(sw=.13, lean=6, sh=(0, .012, 0), el=(1, -.55, -.1)), dict(sw=.60, lean=17, sh=(0, -.02, -.008), el=(1, -1, -.2))], base, sit, ends, pull, (1, 0, 0), slide=-.09, own=.10, camera=(1, .20, .8))
try: behind_neck()
except Exception as x: print('no behind neck', x); ALL.pop()

# glute ham raise: the thighs on the pad, the ankles between two rollers
def ghd(g):
    k = (g.at('kneeL', 0) + g.at('kneeR', 0)) / 2; a = (g.at('ankleL', 0) + g.at('ankleR', 0)) / 2; y, z = k[1], k[2]
    for s in (-1, 1): g.tube([s * .02, y - .10, z + .02], [s * .30, y - .10, z + .02], .11, PAD); [g.tube([s * .05, a[1] + d, a[2] + e], [s * .26, a[1] + d, a[2] + e], .045, PAD) for d, e in ((.105, .03), (-.10, .0))]
    g.beam([0, 0, z], [0, y - .16, z], .08); g.beam([0, 0, a[2]], [0, a[1] + .10, a[2]], .06); g.box([0, .03, (z + a[2]) / 2], [.08, .06, abs(z - a[2]) + .5]); [g.box([0, .03, q], [.6, .06, .08]) for q in (z + .2, a[2] - .2)]; g.box([0, a[1] - .1, a[2] - .17], [.42, .36, .03])
from sets.c_legs import nordic, NOR
ex('Z Glute Ham Raise', 'h g.8 lb.4', [{**nordic(84), **CHEST}, {**nordic(6), **CHEST}], 3.8, REP, {**NOR, 'hf': 0}, root='pin', at='knees', leg='fk', af='c', gear=ghd, raised=lambda S: .80 * S, camera=(1, .2, .55))
