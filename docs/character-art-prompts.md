# SleepWise character: Gemini image prompts

App palette: pure black background, moon-lavender `#8F9BFF`, dial blue `#8FB8FF`, violet `#6C63E8`, warm amber accent `#FFB74D`.

## Tips before you start

- **Transparency:** Gemini can't output real alpha. Every prompt asks for a flat, solid **#FF00FF magenta** background so it's trivial to key out (I can write a script to turn magenta into transparent PNGs). Don't let the character use magenta.
- **Consistency:** generate the options in *separate chats*. Once you pick one, start a **new chat**, upload the chosen image as the reference, and run the frame prompts in that same chat. Re-attach the reference if drift starts.
- **One frame per image.** Sprite sheets from Gemini are inconsistent; single frames at 1:1 are much more reliable. Generate 2-3 candidates per frame and keep the best.
- If a frame has the wrong proportions, reply "same character, same size and proportions as the reference, redo" rather than rewriting.

---

## Part 1: Character options

Shared style suffix (already included in each prompt below): *"Flat vector mascot illustration, soft rounded shapes, thick clean dark-indigo outline, simple cel shading, friendly and calm, big expressive eyes, full body, centred, front-facing 3/4 view, plain solid #FF00FF magenta background, no text, no shadow on the ground, square 1:1."*

**A. Crescent Moon** (nods to the app icon)
> A mascot character: a chubby crescent moon with tiny stubby arms and legs, wearing a small floppy nightcap with a bobble. Body colour soft lavender #8F9BFF with a lighter belly highlight, rosy cheeks, sleepy half-lidded friendly eyes. Flat vector mascot illustration, soft rounded shapes, thick clean dark-indigo outline, simple cel shading, full body, centred, front-facing 3/4 view, plain solid #FF00FF magenta background, no text, no ground shadow, square 1:1.

**B. Pillow Blob**
> A mascot character: a small squishy rounded-rectangle pillow creature with stubby arms and legs, pillow-corner tufts like tiny ears, a stitched seam down one side. Colour pale periwinkle #8FB8FF with a violet #6C63E8 stitch line, small gentle eyes, a tiny smile. Flat vector mascot illustration, soft rounded shapes, thick clean dark-indigo outline, simple cel shading, full body, centred, front-facing 3/4 view, plain solid #FF00FF magenta background, no text, no ground shadow, square 1:1.

**C. Sleepy Owl**
> A mascot character: a round fluffy owl with small wings that work as arms, short legs, big round eyes with heavy sleepy eyelids, and a tiny tuft on its head. Colours: violet #6C63E8 body, lavender #8F9BFF chest feathers, amber #FFB74D beak and feet. Flat vector mascot illustration, soft rounded shapes, thick clean dark-indigo outline, simple cel shading, full body, centred, front-facing 3/4 view, plain solid #FF00FF magenta background, no text, no ground shadow, square 1:1.

**D. Star Sprite**
> A mascot character: a soft five-pointed rounded star with a cute face, tiny arms and legs, and a little sparkle near it. Colour warm amber #FFB74D with a pale-yellow centre glow, dreamy half-closed eyes, rosy cheeks. Flat vector mascot illustration, soft rounded shapes, thick clean dark-indigo outline, simple cel shading, full body, centred, front-facing 3/4 view, plain solid #FF00FF magenta background, no text, no ground shadow, square 1:1.

**E. Cloud Pup**
> A mascot character: a small fluffy cloud-shaped puppy with floppy cloud ears, a little curled tail, stubby legs, and a tiny star-shaped nose. Colour off-white with lavender #8F9BFF shading, big sleepy eyes, a gentle smile. Flat vector mascot illustration, soft rounded shapes, thick clean dark-indigo outline, simple cel shading, full body, centred, front-facing 3/4 view, plain solid #FF00FF magenta background, no text, no ground shadow, square 1:1.

**F. Minimal Wisp** (simplest to animate, most "Claude Code mascot" in spirit)
> A mascot character: a very simple blocky-rounded body shape, like a small soft rounded square with two stubby legs and two small arms, a pair of simple dot eyes, a tiny mouth. Single flat lavender #8F9BFF colour with one darker violet #6C63E8 accent, minimal detail, pixel-art-adjacent charm. Flat vector mascot illustration, thick clean dark-indigo outline, full body, centred, front-facing, plain solid #FF00FF magenta background, no text, no ground shadow, square 1:1.

Pick one (or tell me "A, but with the hat from E") and carry on.

---

## Part 2: Frame prompts for the chosen character

Use this **prefix** on every prompt (in the same chat as the reference image):

> Use the attached character exactly as designed: same colours, proportions, outline thickness and art style. New pose only. Plain solid #FF00FF magenta background, character centred with the same scale and ground position as the reference, square 1:1, no text, no ground shadow. Pose:

Frames are grouped by animation. Numbers are the filenames I'll expect (`<anim>_<nn>.png`). Keep the character's feet on the same baseline in every frame; that is what makes the animation stable.

### 1. `idle` (loops, 2 frames)
1. Standing neutral, eyes open, arms relaxed at sides, body at its normal height.
2. Same pose but body slightly lower and squashed ~3% (breathing out), eyes blinking halfway.

### 2. `wave` (app opened, plays once, 4 frames)
1. Eyes widening, right arm starting to lift.
2. Right arm raised to shoulder height, open smile.
3. Arm raised high, waving, tilted to the left, happy squint.
4. Arm raised high, waving, tilted to the right, happy squint.

### 3. `yawn` (app opened late at night, alternative to wave, 4 frames)
1. Eyes half-closed, mouth starting to open.
2. Mouth wide open mid-yawn, eyes squeezed shut, both arms starting to rise.
3. Peak yawn, arms stretched overhead, mouth wide.
4. Mouth closing, eyes watery and half open, arms lowering.

### 4. `settle_tv` (timer set, variant A, 6 frames)
1. Holding a bowl of popcorn that has just appeared, looking pleased.
2. Sitting down on a small floor cushion, bowl in lap.
3. Holding a small TV remote out to the right (off-screen TV), glow of screen light on its face.
4. Eating popcorn, cheeks slightly puffed, eyes on the screen (screen light, blue-ish, on face).
5. Same, tossing a popcorn kernel up.
6. Same, catching the kernel in its mouth.

> Draw the TV *in the frame* in a separate pass: ask for "a small retro TV with a glowing screen, same style, magenta background" as `prop_tv.png` so I can place it behind the character.

### 5. `settle_headphones` (timer set, variant B, 5 frames)
1. Holding large over-ear headphones up in both hands, curious.
2. Putting the headphones on, arms raised to the ears.
3. Headphones on, eyes closed, serene smile, small music notes floating (2 notes).
4. Swaying left, eyes closed, notes floating.
5. Swaying right, eyes closed, notes floating.

### 6. `winddown` (timer nearly done, 6 frames)
1. Yawning, rubbing one eye, holding the edge of a small blanket.
2. Pulling the blanket up to its chest.
3. Blanket up to its chin, only head and hands visible, heavy eyelids.
4. Big stretch under the blanket, arms up, eyes squeezed shut, mouth in a yawn.
5. Settling back down, blanket tucked around, eyes nearly closed.
6. Curled up, eyes closed, tiny smile.

### 7. `asleep` (timer finished, waits to be woken, loops, 4 frames)
1. Curled up under the blanket, eyes closed, one small "z" above the head.
2. Same, body slightly raised (inhale), two "z" above the head.
3. Same, body at normal height, three "z" of increasing size above the head.
4. Body slightly lowered (exhale), one "z" fading.

### 8. `wake_gentle` (user wakes it by tapping, plays once, 5 frames)
1. Asleep, one eye cracking open.
2. Both eyes open but sleepy, blanket still on.
3. Sitting up, blanket sliding off, rubbing eyes.
4. Big stretch, mouth in a yawn, arms overhead.
5. Standing, bright eyes, small happy wave.

### 9. `alarm_wake` (alarm rings, character is awake and excited, 3 frames)
1. Jolted upright, eyes huge, tiny motion lines around the head.
2. Jumping off the bed with a surprised-happy face, both arms up.
3. Landed, big smile, one fist raised in triumph.

### 10. `jump_rope` (awake celebration loop, 6 frames)
1. Holding a skipping rope in both hands, rope down behind the feet, knees slightly bent.
2. Rope swinging up behind, body starting to rise.
3. Rope overhead, feet just off the ground, happy open mouth.
4. Rope coming down in front, feet well off the ground, peak of the jump.
5. Rope under the feet, landing, knees bent.
6. Rope on the ground in front, recovering, big grin.

### 11. `tap` (tapped while awake, plays once, 3 frames)
1. Surprised, eyes wide, body squashed slightly, small "!" above the head.
2. Giggling, eyes shut in a happy curve, blush.
3. Back to neutral with a small wink.

### 12. `stop_timer` (timer cancelled, 3 frames)
1. Looks up from what it was doing, confused head tilt, small "?" above.
2. Shrugs, arms out.
3. Gives a small thumbs-up.

### Props (separate, optional, magenta background, consistent art style)
- `prop_tv.png` retro TV, glowing screen
- `prop_popcorn.png` striped popcorn bowl
- `prop_blanket.png` folded blanket in violet with a star pattern
- `prop_headphones.png` over-ear headphones
- `prop_zzz.png` three stacked "Z" letters, increasing size
- `prop_notes.png` two floating music notes
- `prop_rope.png` jump rope, loop shape

**Total: 51 frames + 7 props.** The core set to get moving first is `idle`, `wave`, `settle_tv` or `settle_headphones` (whichever you prefer), `winddown`, `asleep`, `wake_gentle`, `alarm_wake`, `jump_rope`. The rest can follow.

When you have the images, drop them in `docs/character/<anim>_<nn>.png` and tell me; I'll key out the magenta, trim and pack them into an Android frame-animation resource set.
