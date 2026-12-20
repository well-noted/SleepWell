# Pillo: the remaining frames

What is left after the idle, popcorn, wind-down, asleep and jump-rope sets, Each prompt below is complete on its own: copy its box and upload exactly the files on its **Attach** line. Save sheets under `characters/_sheets/pillo/`.

Run these from the repository root in PowerShell or Git Bash. Create the folder once:
```
mkdir -p characters/_sheets/pillo
```
## 1. tap (3 frames)
**Attach:** `idle_01.jpg`
```
Use the attached reference images as the exact character reference: Pillo is a plump rounded-rectangle PILLOW creature: soft lavender body (#C8CCF5), a short purple stitched seam down the VIEWER'S LEFT side, two small pointed pillow-corner tufts at the top corners, two small solid dark round eyes with one white highlight each, pink oval cheek blush, a tiny curved smile. It has short rounded flap arms with no hands or fingers and EXACTLY TWO short stubby feet. Thick dark-indigo outline, soft flat cel shading. Every limb is the SAME matte colour as the body, never a different colour, never glossy. Keep identical proportions, outline thickness and colours in every cell.

Make ONE image: an animation sprite sheet of Pillo (tap reaction), laid out as a grid of 3 columns by 1 row (3 frames). Every cell is exactly the same size with the character centred in it, the same character scale in every cell, and its feet (or where its feet would touch the ground) on the SAME horizontal line in every cell. Flat solid #FF00FF magenta everywhere between and behind the characters, nothing crossing a cell boundary. NO ground shadow under the character, no gradient, no speckle, no text, no numbers. Standing, no props. Frames: 1: startled by a poke, squashed a little, eyes wide, mouth a small round shape, a dark-indigo exclamation mark above its head; 2: giggling, eyes closed in happy arcs, deeper blush, a tiny sparkle by each cheek; 3: a cheeky wink, one eye closed, one flap arm raised in a small wave.
```
```
python tools/slice_sheet.py characters/_sheets/pillo/tap.jpg --cols 3 --rows 1 --names tap_01,tap_02,tap_03
```
## 2. stop_timer (3 frames)
**Attach:** `idle_01.jpg`
```
Use the attached reference images as the exact character reference: Pillo is a plump rounded-rectangle PILLOW creature: soft lavender body (#C8CCF5), a short purple stitched seam down the VIEWER'S LEFT side, two small pointed pillow-corner tufts at the top corners, two small solid dark round eyes with one white highlight each, pink oval cheek blush, a tiny curved smile. It has short rounded flap arms with no hands or fingers and EXACTLY TWO short stubby feet. Thick dark-indigo outline, soft flat cel shading. Every limb is the SAME matte colour as the body, never a different colour, never glossy. Keep identical proportions, outline thickness and colours in every cell.

Make ONE image: an animation sprite sheet of Pillo (timer stopped), laid out as a grid of 3 columns by 1 row (3 frames). Every cell is exactly the same size with the character centred in it, the same character scale in every cell, and its feet (or where its feet would touch the ground) on the SAME horizontal line in every cell. Flat solid #FF00FF magenta everywhere between and behind the characters, nothing crossing a cell boundary. NO ground shadow under the character, no gradient, no speckle, no text, no numbers. Standing, no props. Frames: 1: puzzled, head tilted, one eye slightly bigger than the other, a dark-indigo question mark above its head; 2: a shrug, both flap arms out to the sides with the ends turned up, eyes half-closed; 3: thumbs-up, Pillo has no fingers so draw a small rounded thumb bump pointing up on the end of one flap arm, eyes closed in happy arcs, tiny sparkle.
```
```
python tools/slice_sheet.py characters/_sheets/pillo/stop_timer.jpg --cols 3 --rows 1 --names stop_timer_01,stop_timer_02,stop_timer_03
```
## 3. wake_gentle frames 3 to 5
**Attach:** `wake_gentle_02.jpg`, `winddown_06.jpg`, `idle_01.jpg`
```
Use the attached reference images as the exact character reference: Pillo is a plump rounded-rectangle PILLOW creature: soft lavender body (#C8CCF5), a short purple stitched seam down the VIEWER'S LEFT side, two small pointed pillow-corner tufts at the top corners, two small solid dark round eyes with one white highlight each, pink oval cheek blush, a tiny curved smile. It has short rounded flap arms with no hands or fingers and EXACTLY TWO short stubby feet. Thick dark-indigo outline, soft flat cel shading. Every limb is the SAME matte colour as the body, never a different colour, never glossy. Keep identical proportions, outline thickness and colours in every cell.

The attached images show the earlier part of this wake-up: same teal cushion, mint blanket and purple over-ear headphones (worn). Make ONE image: a sprite sheet of 3 frames in a grid of 3 columns by 1 row continuing the wake-up. Every cell is exactly the same size with the character centred in it, the same character scale in every cell, and its feet (or where its feet would touch the ground) on the SAME horizontal line in every cell. Flat solid #FF00FF magenta everywhere between and behind the characters, nothing crossing a cell boundary. NO ground shadow under the character, no gradient, no speckle, no text, no numbers. Frames: 1: sitting up, the blanket sliding off into a pile at its lap, one flap arm rubbing its eye, still sleepy; 2: a big wake-up stretch, both arms overhead, eyes squeezed shut, mouth wide in a yawn, blanket at its lap; 3: standing off the cushion with NO cushion and NO blanket in the cell, headphones still on, bright wide eyes, a big happy smile, one flap arm raised in a wave. Keep the headphones on in all three.
```
```
python tools/slice_sheet.py characters/_sheets/pillo/wake_gentle.jpg --cols 3 --rows 1 --names wake_gentle_03,wake_gentle_04,wake_gentle_05
```
## 4. alarm_wake frames 2 and 3
**Attach:** `alarm_wake_01.jpg`, `idle_01.jpg`
```
Use the attached reference images as the exact character reference: Pillo is a plump rounded-rectangle PILLOW creature: soft lavender body (#C8CCF5), a short purple stitched seam down the VIEWER'S LEFT side, two small pointed pillow-corner tufts at the top corners, two small solid dark round eyes with one white highlight each, pink oval cheek blush, a tiny curved smile. It has short rounded flap arms with no hands or fingers and EXACTLY TWO short stubby feet. Thick dark-indigo outline, soft flat cel shading. Every limb is the SAME matte colour as the body, never a different colour, never glossy. Keep identical proportions, outline thickness and colours in every cell.

Image 1 shows Pillo jolted upright by an alarm, on the teal cushion with the mint blanket, purple headphones on. Make ONE image: a sprite sheet of 2 frames in a grid of 2 columns by 1 row continuing from it. Every cell is exactly the same size with the character centred in it, the same character scale in every cell, and its feet (or where its feet would touch the ground) on the SAME horizontal line in every cell. Flat solid #FF00FF magenta everywhere between and behind the characters, nothing crossing a cell boundary. NO ground shadow under the character, no gradient, no speckle, no text, no numbers. Frames: 1: mid-leap off the cushion, both flap arms thrown up, feet off the cushion, the blanket flying off to one side, headphones still on, eyes wide, mouth a surprised-but-happy round shape, two or three short motion lines under its feet (the cushion small in the lower part of the cell); 2: landed on the ground with NO cushion and NO blanket, headphones still on, one flap arm raised in a small victory fist-pump, big confident smile, a tiny sparkle beside its head.
```
```
python tools/slice_sheet.py characters/_sheets/pillo/alarm_wake.jpg --cols 2 --rows 1 --names alarm_wake_02,alarm_wake_03
```
## 5. Single frames (one image each, no slicing)

These need one specific reference each, so use the single-frame prompts in `characters/MANIFEST.md` (headings wave_04, yawn_04, settle_headphones_01). Save each result straight into `characters/` with that name:
```
characters/wave_04.jpg
characters/yawn_04.jpg
characters/settle_headphones_01.jpg
```
## 6. Hand-made in-betweens (optional but recommended)

The sitting to lying prompts (`winddown_05_t1`, `winddown_05_t2`) and the standing to sitting ones (`settle_tv_01_t1`, `_t2`) are in `characters/MANIFEST.md`. Save them as `characters/winddown_05_t1.jpg` etc.

## 7. Pack

```
python tools/pack_character.py pillo --tweens 1
```
It prints which animations were complete. Then tell me, and I'll register them (or add them to `CharacterPacks.kt` yourself) and rebuild.
