#!/usr/bin/env python3
"""Turns sorted character art (characters/<anim>_<nn>.jpg on a magenta background) into transparent,
aligned PNG drawables for the app, optionally with generated in-between frames.

    python tools/pack_character.py pillo [--size 400] [--tweens 1]

What it does
- Keys out the magenta background with edge matting (no pink fringe) and drops speckle.
- Only packs animations whose frames are ALL present; prints which those are, so the pack's
  `animations` set in CharacterPacks.kt can be updated to match.
- Matches colours between frames: the generator drifts the shade of the body, cushion, blanket and
  headphones from image to image, so each region is shifted (in Lab) to the pack-wide median shade.
- Aligns frames to ONE shared ground line and horizontal centre so the character does not jump.
  The cushion is the ruler: it is drawn identically in every frame of a scene, so frames are pinned
  and scaled by their cushion's cluster, never by anything that changes with the pose. Frames with
  no visible cushion inherit from the nearest frame that has one; cushion-less animations pin the
  first frame's feet and body centre for every frame.
- Hand-made in-betweens: put <anim>_<nn>_t<k>.jpg next to the frames (k = 1, 2, ...). They play
  between frame nn and the next one, are aligned and colour-matched like any frame, and replace the
  generated in-betweens for that transition.
- With --tweens N, writes N motion-interpolated in-between frames after every frame of an
  animation (and from the last frame back to the first for looping animations), named
  char_<id>_<anim>_<nn>_t<k>.png. They come from optical flow, not artwork: eyeball them.
- Writes app/src/main/res/drawable-nodpi/char_<id>_<anim>_<nn>.webp, a preview sheet, and
  per-animation alignment overlays (all frames superimposed) in characters/_align_<anim>.png.
"""
import argparse
import sys
from pathlib import Path

import cv2
import numpy as np
from PIL import Image
from scipy import ndimage

# Must match CharacterAnim in CharacterLogic.kt.
FRAMES = {
    "idle": 2, "wave": 4, "yawn": 4, "settle_tv": 6, "settle_headphones": 5, "winddown": 6,
    "asleep": 4, "wake_gentle": 5, "alarm_wake": 3, "jump_rope": 6, "tap": 3, "stop_timer": 3,
}
# Looping animations and the frame they loop back to (earlier frames are a one-time intro).
LOOPS = {"idle": 1, "settle_tv": 2, "settle_headphones": 3, "asleep": 1, "jump_rope": 1}

ROOT = Path(__file__).resolve().parent.parent


# ---------------------------------------------------------------- keying

def key_out_magenta(path: Path) -> np.ndarray:
    """RGBA float array (0..1, straight alpha) with the magenta background removed."""
    rgb = np.asarray(Image.open(path).convert("RGB"), dtype=np.float32) / 255.0
    corners = np.concatenate([rgb[:20, :20].reshape(-1, 3), rgb[:20, -20:].reshape(-1, 3),
                              rgb[-20:, :20].reshape(-1, 3), rgb[-20:, -20:].reshape(-1, 3)])
    bg = np.median(corners, axis=0)
    # "Magentaness": how far both red and blue exceed green. Lavender, pink blush and purple art stay low.
    m = np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]
    m_bg = float(np.minimum(bg[0], bg[2]) - bg[1])
    if m_bg < 0.4:
        sys.exit(f"{path.name}: background doesn't look magenta (m={m_bg:.2f})")
    m0 = 0.18  # purple stitches and headphones sit just below this
    alpha = np.clip(1.0 - (m - m0) / (m_bg - m0), 0.0, 1.0)
    if ATLAS_CLEAN:
        # The generator's background drifts between brighter and darker, pinker and purpler magenta, but it is
        # always strongly magenta: red and blue far above green. Real art (even purple props) stays below about
        # 0.18 on this scale, so a plain threshold between the two keys it out cleanly.
        strong = np.clip((m - 0.26) / 0.12, 0.0, 1.0)
        alpha = 1.0 - strong
        alpha = np.where(rgb.mean(axis=2) < 0.22, 1.0, alpha)  # near-black is never background
    alpha[alpha < 0.04] = 0.0
    # Drop stray specks. Real detail ("z" letters, popcorn) is far bigger than this threshold.
    labels, count = ndimage.label(alpha > 0.1)
    if count:
        sizes = ndimage.sum(np.ones_like(alpha), labels, index=np.arange(1, count + 1))
        alpha[np.isin(labels, 1 + np.flatnonzero(sizes < 0.0005 * alpha.size))] = 0.0
        # Atlas cells carry faint grid lines along their edges: long, very thin strokes. A real prop is much
        # thicker than that (even a flat skipping rope has a tall bounding box), so drop them.
        longest = max(alpha.shape)
        for i, box in enumerate(ndimage.find_objects(labels), start=1):
            if box is None:
                continue
            h, w = box[0].stop - box[0].start, box[1].stop - box[1].start
            if min(h, w) <= max(6, 0.015 * longest) and max(h, w) >= 0.45 * longest:
                alpha[labels == i] = 0.0
    # Generated sheets sometimes add a ground shadow: a broad, flat, darker magenta patch. Anti-aliased
    # outline edges are only a few pixels wide, so an opening keeps just the broad patches.
    shadow = (m > 0.30) & (m < m_bg - 0.12)
    broad = ndimage.binary_opening(shadow, structure=np.ones((3, 3)), iterations=6)
    if broad.any():
        alpha[ndimage.binary_dilation(broad, iterations=4) & (m > 0.30)] = 0.0
    if ATLAS_CLEAN:
        labels2, count2 = ndimage.label(alpha > 0.1)
        if count2 > 1:
            sizes2 = ndimage.sum(np.ones_like(alpha), labels2, index=np.arange(1, count2 + 1))
            biggest = 1 + int(np.argmax(sizes2))
            hh, ww = alpha.shape
            for i, box in enumerate(ndimage.find_objects(labels2), start=1):
                if box is None or i == biggest:
                    continue
                touches = box[0].start <= 2 or box[1].start <= 2 or box[0].stop >= hh - 2 or box[1].stop >= ww - 2
                # Gap between this piece and the main character's bounding box (0 if they overlap).
                main = ndimage.find_objects(labels2)[biggest - 1]
                gap_y = max(0, max(box[0].start - main[0].stop, main[0].start - box[0].stop))
                gap_x = max(0, max(box[1].start - main[1].stop, main[1].start - box[1].stop))
                far = max(gap_y, gap_x) > 0.30 * (main[0].stop - main[0].start)
                if touches or far:
                    alpha[labels2 == i] = 0.0
    a = np.maximum(alpha, 1e-3)[..., None]
    fg = np.clip((rgb - (1.0 - a) * bg) / a, 0.0, 1.0)
    fg[alpha == 0] = 0.0
    return np.dstack([fg, alpha])


# ---------------------------------------------------------------- colour matching

def _hsv(im: np.ndarray):
    hsv = cv2.cvtColor((im[..., :3] * 255).astype(np.uint8), cv2.COLOR_RGB2HSV)
    return hsv[..., 0], hsv[..., 1], hsv[..., 2], im[..., 3] > 0.5


def region_masks(im: np.ndarray) -> dict:
    """Colour classes whose shade the generator drifts between frames."""
    h, s, v, solid = _hsv(im)
    return {
        "body": solid & (h >= 105) & (h <= 135) & (s >= 15) & (s <= 130) & (v >= 150),
        "cushion": solid & (h >= 75) & (h <= 105) & (s >= 80) & (v >= 60),
        "blanket": solid & (h >= 70) & (h <= 100) & (s >= 15) & (s < 75) & (v >= 150),
        "headphones": solid & (h >= 120) & (h <= 150) & (s >= 90) & (v >= 60) & (v <= 190),
    }


def match_colours(frames: dict, max_shift: float = 22.0) -> None:
    """Shifts each frame's regions (body, cushion, blanket, headphones) in Lab so the same thing has the
    same shade in every frame. The target is the median across all frames; shading detail is kept."""
    labs, masks, meds = {}, {}, {}
    for k, im in frames.items():
        lab = cv2.cvtColor(np.ascontiguousarray(im[..., :3]), cv2.COLOR_RGB2Lab)
        labs[k] = lab
        masks[k] = region_masks(im)
        meds[k] = {r: np.median(lab[m], axis=0) for r, m in masks[k].items() if m.sum() > 0.003 * m.size}
    targets = {}
    for r in ("body", "cushion", "blanket", "headphones"):
        vals = [meds[k][r] for k in frames if r in meds[k]]
        if len(vals) >= 2:
            targets[r] = np.median(vals, axis=0)
    for k, im in frames.items():
        lab = labs[k]
        shift = np.zeros_like(lab)
        for r, target in targets.items():
            if r not in meds[k]:
                continue
            delta = np.clip(target - meds[k][r], -max_shift, max_shift).astype(np.float32)
            weight = cv2.GaussianBlur(masks[k][r].astype(np.float32), (0, 0), 5)[..., None]
            shift += weight * delta
        out = cv2.cvtColor(np.clip(lab + shift, [0, -127, -127], [100, 127, 127]).astype(np.float32), cv2.COLOR_Lab2RGB)
        im[..., :3] = np.clip(out, 0, 1) * (im[..., 3:4] > 0)


# ---------------------------------------------------------------- anchoring

def largest_component_bbox(mask: np.ndarray, min_fraction: float):
    labels, count = ndimage.label(mask)
    if not count:
        return None
    sizes = ndimage.sum(mask, labels, index=np.arange(1, count + 1))
    best = int(np.argmax(sizes))
    if sizes[best] < min_fraction * mask.size:
        return None
    ys, xs = np.where(labels == best + 1)
    return xs.min(), xs.max() + 1, ys.min(), ys.max() + 1  # x0, x1, y0, y1


def silhouette(im: np.ndarray):
    ys, xs = np.where(im[..., 3] > 0.1)
    return xs.min(), xs.max() + 1, ys.min(), ys.max() + 1


def body_centre_x(im: np.ndarray) -> float:
    box = largest_component_bbox(region_masks(im)["body"], 0.01)
    if box:
        return (box[0] + box[1]) / 2
    x0, x1, _, _ = silhouette(im)
    return (x0 + x1) / 2


def body_width(im: np.ndarray) -> float:
    box = largest_component_bbox(region_masks(im)["body"], 0.001)
    return float(box[1] - box[0]) if box else float(silhouette(im)[1] - silhouette(im)[0])


def feet_bottom(im: np.ndarray) -> float:
    """Lowest row of the lavender body parts (body, arms, feet), ignoring props and shadows."""
    mask = region_masks(im)["body"]
    labels, count = ndimage.label(mask)
    if not count:
        return float(silhouette(im)[3])
    sizes = ndimage.sum(mask, labels, index=np.arange(1, count + 1))
    keep = np.isin(labels, 1 + np.flatnonzero(sizes >= 0.0005 * mask.size))
    ys = np.where(keep.any(axis=1))[0]
    if ys.size == 0:  # characters that are not lavender (the colour this looks for) fall back to the outline
        return float(silhouette(im)[3])
    return float(ys.max() + 1)


def detect_cushion(im: np.ndarray):
    """(width, centre_x, bottom_y) of the teal cushion, or None. Tolerant: the cushion is often half hidden."""
    teal = ndimage.binary_closing(region_masks(im)["cushion"], iterations=3)
    box = largest_component_bbox(teal, 0.005)
    if not box or box[1] - box[0] < 0.45 * im.shape[1]:
        return None
    return box[1] - box[0], (box[0] + box[1]) / 2, box[3]


def cluster_cushions(dets: dict) -> list:
    """Groups cushion detections by width. The generator draws a scene's cushion identically in every
    frame, so each cluster is a reliable ruler. Returns [{width, cx, bottom, members}]."""
    items = sorted((d[0], k) for k, d in dets.items() if d)
    groups = []
    for w, k in items:
        if groups and w <= groups[-1][-1][0] * 1.06:
            groups[-1].append((w, k))
        else:
            groups.append([(w, k)])
    clusters = []
    for g in groups:
        if len(g) < 2:
            continue  # a one-off width is more likely a half-hidden cushion than a scene
        keys = [k for _, k in g]
        clusters.append(dict(
            width=float(np.median([dets[k][0] for k in keys])),
            cx=float(np.median([dets[k][1] for k in keys])),
            bottom=float(np.median([dets[k][2] for k in keys])),
            members=len(keys)))
    return clusters


def premultiply(im: np.ndarray) -> np.ndarray:
    out = im.copy()
    out[..., :3] *= out[..., 3:4]
    return out


def unpremultiply(im: np.ndarray) -> np.ndarray:
    out = im.copy()
    out[..., :3] = np.where(out[..., 3:4] > 1e-4, out[..., :3] / np.maximum(out[..., 3:4], 1e-4), 0)
    return np.clip(out, 0, 1)


def plan_transforms(frames: dict) -> dict:
    """For every frame: (scale, anchor_x, anchor_y) in its own pixels. The anchor is the point that is
    pinned to the shared ground line. Never rescales by anything that changes with the pose."""
    dets = {k: detect_cushion(im) for k, im in frames.items()}
    clusters = cluster_cushions(dets)
    ref_width = max(clusters, key=lambda c: c["members"])["width"] if clusters else None

    def cluster_of(k):
        d = dets[k]
        if not d or not clusters:
            return None
        best = min(clusters, key=lambda c: abs(c["width"] - d[0]))
        return best if abs(best["width"] - d[0]) <= 0.04 * best["width"] else None

    plan = {}
    for a in sorted({key[0] for key in frames}):
        keys = sorted((key for key in frames if key[0] == a), key=lambda key: (key[1], 0 if len(key) == 2 else key[2]))
        cl = {k: cluster_of(k) for k in keys}
        if all(cl[k] is None for k in keys):
            # Standing animation with no cushion. The ground is the first frame's feet, shared by every
            # frame (so a jump can actually leave it, and a rope or shadow on the floor doesn't count).
            # Horizontal position follows each frame's pillow body, which tolerates frames cut from a
            # sprite sheet where the cells are not perfectly centred. Size is matched to idle.
            ground = feet_bottom(frames[keys[0]])
            widths = [body_width(frames[k]) for k in keys]
            idle_keys = [key for key in frames if key[0] == "idle" and len(key) == 2]
            scale = 1.0
            if a != "idle" and idle_keys:
                ratio = float(np.median([body_width(frames[k]) for k in idle_keys])) / float(np.median(widths))
                scale = float(np.clip(ratio, 0.5, 2.0)) if (RESCALE and abs(ratio - 1.0) > 0.03) else 1.0
            for k in keys:
                plan[k] = (scale, body_centre_x(frames[k]), ground)
            continue
        for n, k in enumerate(keys):
            c = cl[k]
            if c is None and n > 0:
                # No visible cushion (it is covered): inherit from the nearest earlier frame that has one, else a later one.
                donors = [keys[m] for m in range(n - 1, -1, -1) if cl[keys[m]]] + [keys[m] for m in range(n + 1, len(keys)) if cl[keys[m]]]
                c = cl[donors[0]] if donors else None
            if c is not None:
                plan[k] = ((ref_width / c["width"]) if RESCALE else 1.0, c["cx"], c["bottom"])
            else:
                # An intro frame before the cushion appears: feet on the cushion's ground line.
                src = frames[k]
                plan[k] = (1.0, body_centre_x(src), float(silhouette(src)[3]))
    return plan


def align_all(frames: dict, size: int) -> dict:
    """Returns {key: premultiplied RGBA float32 (size x size)} on one shared canvas and ground line."""
    plan = plan_transforms(frames)
    placed = {}
    ext = dict(left=0.0, right=0.0, up=0.0, down=0.0)
    for k, im in frames.items():
        scale, cx, ground = plan[k]
        x0, x1, y0, y1 = silhouette(im)
        crop = premultiply(im[y0:y1, x0:x1])
        nw, nh = max(1, round(crop.shape[1] * scale)), max(1, round(crop.shape[0] * scale))
        crop = cv2.resize(crop, (nw, nh), interpolation=cv2.INTER_AREA)
        ax = (cx - x0) * scale
        ay = (ground - y0) * scale
        placed[k] = (crop, ax, ay)
        ext["left"] = max(ext["left"], ax)
        ext["right"] = max(ext["right"], nw - ax)
        ext["up"] = max(ext["up"], ay)
        ext["down"] = max(ext["down"], nh - ay)

    half = max(ext["left"], ext["right"])
    pad = 0.03 * max(2 * half, ext["up"] + ext["down"])
    edge = int(np.ceil(max(2 * half, ext["up"] + ext["down"]) + 2 * pad))
    ground_y = (edge - (ext["up"] + ext["down"])) / 2 + ext["up"]
    out = {}
    for k, (crop, ax, ay) in placed.items():
        canvas = np.zeros((edge, edge, 4), np.float32)
        x = int(round(edge / 2 - ax))
        y = int(round(ground_y - ay))
        ch, cw = crop.shape[:2]
        sx0, sy0 = max(0, -x), max(0, -y)
        dx0, dy0 = max(0, x), max(0, y)
        w = min(cw - sx0, edge - dx0)
        h = min(ch - sy0, edge - dy0)
        canvas[dy0:dy0 + h, dx0:dx0 + w] = crop[sy0:sy0 + h, sx0:sx0 + w]
        out[k] = cv2.resize(canvas, (size, size), interpolation=cv2.INTER_AREA)
    return out


# ---------------------------------------------------------------- in-betweens

_dis = cv2.DISOpticalFlow_create(cv2.DISOPTICAL_FLOW_PRESET_MEDIUM)


def _gray(pm: np.ndarray) -> np.ndarray:
    comp = pm[..., :3] + 0.5 * (1.0 - pm[..., 3:4])  # over mid-grey, so the silhouette has contrast
    return cv2.cvtColor((np.clip(comp, 0, 1) * 255).astype(np.uint8), cv2.COLOR_RGB2GRAY)


def _warp(src: np.ndarray, flow: np.ndarray, t: float) -> np.ndarray:
    h, w = flow.shape[:2]
    gx, gy = np.meshgrid(np.arange(w, dtype=np.float32), np.arange(h, dtype=np.float32))
    return cv2.remap(src, gx - t * flow[..., 0], gy - t * flow[..., 1], cv2.INTER_LINEAR,
                     borderMode=cv2.BORDER_CONSTANT, borderValue=0)


def tween(a: np.ndarray, b: np.ndarray, t: float):
    """Frame at fraction t (0..1) between premultiplied frames a and b, plus mean flow length in px."""
    ga, gb = _gray(a), _gray(b)
    f_ab = _dis.calc(ga, gb, None)
    f_ba = _dis.calc(gb, ga, None)
    wa = _warp(a, f_ab, t)
    wb = _warp(b, f_ba, 1.0 - t)
    mean_flow = float(np.mean(np.hypot(f_ab[..., 0], f_ab[..., 1])[(a[..., 3] > 0.1) | (b[..., 3] > 0.1)]))
    return (1.0 - t) * wa + t * wb, mean_flow


# ---------------------------------------------------------------- output

# Cells cut from ONE generated atlas already share a scale, and the size heuristics below only work for
# Pillo's lavender body, so atlas characters are packed with --no-rescale.
RESCALE = True

# Atlas art: the background shade drifts across a cell and neighbouring cells bleed in at the edges.
ATLAS_CLEAN = False

WEBP_QUALITY = 92  # lossy WebP with full-quality alpha: a quarter the size of PNG, indistinguishable for flat art


def save_png(pm: np.ndarray, path: Path) -> Image.Image:
    """Writes the frame as WebP (the function name is historical); [path] is given with a .png suffix."""
    img = Image.fromarray((unpremultiply(pm) * 255 + 0.5).astype(np.uint8), "RGBA")
    out = path.with_suffix(".webp")
    if WEBP_QUALITY <= 0:
        img.save(out, "WEBP", lossless=True, quality=100, method=6)
    else:
        img.save(out, "WEBP", quality=WEBP_QUALITY, alpha_quality=100, method=4)
    return img


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("pack_id")
    ap.add_argument("--src", default=str(ROOT / "characters"))
    ap.add_argument("--size", type=int, default=400, help="output canvas edge in px")
    ap.add_argument("--tweens", type=int, default=1, help="in-between frames per transition (0 = none)")
    ap.add_argument("--max-flow", type=float, default=0.04, help="skip a tween if mean motion exceeds this fraction of the canvas")
    ap.add_argument("--atlas-clean", action="store_true", help="robust keying for atlas cells: drifting backgrounds, grid lines, neighbour bleed")
    ap.add_argument("--no-rescale", action="store_true", help="never resize frames relative to each other (use for characters cut from one atlas)")
    args = ap.parse_args()
    global RESCALE, ATLAS_CLEAN
    RESCALE = not args.no_rescale
    ATLAS_CLEAN = args.atlas_clean

    src = Path(args.src)
    complete = [a for a, n in FRAMES.items() if all((src / f"{a}_{i:02d}.jpg").exists() for i in range(1, n + 1))]
    if not complete:
        sys.exit("no complete animations found")

    raw = {(a, i): key_out_magenta(src / f"{a}_{i:02d}.jpg") for a in complete for i in range(1, FRAMES[a] + 1)}
    for a in complete:
        for i in range(1, FRAMES[a] + 1):
            k = 1
            while (src / f"{a}_{i:02d}_t{k}.jpg").exists():
                raw[(a, i, k)] = key_out_magenta(src / f"{a}_{i:02d}_t{k}.jpg")
                k += 1
    match_colours(raw)
    aligned = align_all(raw, args.size)

    out_dir = ROOT / "app/src/main/res/drawable-nodpi"
    out_dir.mkdir(parents=True, exist_ok=True)
    for old in list(out_dir.glob(f"char_{args.pack_id}_*.png")) + list(out_dir.glob(f"char_{args.pack_id}_*.webp")):
        old.unlink()

    tiles, tween_tiles, skipped = [], [], []
    for a in complete:
        n = FRAMES[a]
        for i in range(1, n + 1):
            tiles.append(save_png(aligned[(a, i)], out_dir / f"char_{args.pack_id}_{a}_{i:02d}.png"))
            authored = [k for k in range(1, 20) if (a, i, k) in aligned]
            for k in authored:
                tween_tiles.append(save_png(aligned[(a, i, k)], out_dir / f"char_{args.pack_id}_{a}_{i:02d}_t{k}.png"))
            if authored or not args.tweens:
                continue
            j = i + 1 if i < n else LOOPS.get(a)
            if j is None or j == i:
                continue
            for k in range(1, args.tweens + 1):
                t = k / (args.tweens + 1)
                mid, flow = tween(aligned[(a, i)], aligned[(a, j)], t)
                if flow > args.max_flow * args.size:
                    skipped.append(f"{a} {i}->{j} (mean motion {flow:.0f}px)")
                    break
                tween_tiles.append(save_png(mid, out_dir / f"char_{args.pack_id}_{a}_{i:02d}_t{k}.png"))

        # Alignment overlay: every frame of the animation superimposed, to spot jumps.
        over = Image.new("RGB", (args.size, args.size), (18, 18, 28))
        for key in [kk for kk in aligned if kk[0] == a]:
            img = Image.fromarray((unpremultiply(aligned[key]) * 255).astype(np.uint8), "RGBA")
            img.putalpha(img.getchannel("A").point(lambda v: int(v * 0.35)))
            over.paste(img, (0, 0), img)
        over.save(src / f"_align_{a}.png")

    def sheet(images, path, cols=6, t=160):
        rows = max(1, (len(images) + cols - 1) // cols)
        s = Image.new("RGB", (cols * t, rows * t), (18, 18, 28))
        for n_, img in enumerate(images):
            small = img.resize((t, t), Image.LANCZOS)
            s.paste(small, ((n_ % cols) * t, (n_ // cols) * t), small)
        s.save(path)

    sheet(tiles, src / "_preview_sheet.png")
    if tween_tiles:
        sheet(tween_tiles, src / "_preview_tweens.png")

    print("packed animations:", ", ".join(complete))
    n_auth = sum(1 for kk in aligned if len(kk) == 3)
    print(f"frames: {len(tiles)}, in-betweens: {len(tween_tiles)} ({n_auth} hand-made) -> {out_dir}")
    if skipped:
        print("no in-between (motion too large):", "; ".join(skipped))


if __name__ == "__main__":
    main()
