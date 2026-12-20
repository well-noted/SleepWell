#!/usr/bin/env python3
"""Enlarges low-resolution generated art without the blur and JPEG blockiness of a plain resize.

Flat cel-shaded cartoon art is a good case for a classical pipeline: enlarge with cubic
interpolation, flatten compression noise inside colour regions with an edge-preserving filter,
then sharpen the outlines (unsharp mask). It cannot invent detail that was never there, but it
makes ~150 px characters look clean at the ~400 px the app uses.

    python tools/upscale.py image.jpg --factor 3 --out image_x3.png
    python tools/upscale.py --atlases --factor 3        # every characters/_sheets/<id>/atlas.jpg

Also used by tools/slice_sheet.py (--enhance).
"""
import argparse
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent


def enhance(img: Image.Image, factor: float) -> Image.Image:
    """Return [img] enlarged by [factor] with noise removed and outlines sharpened."""
    arr = np.asarray(img.convert("RGB"))
    h, w = arr.shape[:2]
    out_w, out_h = round(w * factor), round(h * factor)
    # Enlarge in one step to ~2x the target when the factor is large, then finish with area averaging,
    # so the filters work at a size where the artifacts are a few pixels wide.
    work = max(1.0, min(factor, 3.0))
    big = cv2.resize(arr, None, fx=work, fy=work, interpolation=cv2.INTER_CUBIC)
    d = max(5, int(round(3 * work)) | 1)
    smooth = cv2.bilateralFilter(big, d, 40, d)
    smooth = cv2.bilateralFilter(smooth, d, 30, d)
    blur = cv2.GaussianBlur(smooth, (0, 0), 0.9 * work)
    sharp = np.clip(cv2.addWeighted(smooth, 1.9, blur, -0.9, 0), 0, 255).astype(np.uint8)
    result = Image.fromarray(sharp)
    if result.size != (out_w, out_h):
        result = result.resize((out_w, out_h), Image.LANCZOS if out_w > result.width else Image.LANCZOS)
    return result


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("image", nargs="?")
    ap.add_argument("--factor", type=float, default=3.0)
    ap.add_argument("--out")
    ap.add_argument("--atlases", action="store_true", help="upscale every characters/_sheets/<id>/atlas.jpg to atlas_x<factor>.png")
    args = ap.parse_args()

    if args.atlases:
        for p in sorted((ROOT / "characters" / "_sheets").glob("*/atlas.jpg")):
            out = p.with_name(f"atlas_x{args.factor:g}.png")
            enhance(Image.open(p), args.factor).save(out)
            print("wrote", out)
        return
    if not args.image:
        ap.error("give an image, or --atlases")
    src = Path(args.image)
    out = Path(args.out) if args.out else src.with_name(f"{src.stem}_x{args.factor:g}.png")
    enhance(Image.open(src), args.factor).save(out)
    print("wrote", out)


if __name__ == "__main__":
    main()
