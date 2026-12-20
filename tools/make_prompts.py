#!/usr/bin/env python3
"""Writes copy-and-paste Gemini prompts (and the matching slice commands) for every character's
animation set, as one markdown file per character in docs/prompts/.

    python tools/make_prompts.py

Workflow it describes, per character:
  0. Attach the chosen design image to every prompt.
  1. Generate ONE props sheet and attach it to every later prompt too (props then match everywhere).
  2. One sprite-sheet prompt per animation. Save each sheet to characters/_sheets/<id>/<anim>.jpg
  3. Slice it with the command printed under the prompt (tools/slice_sheet.py).
  4. Pack with tools/pack_character.py and register the pack in CharacterPacks.kt.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "prompts"

# id -> how to describe the character in prompts. Edit freely; re-run to regenerate the files.
CHARACTERS = {
    "moon": dict(
        name="the crescent moon",
        desc="a chubby crescent-moon creature with tiny stubby arms and legs, wearing a small floppy nightcap with a bobble; soft lavender body (#8F9BFF) with a lighter belly highlight, rosy cheeks, sleepy half-lidded friendly eyes",
        arm="tiny stubby arms", foot="two tiny stubby legs", design="Option A (crescent moon)",
    ),
    "owl": dict(
        name="the owl",
        desc="a round fluffy owl with small wings that work as arms, short legs, big round eyes with heavy sleepy eyelids and a tiny tuft on its head; violet (#6C63E8) body, lavender (#8F9BFF) chest feathers, amber (#FFB74D) beak and feet",
        arm="small wings (its arms)", foot="two short legs with amber feet", design="Option C (sleepy owl)",
    ),
    "star": dict(
        name="the star",
        desc="a soft five-pointed rounded star with a cute face and tiny arms and legs; warm amber (#FFB74D) with a pale-yellow centre glow, dreamy half-closed eyes, rosy cheeks",
        arm="tiny arms", foot="two tiny legs", design="Option D (star sprite)",
    ),
    "cloudpup": dict(
        name="the cloud pup",
        desc="a small fluffy cloud-shaped puppy with floppy cloud ears, a little curled tail, stubby legs and a tiny star-shaped nose; off-white with lavender (#8F9BFF) shading, big sleepy eyes, a gentle smile",
        arm="short fluffy front paws (its arms)", foot="two stubby back legs", design="Option E (cloud pup)",
    ),
    "wisp": dict(
        name="the wisp",
        desc="a very simple blocky-rounded body shape like a small soft rounded square, with two stubby legs, two small arms, a pair of simple dot eyes and a tiny mouth; single flat lavender (#8F9BFF) colour with one darker violet (#6C63E8) accent, minimal detail",
        arm="two small arms", foot="two stubby legs", design="Option F (minimal wisp)",
    ),
}

PROPS = (
    "a round teal (#4AA8B0) floor cushion; a mint-green (#C8EEE6) blanket; a pair of large purple (#6C63E8) over-ear headphones; "
    "a red-and-white striped popcorn bucket full of popcorn; a few loose popcorn kernels; a small black TV remote control; "
    "a skipping rope in warm amber (#FFB74D) with a small purple handle at each end; the letters Z in three sizes; two music notes; "
    "a dark-indigo exclamation mark and a dark-indigo question mark"
)

# anim -> (frames, cols, rows, [(frame text)...], extra attach hint)
ANIMS = {
    "idle": (2, 2, 1, [
        "standing neutral, eyes open, {arm} relaxed at the sides, body at its normal height",
        "the same pose but the body slightly lower and squashed about 3 percent (breathing out), eyes half-blinking",
    ], ""),
    "wave": (4, 2, 2, [
        "standing, eyes widening, one arm just starting to lift",
        "one arm raised to shoulder height, open smile",
        "one arm raised high and tilted outward to the viewer's right, waving, happy squint",
        "one arm raised high and tilted outward to the viewer's left, waving, happy squint",
    ], ""),
    "yawn": (4, 2, 2, [
        "standing, eyes half-closed, mouth starting to open",
        "mouth wide open mid-yawn, eyes squeezed shut, both arms starting to rise",
        "peak of the yawn, both arms stretched overhead, mouth wide open",
        "mouth closing into a small round shape, eyes watery and half open, arms lowering",
    ], ""),
    "settle_tv": (6, 3, 2, [
        "standing, holding the popcorn bucket in front of its body, no cushion, looking pleased",
        "sitting on the teal cushion with the bucket in its lap",
        "sitting on the cushion holding the TV remote out to one side, a soft blue glow of screen light on its face",
        "eating popcorn: one arm brings a single kernel to its mouth, cheeks slightly puffed, one loose kernel above its head",
        "tossing a popcorn kernel up into the air with one arm, eyes tracking it",
        "catching the kernel in its open mouth, head tipped back, eyes closed with happy curves",
    ], "Both arms stay the SAME colour as the body in every frame."),
    "settle_headphones": (5, 3, 2, [
        "standing, no cushion, looking curiously at a pair of purple over-ear headphones held up in front of it with both arms (not worn yet)",
        "putting the headphones on, both arms raised to the sides of its head",
        "sitting on the teal cushion, headphones on, eyes closed, serene smile, two music notes floating nearby",
        "swaying slightly to the viewer's left, eyes closed, headphones on, music notes floating",
        "swaying slightly to the viewer's right, eyes closed, headphones on, music notes floating",
    ], "The sixth cell of the grid stays empty magenta."),
    "winddown": (6, 3, 2, [
        "sitting on the teal cushion, yawning and rubbing one eye, holding the edge of the mint blanket in its lap",
        "pulling the blanket up to its chest, eyes heavy",
        "blanket pulled up to its chin, only head and hands visible, very sleepy eyes",
        "a big stretch under the blanket, arms up, eyes squeezed shut, mouth in a yawn",
        "settling back down, blanket tucked around it, eyes nearly closed",
        "curled up on its side on the cushion under the blanket, eyes closed, a tiny smile",
    ], "No headphones in these frames."),
    "asleep": (4, 2, 2, [
        "curled up asleep on its side on the teal cushion under the mint blanket, one small z above its head",
        "the same pose with the body slightly raised (breathing in), two z above its head",
        "the same pose at normal height, three z of increasing size above its head",
        "the same pose with the body slightly lowered (breathing out), one z fading",
    ], "Exactly the same cushion and blanket in all four cells; only the breathing and the z letters change. No headphones."),
    "wake_gentle": (5, 3, 2, [
        "lying asleep on the cushion under the blanket, one eye just cracking open",
        "both eyes open but sleepy, still under the blanket",
        "sitting up, the blanket sliding off, rubbing its eyes",
        "a big stretch with both arms overhead, mouth in a yawn",
        "standing, with NO cushion and NO blanket in the cell, bright eyes, a small happy wave",
    ], "The sixth cell of the grid stays empty magenta. No headphones."),
    "alarm_wake": (3, 3, 1, [
        "jolted upright on the cushion, eyes huge, tiny motion lines around its head, the blanket lifting",
        "mid-leap off the cushion with both arms up and the blanket flying off, a surprised-but-happy face",
        "landed on the ground with NO cushion in the cell, one arm raised in a small victory fist-pump, big smile",
    ], "No headphones."),
    "jump_rope": (6, 3, 2, [
        "ready position, knees slightly bent, rope lying on the ground behind its feet",
        "rope swinging up behind it, body starting to rise",
        "rope overhead, feet just off the ground, happy open mouth",
        "peak of the jump, feet clearly off the ground, rope coming down in front of its face, eyes in happy arcs",
        "rope passing under its feet, landing with knees bent",
        "recovery, rope on the ground in front, a big proud grin, ready to loop back to the first frame",
    ], "The character holds the rope handles in the ends of its arms. No cushion, no headphones."),
    "tap": (3, 3, 1, [
        "startled by a poke: squashed a little, eyes wide, mouth a small round shape, a dark-indigo exclamation mark above its head",
        "giggling: eyes closed in happy arcs, deeper blush, a tiny sparkle by each cheek",
        "a cheeky wink: one eye closed, one arm raised in a small wave",
    ], "Standing, no props."),
    "stop_timer": (3, 3, 1, [
        "puzzled: head tilted, one eye slightly bigger than the other, a dark-indigo question mark above its head",
        "a shrug: both arms out to the sides with the ends turned up, eyes half-closed",
        "thumbs-up: one arm raised in front with a small rounded thumb bump pointing up, eyes closed in happy arcs, tiny sparkle",
    ], "Standing, no props."),
}

RULES = (
    "Every cell is exactly the same size with the character centred in it, the same character scale in every cell, and its feet "
    "(or where its feet would touch the ground) on the SAME horizontal line in every cell. Flat solid #FF00FF magenta everywhere "
    "between and behind the characters, nothing crossing a cell boundary. NO ground shadow under the character, no gradient, no speckle, no text, no numbers."
)


def shared(c, ref="the attached design image", props=True) -> str:
    text = (
        f"Use {ref} as the exact character reference: {c['name']} is {c['desc']}. It has {c['arm']} and {c['foot']}. "
        "Thick dark-indigo outline, soft flat cel shading. Every limb is the SAME matte colour as the body, never a different colour, never glossy. "
        "Keep identical proportions, outline thickness and colours in every cell."
    )
    if props:
        text += " Use the attached props sheet for every prop so the props look identical in every animation."
    return text


def sheet_prompt(c, anim) -> str:
    n, cols, rows, frames, extra = ANIMS[anim]
    pose = " ".join(f"{i + 1}: {t.format(n=c['name'], arm=c['arm'])};" for i, t in enumerate(frames))
    body = (
        f"Make ONE image: an animation sprite sheet of {c['name']} ({anim.replace('_', ' ')}), laid out as a grid of {cols} columns by {rows} rows "
        f"({n} frames), read left to right then top to bottom. {RULES} Frames in order: {pose} {extra}"
    ).strip()
    return f"{shared(c)}\n\n{body}"


def slice_cmd(cid, anim) -> str:
    n, cols, rows, _, _ = ANIMS[anim]
    names = ",".join(f"{anim}_{i:02d}" for i in range(1, n + 1))
    return (
        f"python tools/slice_sheet.py characters/_sheets/{cid}/{anim}.jpg --cols {cols} --rows {rows} "
        f"--names {names} --out characters/{cid}"
    )


def write_character(cid, c) -> None:
    d = f"characters/_sheets/{cid}"
    out = [
        f"# {cid}: full animation set ({c['design']})\n",
        f"Save your chosen design image as `{d}/design.jpg` first. Every prompt below is complete on its own: "
        "copy the text in its box, and upload exactly the files on its **Attach** line. "
        f"Save each result where its **Save as** line says, then run the command under it.\n",
        "If a sheet comes back inconsistent (different sizes, drifting colours, shadows), regenerate it. "
        "If it keeps failing, fall back to single frames using the pattern in `characters/MANIFEST.md`.\n",
        "## 1. Props sheet\n",
        f"**Attach:** `design.jpg`  \n**Save as:** `{d}/props.jpg`\n",
        "```",
        f"{shared(c, props=False)} Make ONE image: a prop sheet on flat #FF00FF magenta, props spread out with wide gaps, none touching, drawn in the same flat cel-shaded style with thick dark-indigo outlines and NO ground shadows, and NO character in it. Props: {PROPS}.",
        "```",
        "",
        "## 2. Animation sheets\n",
        "A 5-frame sheet leaves its last grid cell empty; the slicer ignores it.\n",
    ]
    for anim in ANIMS:
        out += [
            f"### {anim}\n",
            f"**Attach:** `design.jpg`, `props.jpg`  \n**Save as:** `{d}/{anim}.jpg`\n",
            "```",
            sheet_prompt(c, anim),
            "```",
            "Then slice:",
            "```",
            slice_cmd(cid, anim),
            "```",
            "",
        ]
    ref = "the attached Frame A and Frame B images"
    out += [
        "## 3. Hand-made in-between frames (sitting upright to lying down)\n",
        f"Generate this after the winddown sheet is sliced.\n\n**Attach, in this order:** 1. `characters/{cid}/winddown_05.jpg` (Frame A), 2. `characters/{cid}/winddown_06.jpg` (Frame B)  \n**Save as:** `{d}/winddown_inbetween.jpg`\n",
        "```",
        f"{shared(c, ref=ref, props=False)} Image 1 is Frame A: sitting upright on the cushion with the blanket in its lap. Image 2 is Frame B: curled up asleep on its side under the blanket. "
        "Make ONE image of 2 frames in a grid of 2 columns by 1 row, same cell size and scale, feet on one line, flat magenta between and NO ground shadow. "
        "Frame 1 is the pose ONE THIRD of the way from A to B: still sitting but leaning back about 30 degrees, pulling the blanket towards its chest, eyes nearly closed. "
        "Frame 2 is HALFWAY between A and B: reclining at about 70 degrees, head nearly on the cushion, only the head showing above the blanket, eyes almost closed. Same cushion and blanket as the references.",
        "```",
        "Then slice:",
        "```",
        f"python tools/slice_sheet.py {d}/winddown_inbetween.jpg --cols 2 --rows 1 --names winddown_05_t1,winddown_05_t2 --out characters/{cid}",
        "```",
        "",
        "## 4. Pack and register\n",
        "```",
        f"python tools/pack_character.py {cid} --src characters/{cid} --tweens 1",
        "```",
        f"It prints which animations were complete. Add `CharacterPack(id = \"{cid}\", displayName = \"<name>\", animations = setOf(...))` to `CharacterPacks.kt` (or ask me to) and rebuild.",
        "",
    ]
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{cid}.md").write_text("\n".join(out), encoding="utf-8")


def write_pillo_remaining() -> None:
    c = dict(
        name="Pillo",
        desc="a plump rounded-rectangle PILLOW creature: soft lavender body (#C8CCF5), a short purple stitched seam down the VIEWER'S LEFT side, two small pointed pillow-corner tufts at the top corners, two small solid dark round eyes with one white highlight each, pink oval cheek blush, a tiny curved smile",
        arm="short rounded flap arms with no hands or fingers", foot="EXACTLY TWO short stubby feet", design="Pillo",
    )
    out = [
        "# Pillo: the remaining frames\n",
        "What is left after the idle, popcorn, wind-down, asleep and jump-rope sets, "
        "Each prompt below is complete on its own: copy its box and upload exactly the files on its **Attach** line. Save sheets under `characters/_sheets/pillo/`.\n",
        "Run these from the repository root in PowerShell or Git Bash. Create the folder once:",
        "```",
        "mkdir -p characters/_sheets/pillo",
        "```",
        "## 1. tap (3 frames)\n**Attach:** `idle_01.jpg`",
        "```",
        shared(c, ref="the attached reference images", props=False) + "\n\n" + (
            "Make ONE image: an animation sprite sheet of Pillo (tap reaction), laid out as a grid of 3 columns by 1 row (3 frames). " + RULES + " " +
            "Standing, no props. Frames: 1: startled by a poke, squashed a little, eyes wide, mouth a small round shape, a dark-indigo exclamation mark above its head; "
            "2: giggling, eyes closed in happy arcs, deeper blush, a tiny sparkle by each cheek; 3: a cheeky wink, one eye closed, one flap arm raised in a small wave."),
        "```",
        "```",
        "python tools/slice_sheet.py characters/_sheets/pillo/tap.jpg --cols 3 --rows 1 --names tap_01,tap_02,tap_03",
        "```",
        "## 2. stop_timer (3 frames)\n**Attach:** `idle_01.jpg`",
        "```",
        shared(c, ref="the attached reference images", props=False) + "\n\n" + (
            "Make ONE image: an animation sprite sheet of Pillo (timer stopped), laid out as a grid of 3 columns by 1 row (3 frames). " + RULES + " " +
            "Standing, no props. Frames: 1: puzzled, head tilted, one eye slightly bigger than the other, a dark-indigo question mark above its head; "
            "2: a shrug, both flap arms out to the sides with the ends turned up, eyes half-closed; "
            "3: thumbs-up, Pillo has no fingers so draw a small rounded thumb bump pointing up on the end of one flap arm, eyes closed in happy arcs, tiny sparkle."),
        "```",
        "```",
        "python tools/slice_sheet.py characters/_sheets/pillo/stop_timer.jpg --cols 3 --rows 1 --names stop_timer_01,stop_timer_02,stop_timer_03",
        "```",
        "## 3. wake_gentle frames 3 to 5\n**Attach:** `wake_gentle_02.jpg`, `winddown_06.jpg`, `idle_01.jpg`",
        "```",
        shared(c, ref="the attached reference images", props=False) + "\n\n" + (
            "The attached images show the earlier part of this wake-up: same teal cushion, mint blanket and purple over-ear headphones (worn). "
            "Make ONE image: a sprite sheet of 3 frames in a grid of 3 columns by 1 row continuing the wake-up. " + RULES + " " +
            "Frames: 1: sitting up, the blanket sliding off into a pile at its lap, one flap arm rubbing its eye, still sleepy; "
            "2: a big wake-up stretch, both arms overhead, eyes squeezed shut, mouth wide in a yawn, blanket at its lap; "
            "3: standing off the cushion with NO cushion and NO blanket in the cell, headphones still on, bright wide eyes, a big happy smile, one flap arm raised in a wave. Keep the headphones on in all three."),
        "```",
        "```",
        "python tools/slice_sheet.py characters/_sheets/pillo/wake_gentle.jpg --cols 3 --rows 1 --names wake_gentle_03,wake_gentle_04,wake_gentle_05",
        "```",
        "## 4. alarm_wake frames 2 and 3\n**Attach:** `alarm_wake_01.jpg`, `idle_01.jpg`",
        "```",
        shared(c, ref="the attached reference images", props=False) + "\n\n" + (
            "Image 1 shows Pillo jolted upright by an alarm, on the teal cushion with the mint blanket, purple headphones on. "
            "Make ONE image: a sprite sheet of 2 frames in a grid of 2 columns by 1 row continuing from it. " + RULES + " " +
            "Frames: 1: mid-leap off the cushion, both flap arms thrown up, feet off the cushion, the blanket flying off to one side, headphones still on, eyes wide, mouth a surprised-but-happy round shape, two or three short motion lines under its feet (the cushion small in the lower part of the cell); "
            "2: landed on the ground with NO cushion and NO blanket, headphones still on, one flap arm raised in a small victory fist-pump, big confident smile, a tiny sparkle beside its head."),
        "```",
        "```",
        "python tools/slice_sheet.py characters/_sheets/pillo/alarm_wake.jpg --cols 2 --rows 1 --names alarm_wake_02,alarm_wake_03",
        "```",
        "## 5. Single frames (one image each, no slicing)\n",
        "These need one specific reference each, so use the single-frame prompts in `characters/MANIFEST.md` (headings wave_04, yawn_04, settle_headphones_01). "
        "Save each result straight into `characters/` with that name:",
        "```",
        "characters/wave_04.jpg\ncharacters/yawn_04.jpg\ncharacters/settle_headphones_01.jpg",
        "```",
        "## 6. Hand-made in-betweens (optional but recommended)\n",
        "The sitting to lying prompts (`winddown_05_t1`, `winddown_05_t2`) and the standing to sitting ones (`settle_tv_01_t1`, `_t2`) are in `characters/MANIFEST.md`. Save them as `characters/winddown_05_t1.jpg` etc.\n",
        "## 7. Pack\n",
        "```",
        "python tools/pack_character.py pillo --tweens 1",
        "```",
        "It prints which animations were complete. Then tell me, and I'll register them (or add them to `CharacterPacks.kt` yourself) and rebuild.",
        "",
    ]
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "pillo-remaining.md").write_text("\n".join(out), encoding="utf-8")


if __name__ == "__main__":
    # The other characters now get one master prompt each: see tools/make_atlas_prompts.py
    write_pillo_remaining()
    print("wrote", ", ".join(sorted(p.name for p in OUT.glob("*.md"))))
