#!/usr/bin/env python3
"""Writes ONE self-contained Gemini prompt per new character: it describes the character in detail and
asks for every animation frame in a single sprite atlas image. Output: docs/prompts/<id>.md

    python tools/make_atlas_prompts.py

Atlas layout (must match ATLAS in tools/slice_sheet.py): 8 columns x 12 rows of square cells, one
animation per row, left to right. Slice the result with:
    python tools/slice_sheet.py characters/_sheets/<id>/atlas.jpg --atlas --out characters/<id>
"""
from pathlib import Path

from make_prompts import ANIMS  # pose text per animation, shared with the Pillo file

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "prompts"

# Row order top to bottom. Must match slice_sheet.ATLAS.
ROWS = ["idle", "wave", "yawn", "settle_tv", "settle_headphones", "winddown", "asleep",
        "wake_gentle", "alarm_wake", "jump_rope", "tap", "stop_timer"]

CHARACTERS = {
    "moon": dict(
        title="Moon (crescent moon)",
        name="the crescent-moon mascot",
        arm="tiny stubby arms",
        desc=(
            "A plump, chubby CRESCENT MOON creature standing upright. The crescent is thick and pillowy, not a thin sliver, curving like a soft letter C "
            "that opens towards the viewer's right, about as wide as it is tall. Body colour is a soft lavender (#8F9BFF) with a lighter pale-lavender "
            "highlight along the inner curve of the belly. It has two tiny stubby arms with rounded ends (no hands or fingers), two tiny stubby legs with "
            "round feet, and a small floppy indigo (#4B4AA8) nightcap with a white bobble drooping off the upper tip of the crescent. Its face sits on the "
            "wide part of the crescent: two sleepy half-lidded dark oval eyes each with one small white highlight, soft pink oval cheek blush, and a tiny "
            "curved smile. Friendly, calm, drowsy expression."
        ),
    ),
    "owl": dict(
        title="Owl (sleepy owl)",
        name="the sleepy owl mascot",
        arm="small rounded wings that work as its arms",
        desc=(
            "A round, fluffy little OWL with a soft egg-shaped body, standing upright. The head and back are violet (#6C63E8); the chest is a fluffy "
            "lavender (#8F9BFF) with a simple scalloped feather pattern. It has small rounded wings that act as arms (no fingers), two short legs with "
            "amber (#FFB74D) three-toed feet, a small amber beak, and a tiny tuft of two feathers on top of its head. Its face has two big round dark eyes "
            "with one white highlight each and heavy sleepy lavender eyelids half covering them, a faint lighter circular face disc around the eyes, and "
            "soft pink cheek blush. Gentle, sleepy, kind expression."
        ),
    ),
    "star": dict(
        title="Star (star sprite)",
        name="the star mascot",
        arm="short rounded arms (its two side points)",
        desc=(
            "A soft, chubby five-pointed STAR with rounded, blunt, pillowy points like a puffy cookie, standing upright. It is warm amber (#FFB74D) "
            "with a pale-yellow (#FFE9A8) glow filling its centre. The two side points act as short rounded arms (no fingers), the two bottom points act "
            "as short legs with rounded feet, and the top point is the top of its head. Its face is in the centre: two dreamy half-closed dark eyes each "
            "with one white highlight, soft pink cheek blush, and a tiny smile. A single small four-point sparkle floats near one of its upper points. "
            "Warm, dreamy, sleepy expression."
        ),
    ),
    "cloudpup": dict(
        title="Cloud Pup (cloud puppy)",
        name="the cloud puppy mascot",
        arm="short fluffy front paws that work as arms",
        desc=(
            "A small, fluffy PUPPY made of cloud, standing upright on its two back legs like a mascot. The body is off-white (#F4F1FF) with soft "
            "lavender (#8F9BFF) shading and a scalloped, cloud-like outline. It has two floppy cloud-shaped ears, a short curled cloud tail, short fluffy "
            "front paws as arms (no fingers), two stubby back legs, and a tiny amber (#FFB74D) star-shaped nose. Its face has two big sleepy dark eyes "
            "each with one white highlight, soft pink cheek blush, and a gentle closed-mouth smile. Soft, cuddly, drowsy expression."
        ),
    ),
    "wisp": dict(
        title="Wisp (minimal blocky mascot)",
        name="the wisp mascot",
        arm="two small stubby arms",
        desc=(
            "A very simple, minimal MASCOT with a soft rounded-SQUARE body (slightly bulging sides, large corner radius), standing upright on two short "
            "stubby legs, with two small stubby arms. It is a single flat lavender (#8F9BFF) colour with exactly one darker violet (#6C63E8) accent: a small "
            "rounded-square patch on its lower belly. Its face is just two simple solid dark dot eyes and a tiny mouth (no blush, no highlights). Minimal "
            "detail, pixel-art-adjacent charm, calm and friendly."
        ),
    ),
}

STYLE = (
    "Style: flat vector mascot illustration, soft rounded shapes, one consistent thick clean dark-indigo (#2A2766) outline of the same thickness in every "
    "cell, simple flat cel shading with a single soft highlight, friendly and calm. Every limb is the same matte colour as the body, never a different "
    "colour and never glossy. Keep EXACTLY the same character design, proportions, colours and outline in every single cell."
)

PROPS = (
    "Props, drawn in the same style and identical in every cell they appear in: a round teal (#4AA8B0) floor cushion seen from slightly above; a mint-green "
    "(#C8EEE6) blanket; large purple (#6C63E8) over-ear headphones; a red-and-white striped popcorn bucket full of popcorn and loose popped kernels; a small "
    "black TV remote control; a warm amber (#FFB74D) skipping rope with a small purple handle at each end (the character holds the handles in the ends "
    "of its arms); the letter Z in three sizes; two small music notes; a dark-indigo exclamation mark and a dark-indigo question mark."
)

LAYOUT = (
    "LAYOUT (very important): make ONE tall portrait image, aspect ratio 2:3, that is a sprite atlas: a grid of exactly 8 columns by 12 rows of equal-size "
    "SQUARE cells (96 cells). Each ROW is one animation, its frames running left to right from column 1; cells not used by a row stay completely empty flat "
    "magenta. In every cell the character is centred horizontally, standing on an invisible ground line at the same height in every cell of the whole sheet, "
    "and the standing character is the same size (about 60 percent of the cell height) in every cell. Props and the cushion keep the same scale throughout. "
    "Flat solid #FF00FF magenta fills the whole background and every gap; nothing crosses a cell boundary. NO ground shadows, NO drop shadows, NO grid lines, "
    "NO borders, NO labels, NO numbers and NO text anywhere."
)

IN_BETWEEN = (
    "columns 7 and 8 hold two extra in-between poses: column 7 is ONE THIRD of the way from frame 5 (sitting upright) to frame 6 (curled up lying down) "
    "(sitting but leaning back about 30 degrees, pulling the blanket towards its chest, eyes nearly closed); column 8 is TWO THIRDS of the way (reclining "
    "about 70 degrees, head nearly on the cushion, only the head showing above the blanket, eyes almost closed)"
)


def row_text(i: int, anim: str, c: dict) -> str:
    n, _, _, frames, extra = ANIMS[anim]
    pose = "; ".join(f"column {k + 1}: {t.format(n=c['name'], arm=c['arm'])}" for k, t in enumerate(frames))
    text = f"ROW {i} ({anim.replace('_', ' ')}, {n} frames): {pose}."
    if anim == "winddown":
        text += f" Also {IN_BETWEEN}."
    extra = extra.replace("The sixth cell of the grid stays empty magenta.", "").strip()
    if extra:
        text += f" {extra}"
    return text


def master_prompt(c: dict) -> str:
    rows = " ".join(row_text(i + 1, a, c) for i, a in enumerate(ROWS))
    return (
        f"Create a brand-new ORIGINAL mascot character and draw its complete animation set in one image. THE CHARACTER: {c['desc']} "
        f"{STYLE} {PROPS} {LAYOUT} CONTENTS BY ROW. {rows} "
        "Final check before you answer: all 96 cells are the same size, the character looks like the same character in every cell, nobody is cut off, "
        "there are no shadows or text, and the background is flat #FF00FF everywhere."
    )


def write(cid: str, c: dict) -> None:
    d = f"characters/_sheets/{cid}"
    lines = [
        f"# {c['title']}: one prompt for the whole frame set\n",
        "Paste the box below into a new Gemini image chat. Nothing needs attaching: the prompt describes the character itself and asks for every frame in one atlas image.\n",
        f"Save the result as `{d}/atlas.jpg`, then run:\n",
        "```",
        f"python tools/slice_sheet.py {d}/atlas.jpg --atlas --out characters/{cid}",
        f"python tools/pack_character.py {cid} --src characters/{cid} --tweens 1",
        "```",
        "The first command cuts the atlas into frames named like `idle_01.jpg`. The second packs them into the app's drawables and prints which animations were complete; "
        "then register the character in `CharacterPacks.kt` (or ask me to).\n",
        "## The prompt\n",
        "```",
        master_prompt(c),
        "```\n",
        "## If the atlas is not clean\n",
        "A 96-cell atlas is a lot for one image. If cells are tiny or blurry, if frames drift between cells, or if the character changes, regenerate it. "
        "If it keeps failing, ask Gemini in the same chat: \"Redraw only rows 1 to 6 as a 8 by 6 grid, same character, same rules\", then \"rows 7 to 12 as a 8 by 6 grid\", "
        "and slice each half with `--rows 6` and the matching names (I can add a half-atlas mode if you want it).\n",
    ]
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{cid}.md").write_text("\n".join(lines), encoding="utf-8")


if __name__ == "__main__":
    for cid, c in CHARACTERS.items():
        write(cid, c)
    print("wrote", ", ".join(CHARACTERS))
