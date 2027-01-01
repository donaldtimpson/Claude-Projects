#!/usr/bin/env python
"""Frame picker: find the best thumbnail frames of Donald at the board.

usage: pick.py <videoId> [--chapter m:ss ...] [--keep-video] [--step 2] [--top 12] [--cookies FILE]

Downloads the 1080p video-only stream (venv yt-dlp) to .cache/video/<id>.mp4,
samples every STEP seconds, scores faces/gesture/board, refines the best
moments, writes .cache/frames/<id>/{cand_NN.jpg,candidates.json,contact.jpg}
and deletes the mp4 unless --keep-video. Exit 2 if the download fails.
Each candidates.json row carries the detected face box as fractions of the
frame ("face": [x, y, w, h]) so the hook can be placed clear of it.
--cookies passes a Netscape cookies.txt to yt-dlp (private / scheduled uploads;
new-upload.ts --frame exports one from .yt-profile and deletes it afterwards).
"""
import argparse, json, os, re, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__))
BASE = os.path.abspath(os.path.join(HERE, ".."))
CACHE = os.path.join(BASE, ".cache")
os.environ.setdefault("U2NET_HOME", os.path.join(CACHE, "models", "u2net"))


def select_top(scored, n, min_gap_s):
    """Highest-scoring (t, score) pairs with at least min_gap_s between chosen times."""
    chosen = []
    for t, s in sorted(scored, key=lambda p: -p[1]):
        if len(chosen) >= n:
            break
        if all(abs(t - c[0]) >= min_gap_s for c in chosen):
            chosen.append((t, s))
    return chosen


def parse_ts(s):
    parts = [int(p) for p in s.strip().split(":")]
    sec = 0
    for p in parts:
        sec = sec * 60 + p
    return float(sec)


def chapter_ranges(starts, dur, span=300.0):
    """Preferred time windows: the first `span` seconds of each requested chapter."""
    return [(a, min(dur, a + span)) for a in starts]


def download(vid, out, cookies=None):
    os.makedirs(os.path.dirname(out), exist_ok=True)
    ytdlp = os.path.join(os.path.dirname(sys.executable), "yt-dlp")
    url = f"https://www.youtube.com/watch?v={vid}"
    for fmt, label in (("137", "1080p"), ("136", "720p")):
        # A leftover .part from the other format would be "resumed" into a corrupt mix.
        for p in (out, out + ".part"):
            if os.path.exists(p):
                os.remove(p)
        # No --http-chunk-size: ranged chunk requests started failing with HTTP 403
        # after the first chunk (Dec 2026); a single stream download works.
        auth = ["--cookies", cookies] if cookies else []
        r = subprocess.run([ytdlp, "-f", fmt, "--retries", "5", "-o", out,
                            "--no-playlist", "--no-warnings", "--no-part", "--no-progress", *auth, url])
        if r.returncode == 0 and os.path.exists(out):
            if fmt != "137":
                print(f"NOTE: format 137 (1080p) unavailable; fell back to {fmt} ({label})")
            return fmt
    return None


def clip01(x):
    return float(max(0.0, min(1.0, x)))


# ---- scoring (weights ported from the classroom prototype) ----

_SEG = None


def person_mask(frame):
    global _SEG
    import cv2, numpy as np
    from PIL import Image
    from rembg import new_session, remove
    if _SEG is None:
        _SEG = new_session("u2net_human_seg")
    im = Image.fromarray(cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
    return np.array(remove(im, session=_SEG, only_mask=True))


def body_metrics(frame, face):
    """Pointing/gesture (arm reach beyond the torso), hand-over-chest skin, hands above head."""
    import cv2, numpy as np
    m = person_mask(frame)
    H, W = m.shape
    x, y, w, h = face
    cx = x + w / 2
    y0, y1 = int(min(H - 1, y + 1.0 * h)), int(min(H, y + 3.0 * h))
    band = m[y0:y1] > 128
    reach = 0.0
    if band.size and band.any():
        cols = np.where(band.any(axis=0))[0]
        reach = max(cx - cols.min(), cols.max() - cx) / w
    ycc = cv2.cvtColor(frame, cv2.COLOR_BGR2YCrCb)
    cy0, cy1 = int(min(H - 1, y + 1.15 * h)), int(min(H, y + 1.8 * h))
    cx0, cx1 = int(max(0, x - 0.2 * w)), int(min(W, x + 1.2 * w))
    patch = ycc[cy0:cy1, cx0:cx1]
    skin = 0.0
    if patch.size:
        fp = ycc[int(y + 0.35 * h):int(y + 0.75 * h), int(x + 0.25 * w):int(x + 0.75 * w)].reshape(-1, 3)
        ref = np.median(fp, axis=0) if fp.size else np.array([150, 150, 110])
        Y, cr, cb = (patch[..., i].astype(int) for i in range(3))
        sk = (np.abs(Y - ref[0]) < 45) & (np.abs(cr - ref[1]) < 10) & (np.abs(cb - ref[2]) < 10)
        pm = m[cy0:cy1, cx0:cx1] > 128
        skin = float((sk & pm).sum() / max(1, pm.sum()))
    top = m[int(max(0, y - 0.6 * h)):int(max(1, y - 0.05 * h)), int(max(0, x - 0.5 * w)):int(min(W, x + 1.5 * w))] > 128
    above = float(top.mean()) if top.size else 0.0
    return dict(reach=round(reach, 2), chest_skin=round(skin, 3), above=round(above, 3),
                gesture=round(clip01((reach - 1.6) / 1.6), 3))


DET_W, DET_H = 640, 360


def scale_detection(r, W, H):
    """A YuNet row found on the DET_W x DET_H resize -> frame pixels (box, 5 landmarks; conf kept).
    (Was a fixed x2.0, right only for 1280x720 frames; 1080p frames need x3.)"""
    sx, sy = W / DET_W, H / DET_H
    out = [float(v) for v in r]
    for i in range(14):
        out[i] *= sx if i % 2 == 0 else sy
    return out


class Scorer:
    """Face detection: YuNet (model fetched into .cache/models) with a Haar fallback."""

    def __init__(self):
        import cv2
        self.cv2 = cv2
        self.eyes = cv2.CascadeClassifier(cv2.data.haarcascades + "haarcascade_eye.xml")
        self.face_cc = cv2.CascadeClassifier(cv2.data.haarcascades + "haarcascade_frontalface_default.xml")
        self.det = None
        yunet = os.path.join(CACHE, "models", "yunet.onnx")
        if os.path.exists(yunet) and hasattr(cv2, "FaceDetectorYN"):
            self.det = cv2.FaceDetectorYN.create(yunet, "", (DET_W, DET_H), 0.7, 0.3, 50)

    def faces(self, frame):
        """-> list of dicts {box:(x,y,w,h), conf, yaw(0=frontal) or None, mouth_pts or None}"""
        import numpy as np
        cv2 = self.cv2
        if self.det is not None:
            small = cv2.resize(frame, (DET_W, DET_H), interpolation=cv2.INTER_AREA)
            _, f = self.det.detect(small)
            out = []
            H, W = frame.shape[:2]
            for r in (f if f is not None else []):
                r = np.array(scale_detection(r, W, H), dtype=float)
                le, re_, nose, ml, mr = r[4:6], r[6:8], r[8:10], r[10:12], r[12:14]
                eye_d = float(np.hypot(*(re_ - le))) + 1e-6
                yaw = abs(float(nose[0] - (le[0] + re_[0]) / 2)) / eye_d
                out.append(dict(box=tuple(float(v) for v in r[:4]), conf=float(r[14]), yaw=yaw, mouth=(ml, mr)))
            return out
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
        rs = self.face_cc.detectMultiScale(gray, 1.1, 5, minSize=(60, 60))
        return [dict(box=tuple(float(v) for v in r), conf=0.8, yaw=None, mouth=None) for r in rs]

    def score(self, frame, t, key_ranges):
        import cv2, numpy as np
        H, W = frame.shape[:2]
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
        faces = self.faces(frame)
        res = {"t": t, "face": None, "score": 0.0}
        if not faces:
            return res
        f = max(faces, key=lambda r: r["box"][2] * r["box"][3])
        x, y, w, h = f["box"]
        frontal = 0.6 if f["yaw"] is None else clip01(1 - (f["yaw"] - 0.08) / 0.35)
        size = clip01((h - 55) / 85)
        margin = min(x, y, W - (x + w), H - (y + h))
        inframe = 1.0 if margin > 8 else 0.3
        standing = clip01(1 - ((y + h / 2) / H - 0.42) / 0.25)
        x0, y0, x1, y1 = int(max(0, x)), int(max(0, y)), int(min(W, x + w)), int(min(H, y + h))
        fg = gray[y0:y1, x0:x1]
        if fg.size < 400:
            return res
        sharp_s = clip01((float(cv2.Laplacian(fg, cv2.CV_64F).var()) - 150) / 650)
        up = gray[y0:int(y0 + (y1 - y0) * 0.6), x0:x1]
        ne = 0
        if up.size > 0:
            mn = max(8, int(w * 0.12))
            ne = len(self.eyes.detectMultiScale(up, 1.1, 3, minSize=(mn, mn)))
        eyes_s = {0: 0.25, 1: 0.75}.get(ne, 1.0)
        mouth_open = 0.0
        if f["mouth"] is not None:
            ml, mr = f["mouth"]
            mw = float(np.hypot(*(mr - ml)))
            mx0, mx1 = int(min(ml[0], mr[0]) + mw * 0.15), int(max(ml[0], mr[0]) - mw * 0.15)
            my = int((ml[1] + mr[1]) / 2)
            mp = gray[max(0, my - int(mw * 0.15)):my + int(mw * 0.45), max(0, mx0):mx1]
            if mp.size > 10:
                mouth_open = float((mp < float(np.median(fg)) * 0.42).mean())
        mouth_s = clip01(1 - (mouth_open - 0.04) / 0.18)
        edges = cv2.Canny(gray, 60, 160)
        mask = np.ones_like(edges, dtype=bool)
        mask[int(max(0, y - 0.3 * h)):, int(max(0, x - 1.6 * w)):int(min(W, x + w + 1.6 * w))] = False
        ink = float(edges[mask].mean() / 255.0) if mask.any() else 0.0
        ink_s = clip01((ink - 0.02) / 0.06)
        s = (0.18 * frontal + 0.14 * size + 0.18 * sharp_s + 0.14 * eyes_s +
             0.18 * mouth_s + 0.12 * ink_s + 0.08 * standing) * inframe * clip01(f["conf"] / 0.85)
        key = 1.0 if any(a <= t <= b for a, b in key_ranges) else 0.0
        s += 0.10 * key
        s += 0.06 * clip01((abs((x + w / 2) / W - 0.5) - 0.12) / 0.15)
        res.update(score=round(s, 4), face=[x, y, w, h], eyes=ne, mouth_open=round(mouth_open, 3),
                   ink=round(ink, 4), key=key)
        return res


def refine(cap, scorer, t, key_ranges, span=1.5, step=0.25):
    import cv2
    best = None
    tt = max(0.0, t - span)
    while tt <= t + span + 1e-6:
        cap.set(cv2.CAP_PROP_POS_MSEC, tt * 1000)
        ok, fr = cap.read()
        if ok:
            r = scorer.score(fr, round(tt, 2), key_ranges)
            if best is None or r["score"] > best[0]["score"]:
                best = (r, fr)
        tt += step
    return best


def contact_sheet(items, path, cols=4):
    import cv2, numpy as np
    tw, th = 400, 225
    rows = max(1, (len(items) + cols - 1) // cols)
    sheet = np.full((rows * (th + 26), cols * tw, 3), 20, np.uint8)
    for i, (r, fr) in enumerate(items):
        X, Y = (i % cols) * tw, (i // cols) * (th + 26)
        sheet[Y:Y + th, X:X + tw] = cv2.resize(fr, (tw, th), interpolation=cv2.INTER_AREA)
        m, s = divmod(int(r["t"]), 60)
        h_, m = divmod(m, 60)
        cv2.putText(sheet, f"#{i:02d} {h_}:{m:02d}:{s:02d} s={r['score']:.2f} g={r.get('gesture', 0):.1f}",
                    (X + 4, Y + th + 18), cv2.FONT_HERSHEY_SIMPLEX, 0.45, (230, 230, 230), 1, cv2.LINE_AA)
    cv2.imwrite(path, sheet, [cv2.IMWRITE_JPEG_QUALITY, 85])


def ensure_yunet():
    path = os.path.join(CACHE, "models", "yunet.onnx")
    if not os.path.exists(path):
        import urllib.request
        os.makedirs(os.path.dirname(path), exist_ok=True)
        try:
            urllib.request.urlretrieve(
                "https://github.com/opencv/opencv_zoo/raw/main/models/face_detection_yunet/face_detection_yunet_2023mar.onnx", path)
        except Exception as e:
            print(f"NOTE: YuNet model unavailable ({e}); using Haar face detection")


def face_fraction(face, W, H):
    """Face box (x, y, w, h) in pixels -> fractions of the frame, 4 decimals."""
    x, y, w, h = face
    return [round(x / W, 4), round(y / H, 4), round(w / W, 4), round(h / H, 4)]


def pick(vid, chapters, step, top, keep_video, cookies=None):
    import cv2
    ensure_yunet()
    mp4 = os.path.join(CACHE, "video", vid + ".mp4")
    fmt = download(vid, mp4, cookies)
    if fmt is None:
        print(f"ERROR: download of {vid} failed (formats 137 and 136); is the venv yt-dlp current?", file=sys.stderr)
        sys.exit(2)
    try:
        cap = cv2.VideoCapture(mp4)
        if not cap.isOpened():
            print(f"ERROR: cannot open {mp4}", file=sys.stderr); sys.exit(2)
        dur = cap.get(cv2.CAP_PROP_FRAME_COUNT) / (cap.get(cv2.CAP_PROP_FPS) or 30)
        keys = chapter_ranges(chapters, dur)
        scorer = Scorer()
        rows, t = [], 20.0
        while t < dur - 5:
            cap.set(cv2.CAP_PROP_POS_MSEC, t * 1000)
            ok, fr = cap.read()
            if ok:
                rows.append(scorer.score(fr, round(t, 2), keys))
            t += step
        pool = select_top([(r["t"], r["score"]) for r in rows if r["score"] > 0], int(top * 2.5), 40.0)
        refined = [b for b in (refine(cap, scorer, p[0], keys) for p in pool) if b and b[0]["score"] > 0]
        for r, fr in refined:
            bm = body_metrics(fr, r["face"])
            r.update(bm)
            r["score"] = round(r["score"] + 0.15 * bm["gesture"]
                               - 0.6 * clip01((bm["chest_skin"] - 0.15) / 0.25)
                               - 0.4 * clip01((bm["above"] - 0.08) / 0.2), 4)
        refined.sort(key=lambda b: -b[0]["score"])
        # keep distinct moments (refinement can pull neighbours together)
        final, ts = [], []
        for b in refined:
            if all(abs(b[0]["t"] - x) >= 20 for x in ts) and len(final) < top:
                final.append(b); ts.append(b[0]["t"])
        out_dir = os.path.join(CACHE, "frames", vid)
        os.makedirs(out_dir, exist_ok=True)
        for fn in os.listdir(out_dir):
            if fn.startswith("cand_"):
                os.remove(os.path.join(out_dir, fn))
        meta = []
        for i, (r, fr) in enumerate(final):
            fn = f"cand_{i:02d}.jpg"
            cv2.imwrite(os.path.join(out_dir, fn), fr, [cv2.IMWRITE_JPEG_QUALITY, 95])
            H, W = fr.shape[:2]
            meta.append({"file": fn, "t": r["t"], "score": r["score"], "face": face_fraction(r["face"], W, H)})
        json.dump(meta, open(os.path.join(out_dir, "candidates.json"), "w"), indent=1)
        contact_sheet(final, os.path.join(out_dir, "contact.jpg"))
        cap.release()
        print(f"format {fmt}; sampled {len(rows)} frames; {len(meta)} candidates")
        print("contact sheet:", os.path.join(out_dir, "contact.jpg"))
        for m in meta:
            print(f"  {m['file']}  t={m['t']:.1f}s  score={m['score']:.3f}")
        return meta
    finally:
        if not keep_video and os.path.exists(mp4):
            os.remove(mp4)
            print("deleted", mp4)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("vid")
    ap.add_argument("--chapter", action="append", default=[], help="m:ss chapter start to prefer (repeatable)")
    ap.add_argument("--keep-video", action="store_true")
    ap.add_argument("--step", type=float, default=2.0)
    ap.add_argument("--top", type=int, default=12)
    ap.add_argument("--cookies", help="Netscape cookies.txt for yt-dlp (private / scheduled videos)")
    a = ap.parse_args()
    if not re.fullmatch(r"[A-Za-z0-9_-]{11}", a.vid):
        print("ERROR: bad video id", file=sys.stderr); sys.exit(2)
    pick(a.vid, [parse_ts(c) for c in a.chapter], a.step, a.top, a.keep_video, a.cookies)
