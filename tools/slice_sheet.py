#!/usr/bin/env python3
"""Cuts a grid "sprite sheet" (several animation frames in one generated image) into the separate
frame files the packer expects.

One sheet, explicit names:
    python tools/slice_sheet.py sheet.jpg --cols 3 --rows 2 --names jump_rope_01,jump_rope_02,jump_rope_03,jump_rope_04,jump_rope_05,jump_rope_06

A whole-character atlas (8 columns x 12 rows, one animation per row; see tools/make_atlas_prompts.py):
    python tools/slice_sheet.py atlas.jpg --atlas --out characters/<id>

Cells are read left to right, then top to bottom. Each cell is padded to a square with the sheet's
magenta and scaled to 2048x2048 so it matches single-frame generations. Use --inset to trim a few
percent off each cell edge if frames bleed into their neighbours. A name of "-" skips that cell.
Cells that are empty magenta are skipped automatically.
"""
import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent

# Atlas layout: (animation, frames in that row). Must match tools/make_atlas_prompts.py.
ATLAS = [
    ("idle", 2), ("wave", 4), ("yawn", 4), ("settle_tv", 6), ("settle_headphones", 5), ("winddown", 6),
    ("asleep", 4), ("wake_gentle", 5), ("alarm_wake", 3), ("jump_rope", 6), ("tap", 3), ("stop_timer", 3),
]
ATLAS_COLS = 8
# Extra cells after a row's frames: winddown holds two in-betweens (placed after frame 5) in columns 7 and 8.
ATLAS_EXTRA = {"winddown": ["winddown_05_t1", "winddown_05_t2"]}


def atlas_names() -> list[str]:
    names: list[str] = []
    for anim, n in ATLAS:
        row = [f"{anim}_{i:02d}" for i in range(1, n + 1)] + ATLAS_EXTRA.get(anim, [])
        names += row + ["-"] * (ATLAS_COLS - len(row))
    return names


def is_blank(cell: np.ndarray) -> bool:
    """True if the cell is just the magenta background (no character pixels)."""
    corners = np.concatenate([cell[:8, :8].reshape(-1, 3), cell[:8, -8:].reshape(-1, 3), cell[-8:, :8].reshape(-1, 3), cell[-8:, -8:].reshape(-1, 3)])
    bg = np.median(corners, axis=0)
    diff = np.abs(cell.astype(np.int16) - bg.astype(np.int16)).sum(axis=2)
    return float((diff > 90).mean()) < 0.004


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("sheet")
    ap.add_argument("--cols", type=int)
    ap.add_argument("--rows", type=int)
    ap.add_argument("--names", help="comma-separated output names, in reading order (no extension)")
    ap.add_argument("--atlas", action="store_true", help="whole-character atlas: 8 columns x 12 rows with the standard names")
    ap.add_argument("--out", default=str(ROOT / "characters"))
    ap.add_argument("--inset", type=float, default=0.0, help="fraction of each cell edge to trim (e.g. 0.02)")
    ap.add_argument("--size", type=int, default=2048)
    args = ap.parse_args()

    if args.atlas:
        cols, rows, names = ATLAS_COLS, len(ATLAS), atlas_names()
    else:
        if not (args.cols and args.rows and args.names):
            sys.exit("give --atlas, or all of --cols, --rows and --names")
        cols, rows = args.cols, args.rows
        names = [n.strip() for n in args.names.split(",") if n.strip()]
    if len(names) > cols * rows:
        sys.exit(f"{cols}x{rows} grid has {cols * rows} cells but {len(names)} names were given")
    # Fewer names than cells is fine (a 5-frame sheet in a 3x2 grid leaves the last cell unused).

    img = Image.open(args.sheet).convert("RGB")
    w, h = img.size
    cw, ch = w / cols, h / rows
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)

    arr = np.asarray(img)
    written = skipped = 0
    for n, name in enumerate(names):
        if name == "-":
            continue
        r, c = divmod(n, cols)
        x0, x1 = round(c * cw + args.inset * cw), round((c + 1) * cw - args.inset * cw)
        y0, y1 = round(r * ch + args.inset * ch), round((r + 1) * ch - args.inset * ch)
        cell = arr[y0:y1, x0:x1]
        if args.atlas and is_blank(cell):
            print("empty cell, skipped:", name)
            skipped += 1
            continue
        corners = np.concatenate([cell[:8, :8].reshape(-1, 3), cell[:8, -8:].reshape(-1, 3), cell[-8:, :8].reshape(-1, 3), cell[-8:, -8:].reshape(-1, 3)])
        bg = tuple(int(v) for v in np.median(corners, axis=0))
        edge = max(cell.shape[:2])
        square = Image.new("RGB", (edge, edge), bg)
        square.paste(Image.fromarray(cell), ((edge - cell.shape[1]) // 2, (edge - cell.shape[0]) // 2))
        square.resize((args.size, args.size), Image.LANCZOS).save(out / f"{name}.jpg", quality=95)
        written += 1
    print(f"wrote {written} frames to {out}" + (f", skipped {skipped} empty cells" if skipped else ""))


if __name__ == "__main__":
    main()
