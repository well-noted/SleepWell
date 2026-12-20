#!/usr/bin/env python3
"""Cuts a generated sprite atlas into individual, upscaled cell images, whatever its grid.

    python tools/extract_atlas.py moon owl star cloudpup wisp
    python tools/extract_atlas.py --list

Reads characters/_sheets/<id>/atlas.jpg and writes, per character:
    characters/_cells/<id>/rNN_cMM.jpg   every cell, upscaled and padded to a square
    characters/_cells/<id>/rows/rowNN.png a labelled contact sheet per row, for looking at
    characters/_cells/<id>/cells.json     the grid that was found

Two modes (see CONFIG): "grid" splits the image into equal cells (when the generator drew a regular
grid) and "blobs" finds each character by itself (when the grid is ragged).
"""
import argparse
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

sys.path.insert(0, str(Path(__file__).resolve().parent))
from upscale import enhance  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
CONFIG = {
    "wisp": ("grid", 8, 12),
    "cloudpup": ("grid", 8, 12),
    "star": ("grid", 8, 12),
    "moon": ("grid", 6, 12),
    "owl": ("grid", 6, 10),
}
FACTOR = 4.0
INSET = 0.025  # trim the faint grid lines the generator draws between cells


def bg_colour(arr: np.ndarray) -> tuple:
    corners = np.concatenate([arr[:8, :8].reshape(-1, 3), arr[:8, -8:].reshape(-1, 3), arr[-8:, :8].reshape(-1, 3), arr[-8:, -8:].reshape(-1, 3)])
    return tuple(int(v) for v in np.median(corners, axis=0))


def finish(cell: Image.Image) -> Image.Image:
    """Upscale a cell and pad it to a square with its own background colour."""
    big = enhance(cell, FACTOR)
    side = max(big.size)
    out = Image.new("RGB", (side, side), bg_colour(np.asarray(big)))
    out.paste(big, ((side - big.width) // 2, (side - big.height) // 2))
    return out


def grid_cells(img: Image.Image, cols: int, rows: int):
    w, h = img.size
    cw, ch = w / cols, h / rows
    for r in range(rows):
        for c in range(cols):
            x0, x1 = round(c * cw + INSET * cw), round((c + 1) * cw - INSET * cw)
            y0, y1 = round(r * ch + INSET * ch), round((r + 1) * ch - INSET * ch)
            yield r, c, img.crop((x0, y0, x1, y1))


def blob_cells(img: Image.Image):
    """Find each character blob, group blobs into rows and columns, and cut a fixed-size window around each,
    keeping every row's ground line steady."""
    arr = np.asarray(img).astype(np.int16)
    bg = np.median(arr.reshape(-1, 3), axis=0)
    mask = ndimage.binary_opening(np.abs(arr - bg).sum(axis=2) > 110, structure=np.ones((5, 5)))
    near = ndimage.binary_dilation(mask, iterations=12)
    lab, n = ndimage.label(near)
    boxes = []
    for i, sl in enumerate(ndimage.find_objects(lab), start=1):
        region = mask[sl] & (lab[sl] == i)
        if region.sum() < 1200:
            continue
        ys, xs = np.where(region)
        boxes.append([sl[1].start + xs.min(), sl[1].start + xs.max() + 1, sl[0].start + ys.min(), sl[0].start + ys.max() + 1])
    boxes = np.array(boxes)
    med_h = float(np.median(boxes[:, 3] - boxes[:, 2]))
    order = np.argsort(boxes[:, 3])  # by bottom edge, which is the steadiest thing in a row
    rows, current = [], [order[0]]
    for idx in order[1:]:
        if boxes[idx, 3] - np.median(boxes[current, 3]) > 0.55 * med_h:
            rows.append(current)
            current = []
        current.append(idx)
    rows.append(current)
    side = int(1.25 * max((boxes[:, 1] - boxes[:, 0]).max(), (boxes[:, 3] - boxes[:, 2]).max()))
    for r, members in enumerate(rows):
        members = sorted(members, key=lambda k: (boxes[k, 0] + boxes[k, 1]) / 2)
        ground = float(np.median(boxes[members, 3]))
        for c, k in enumerate(members):
            cx = (boxes[k, 0] + boxes[k, 1]) / 2
            x0, y0 = int(cx - side / 2), int(ground - side * 0.88)
            yield r, c, img.crop((x0, y0, x0 + side, y0 + side))


def label_row(cells: list, r: int, path: Path) -> None:
    t = 200
    sheet = Image.new("RGB", (len(cells) * t, t + 22), (20, 20, 28))
    d = ImageDraw.Draw(sheet)
    for c, im in cells:
        tile = im.resize((t, t), Image.LANCZOS)
        sheet.paste(tile, (c * t, 22))
        d.text((c * t + 6, 5), f"row {r + 1}  col {c + 1}", fill=(240, 240, 120))
    sheet.save(path)


def process(cid: str) -> None:
    mode, cols, rows = CONFIG[cid]
    src = ROOT / "characters" / "_sheets" / cid / "atlas.jpg"
    img = Image.open(src).convert("RGB")
    out = ROOT / "characters" / "_cells" / cid
    (out / "rows").mkdir(parents=True, exist_ok=True)
    for old in list(out.glob("r*_c*.jpg")) + list((out / "rows").glob("*.png")):
        old.unlink()
    source = grid_cells(img, cols, rows) if mode == "grid" else blob_cells(img)
    grid: dict[int, list] = {}
    for r, c, cell in source:
        done = finish(cell)
        done.save(out / f"r{r + 1:02d}_c{c + 1:02d}.jpg", quality=95)
        grid.setdefault(r, []).append((c, done))
    for r, cells in grid.items():
        label_row(cells, r, out / "rows" / f"row{r + 1:02d}.png")
    (out / "cells.json").write_text(json.dumps({"mode": mode, "rows": {str(r + 1): len(v) for r, v in grid.items()}}, indent=1))
    print(f"{cid}: {mode}, {len(grid)} rows, cells per row {[len(v) for v in grid.values()]}")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("ids", nargs="*")
    ap.add_argument("--list", action="store_true")
    args = ap.parse_args()
    if args.list or not args.ids:
        print("known atlases:", ", ".join(CONFIG))
        sys.exit(0)
    for cid in args.ids:
        process(cid)
