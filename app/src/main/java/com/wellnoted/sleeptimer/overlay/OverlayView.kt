package com.wellnoted.sleeptimer.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.content.res.ResourcesCompat
import com.wellnoted.sleeptimer.character.CharacterAnim
import com.wellnoted.sleeptimer.character.CharacterDirector
import com.wellnoted.sleeptimer.character.CharacterLogic
import com.wellnoted.sleeptimer.character.CharacterPacks
import com.wellnoted.sleeptimer.character.ClipPlayer
import com.wellnoted.sleeptimer.character.Motion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * The character as a plain Android view, for the system overlay. Calm animations are directed (eat, sway,
 * blink, wave...) by a [ClipPlayer]; the others play their frames in order. It does not use Compose, so it
 * can live in a WindowManager window with no lifecycle owner.
 */
class OverlayView(context: Context) : FrameLayout(context) {
    private class Step(val drawable: Drawable, val ms: Long)

    private val image = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
    private val handler = Handler(Looper.getMainLooper())
    private val drawables = HashMap<String, Drawable?>()

    // Linear mode
    private var steps: List<Step> = emptyList()
    private var index = 0
    private var loop = true
    private var loopStart = 0
    private var breath: ValueAnimator? = null

    // Directed mode
    private var player: ClipPlayer? = null
    private var shownKey: String? = null
    private var lastTick = 0L
    private var clockMs = 0f
    private var packId = ""

    private var key: String? = null

    init {
        addView(image, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        image.pivotX = 0f
    }

    /** Starts playing [anim] of [packId]; does nothing if it is already the one playing. */
    fun show(packId: String, anim: CharacterAnim) {
        val newKey = "$packId/${anim.key}"
        if (newKey == key) return
        key = newKey
        this.packId = packId
        halt()
        resetMotion()

        if (CharacterDirector.usesDirector(anim)) {
            val pack = CharacterPacks.byId(packId) ?: return
            player = ClipPlayer(anim, pack, Random(System.nanoTime()))
            shownKey = null
            lastTick = SystemClock.uptimeMillis()
            tickDirected()
            return
        }
        val built = build(packId, anim)
        steps = built.first
        loopStart = built.second
        loop = anim.loops
        index = 0
        if (steps.isEmpty()) return
        image.setImageDrawable(steps[0].drawable)
        scheduleNext()
        startBreathing(anim)
    }

    fun stop() {
        halt()
        key = null
    }

    private fun halt() {
        handler.removeCallbacksAndMessages(null)
        breath?.cancel()
        breath = null
        player = null
    }

    private fun resetMotion() {
        image.scaleX = 1f
        image.scaleY = 1f
        image.rotation = 0f
        image.translationX = 0f
        image.translationY = 0f
    }

    // ---- directed mode

    private fun tickDirected() {
        val p = player ?: return
        val now = SystemClock.uptimeMillis()
        val dt = (now - lastTick).coerceIn(0L, 100L)
        lastTick = now
        clockMs += dt
        p.advance(dt)

        val (anim, frame) = p.frame()
        val frameKey = "${anim.key}/$frame"
        if (frameKey != shownKey) {
            shownKey = frameKey
            load(CharacterLogic.frameName(packId, anim, frame))?.let { image.setImageDrawable(it) }
        }
        applyMotion(p.motion)
        handler.postDelayed({ tickDirected() }, 40)
    }

    private fun applyMotion(motion: Motion) {
        val t = clockMs / 1000f
        image.pivotX = image.width / 2f
        image.pivotY = image.height.toFloat()
        val dp = resources.displayMetrics.density
        resetMotion()
        when (motion) {
            Motion.BREATHE -> {
                val s = sin(t / 3.8f * 2f * PI.toFloat())
                image.scaleY = 1f + 0.014f * s
                image.scaleX = 1f - 0.007f * s
            }
            Motion.SWAY -> {
                val s = sin(t / 2.4f * 2f * PI.toFloat())
                image.rotation = 4.5f * s
                image.translationX = 4f * dp * s
            }
            Motion.WADDLE -> {
                val s = sin(t / 0.5f * 2f * PI.toFloat())
                image.rotation = 6f * s
                image.translationY = -5f * dp * abs(s)
            }
            Motion.NONE -> Unit
        }
    }

    // ---- linear mode

    private fun scheduleNext() {
        handler.postDelayed({ advance() }, steps[index].ms)
    }

    private fun advance() {
        index = when {
            index + 1 < steps.size -> index + 1
            loop -> loopStart
            else -> return // hold the last frame
        }
        image.setImageDrawable(steps[index].drawable)
        scheduleNext()
    }

    private fun startBreathing(anim: CharacterAnim) {
        val period = CharacterLogic.breathPeriodMs(anim) ?: return
        breath = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = period
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val s = sin(it.animatedFraction * 2f * PI.toFloat())
                image.pivotX = image.width / 2f
                image.pivotY = image.height.toFloat()
                image.scaleY = 1f + 0.014f * s
                image.scaleX = 1f - 0.007f * s
            }
            start()
        }
    }

    private fun build(packId: String, anim: CharacterAnim): Pair<List<Step>, Int> {
        val baseMs = CharacterLogic.frameDurationMs(anim)
        val out = mutableListOf<Step>()
        var loopIndex = 0
        for (n in 1..anim.frames) {
            if (n == anim.loopFrom) loopIndex = out.size
            val tweens = generateSequence(1) { it + 1 }
                .map { k -> load(CharacterLogic.tweenFrameName(packId, anim, n, k)) }
                .takeWhile { it != null }
                .filterNotNull()
                .toList()
            val ms = (baseMs / (tweens.size + 1)).coerceAtLeast(16)
            load(CharacterLogic.frameName(packId, anim, n))?.let { out += Step(it, ms) }
            tweens.forEach { out += Step(it, ms) }
        }
        return out to loopIndex.coerceAtMost((out.size - 1).coerceAtLeast(0))
    }

    private fun load(name: String): Drawable? = drawables.getOrPut(name) {
        val id = resources.getIdentifier(name, "drawable", context.packageName)
        if (id == 0) null else ResourcesCompat.getDrawable(resources, id, null)
    }
}
