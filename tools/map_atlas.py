#!/usr/bin/env python3
"""Turns labelled atlas cells into the frame files the packer expects.

    python tools/map_atlas.py moon owl star cloudpup wisp [--ignore-cut]

Reads characters/_cells/<id>/labels.json (cell id -> {"anim", "cut"}), and for every animation picks
the number of frames it needs from the cells labelled with it, in reading order, spread evenly
across them (the generator draws each animation as a smooth sequence, so an even spread keeps the
motion). Cells marked cut are skipped. Copies the chosen cells to characters/<id>/<anim>_<nn>.jpg
and writes characters/<id>/MAPPING.md. An animation with too few usable cells is reported as short
and its frames are left out (the packer only packs animations that are complete).
"""
import json
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Must match CharacterAnim in CharacterLogic.kt.
FRAMES = {
    "idle": 2, "wave": 4, "yawn": 4, "settle_tv": 6, "settle_headphones": 5, "winddown": 6,
    "asleep": 4, "wake_gentle": 5, "alarm_wake": 3, "jump_rope": 6, "tap": 3, "stop_timer": 3,
}


def spread(items: list, n: int) -> list:
    """n items from the list, evenly spaced, always including the first and the last."""
    if len(items) <= n:
        return items
    return [items[round(i * (len(items) - 1) / (n - 1))] for i in range(n)] if n > 1 else [items[0]]


def process(cid: str, ignore_cut: bool = False) -> dict:
    cells = ROOT / "characters" / "_cells" / cid
    labels = json.loads((cells / "labels.json").read_text(encoding="utf-8"))
    out = ROOT / "characters" / cid
    out.mkdir(parents=True, exist_ok=True)
    for old in out.glob("*.jpg"):
        old.unlink()

    by_anim: dict[str, list[str]] = {a: [] for a in FRAMES}
    for cell_id in sorted(labels):
        info = labels[cell_id]
        if (info.get("cut") and not ignore_cut) or info.get("anim") not in by_anim:
            continue
        by_anim[info["anim"]].append(cell_id)

    lines = [f"# {cid}: frame mapping\n", "| animation | frames | from cells |", "|---|---|---|"]
    summary = {}
    for anim, need in FRAMES.items():
        have = by_anim[anim]
        picked = spread(have, need)
        status = "complete" if len(picked) == need else f"SHORT ({len(picked)}/{need})"
        summary[anim] = (len(have), status)
        if len(picked) == need:
            for i, cell_id in enumerate(picked, start=1):
                shutil.copy(cells / f"{cell_id}.jpg", out / f"{anim}_{i:02d}.jpg")
        lines.append(f"| {anim} | {status} | {', '.join(picked) or 'none'} (of {len(have)} labelled) |")
    (out / "MAPPING.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    return summary


if __name__ == "__main__":
    flags = [a for a in sys.argv[1:] if a.startswith("--")]
    for cid in [a for a in sys.argv[1:] if not a.startswith("--")]:
        s = process(cid, ignore_cut="--ignore-cut" in flags)
        short = [f"{a} ({n} cells)" for a, (n, st) in s.items() if st != "complete"]
        done = [a for a, (_, st) in s.items() if st == "complete"]
        print(f"{cid}: {len(done)}/12 complete" + (f"; short: {', '.join(short)}" if short else ""))
