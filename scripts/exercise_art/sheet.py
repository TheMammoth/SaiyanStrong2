import sys; from man import *; from table import ROWS; from body import paint_of
from concurrent.futures import ProcessPoolExecutor
def one(r):
    n = r['clip']; k = paint_of(r); two = round_trip(n); A = [scene(n, t, r.get('plate')) for t in ((0, .5) if two else (0, .33, .66))]; cam = camera_of(r).fit(A); im = np.hstack([color(draw(a[0], cam, 200, k, 3), 200) for a in A[:3]]); im = np.hstack([im, np.full((200, 600 - im.shape[1], 3), 60, np.uint8)]); cv2.putText(im, f"{r['id']} {r['name'][:34]} {'' if two else '*'}", (4, 14), 0, .45, (0, 220, 255), 1); return im
if __name__ == '__main__':
    a, b = int(sys.argv[1]), int(sys.argv[2])
    with ProcessPoolExecutor(2) as p: R = list(p.map(one, [r for r in ROWS if a <= r['id'] <= b]))
    R += [np.zeros_like(R[0])] * (-len(R) % 3); cv2.imwrite(sys.argv[3], np.vstack([np.hstack(R[k:k+3]) for k in range(0, len(R), 3)]))
