package com.kigtts.next.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.abs

internal data class WelcomePose(
    val alpha: Float = 0f,
    val entranceY: Float = 0f,
    val aim: Offset = Offset.Zero,
    val head: Offset = Offset.Zero,
    val headRoll: Float = 0f,
    val gaze: Offset = Offset.Zero,
    val bodyShift: Offset = Offset.Zero,
    val bodyRoll: Float = 0f,
    val strandAngles: List<Offset> = emptyList(),
    val armRoll: Float = 0f,
    val elbow: Float = 0f,
    val wrist: Float = 0f,
    val cuff: Float = 0f,
    val sleeve: Float = 0f,
    val breath: Float = 0f,
    val leftEar: Float = 0f,
    val rightEar: Float = 0f,
    val leftStretch: Float = 0f,
    val rightStretch: Float = 0f,
    val zipper: Float = 0f,
    val eyeOpen: Float = 1f,
    val rightEyeOpen: Float = 1f,
    val squeeze: Boolean = false,
)

internal class WelcomeMotion {
    var pose by mutableStateOf(WelcomePose())
        private set
    private var held: Offset? = null
    private var hover: Offset? = null
    private var anchor = Offset.Zero
    private var part = WelcomePart.BODY
    private var aim = Offset.Zero
    private var restingGravity = Offset.Zero
    private var stableSample = Offset.Zero
    private var stillTime = 0f
    private var age = 0f
    private val headX = oscillator(1.28f, .92f)
    private val roll = oscillator(1.18f, .86f)
    private val rise = oscillator(.88f, .94f)
    private val irisX = oscillator(3.15f, .93f)
    private val irisY = oscillator(3.05f, .92f)
    private var releaseAge = Float.NEGATIVE_INFINITY
    private var pullAngle = 0f
    private var pullSpeed = 0f
    private var pullBias = 0f
    private val headY = oscillator(1.39f, .94f)
    private val torso = oscillator(.81f, .88f)
    private val left = WelcomeSpring(116f, 10f)
    private val right = WelcomeSpring(95f, 9f)
    private val leftStretch = WelcomeSpring(114f, 12f)
    private val rightStretch = WelcomeSpring(98f, 11f)
    private val chains = WelcomeStrand.entries.map(::WelcomeChain)
    private val arm = oscillator(1.02f,.78f)
    private val elbow = oscillator(1.23f,.71f)
    private val wrist = oscillator(1.58f,.54f)
    private val cuff = oscillator(1.71f,.46f)
    private val sleeve = oscillator(1.15f,.68f)


    fun press(position: Offset): Boolean {
        if (position.x !in 80f..1540f || position.y !in 8f..1140f) return false
        anchor = position
        held = position
        part = when {
            position.x in 510f..830f && position.y in 145f..535f -> WelcomePart.LEFT_EAR
            position.x in 1170f..1510f && position.y in 145f..560f -> WelcomePart.RIGHT_EAR
            position.x in 1048f..1130f && position.y in 731f..850f -> WelcomePart.ZIPPER
            else -> WelcomePart.BODY
        }
        if (part == WelcomePart.ZIPPER) pullBias = pullAngle - pinAngle(position)
        return true
    }
    fun drag(position: Offset) { held = position }
    fun hover(position: Offset?) { hover = position }
    fun release() {
        if (held != null && (part == WelcomePart.LEFT_EAR || part == WelcomePart.RIGHT_EAR)) releaseAge = age
        held = null
    }
    private fun pinAngle(p: Offset) = atan2(1085.5f + pose.bodyShift.x - p.x, (p.y - 735f - pose.bodyShift.y).coerceAtLeast(3f))

    fun step(dt: Float, gravity: Offset, reduceMotion: Boolean) {
        age += dt
        val progress = if (reduceMotion) 1f else (age / .52f).coerceIn(0f, 1f)
        val remaining = 1f - progress
        val entrance = remaining * remaining * (3f * remaining - 2f)
        val hand = held
        val position = hand ?: hover
        if ((gravity - stableSample).getDistanceSquared() > .045f * .045f) {
            stableSample = gravity
            stillTime = 0f
        } else stillTime = (stillTime + dt).coerceAtMost(3.1f)
        val settled = stillTime >= 3f
        // Recenter while the phone is tilted, then settle more quickly after three quiet seconds.
        restingGravity = lerp(restingGravity, gravity, 1f - exp(-dt / if (settled) .52f else 2.1f))
        val movement = gravity - restingGravity
        val target = if (position == null) Offset(tiltAim(movement.x, .32f), tiltAim(-movement.y, .22f) + .58f * entrance)
            else Offset(((position.x - 986f) / (if (position.x < 986f) 550f else 460f)).coerceIn(-1f, 1f), ((position.y - 392f) / (if (position.y < 392f) 350f else 430f)).coerceIn(-1f, 1f))
        fun ease(value: Float, goal: Float): Float {
            val time = when {
                position != null -> .065f
                abs(goal) >= abs(value) && value * goal >= 0f -> .13f
                settled -> .24f
                else -> .52f
            }
            return if (reduceMotion) goal else value + (goal - value) * (1f - exp(-dt / time))
        }
        aim = Offset(ease(aim.x, target.x), ease(aim.y, target.y))
        fun wave(rate: Float, phase: Float = 0f) = if (reduceMotion) 0f else sin(age * rate + phase)
        val sway = wave(.77f)
        val breath = .85f * wave(1.42f) + .15f * wave(2.84f, -.9f)
        val head = Offset(headX.step(aim.x + .050f * wave(.73f) + .018f * wave(1.61f), dt, reduceMotion),
            headY.step(aim.y + .044f * wave(.89f) + .016f * wave(1.42f), dt, reduceMotion))
        val gaze = Offset(irisX.step(aim.x + .052f * wave(1.65f), dt, reduceMotion),
            irisY.step(aim.y + .045f * wave(1.14f, .8f), dt, reduceMotion))
        val headVelocity = headX.velocity
        val leftGrip = hand?.takeIf { part == WelcomePart.LEFT_EAR }
        val rightGrip = hand?.takeIf { part == WelcomePart.RIGHT_EAR }
        val leftRoot = Offset(862f, 86f)
        val rightRoot = Offset(1098f, 73f)
        val leftTarget = leftGrip?.let { tugAngle(it, leftRoot) } ?: 0f
        val rightTarget = rightGrip?.let { tugAngle(it, rightRoot) } ?: 0f
        val armSpeed = arm.velocity
        val sleeveSpeed = sleeve.velocity
        val torsoSpeed = torso.velocity
        val armRoll = arm.step(-.30f * head.y + .16f * head.x + .72f * wave(1.12f) + .25f * wave(.54f), dt, reduceMotion)
        val torsoRoll = torso.step(.98f * head.x + .22f * wave(.77f, -.30f) + .075f * wave(1.37f, .60f), dt, reduceMotion)
        val elbowAngle = elbow.step(-.27f * armRoll - .21f * arm.velocity + .40f * wave(1.43f,.28f), dt, reduceMotion)
        val sleeveAngle = sleeve.step(-.23f * head.x + .60f * wave(1.34f,-.72f) + .25f * breath, dt, reduceMotion)
        val clothAcceleration = -(1.65f * .77f * .77f * sway + .30f * (.85f * 1.42f * 1.42f * wave(1.42f) +
            .15f * 2.84f * 2.84f * wave(2.84f,-.9f))) + 301f * DEG * (torso.velocity - torsoSpeed) / dt
        val garment = (clothAcceleration / 83f + .25f * (arm.velocity - armSpeed) / dt -
            .36f * (sleeve.velocity - sleeveSpeed) / dt).coerceIn(-6f,6f)
        val controlled = hand != null && part == WelcomePart.ZIPPER
        val goal = if (controlled) (pinAngle(requireNotNull(hand)) + pullBias).coerceIn(-.72f,.72f) else 0f
        val torque = if (controlled) 290f * (goal - pullAngle) - 24f * pullSpeed
            else garment - 44f * sin(pullAngle + torsoRoll * DEG) - 2.5f * pullSpeed
        if (reduceMotion) { pullAngle = goal; pullSpeed = 0f } else {
            pullSpeed = (pullSpeed + torque * dt).coerceIn(-4.8f, 4.8f)
            pullAngle += pullSpeed * dt
            if (abs(pullAngle) > .84f) { pullAngle = pullAngle.coerceIn(-.84f, .84f); pullSpeed *= -.15f }
        }
        pose = WelcomePose(
            alpha = (progress * 2.4f).coerceAtMost(1f),
            entranceY = entrance,
            aim = aim,
            head = head,
            gaze = gaze,
            headRoll = roll.step(.37f * head.x + .08f * head.y + .28f * sway + .12f * wave(1.38f), dt, reduceMotion),
            bodyShift = Offset(1.65f * sway + .30f * breath, -3.15f * breath + rise.step(1.65f * head.y + .24f * wave(.93f, -.62f), dt, reduceMotion)),
            bodyRoll = torsoRoll,
            strandAngles = chains.map { it.step(age, dt, headVelocity.coerceIn(-2.7f,2.7f),
                headY.velocity.coerceIn(-2.45f,2.45f), .23f * roll.velocity + .14f * head.x + .12f * torso.velocity, reduceMotion) },
            armRoll = armRoll,
            elbow = elbowAngle,
            wrist = wrist.step(-.38f * elbowAngle - .42f * elbow.velocity - .26f * arm.velocity + .47f * wave(1.87f), dt, reduceMotion),
            cuff = cuff.step(-.91f * arm.velocity - .68f * elbow.velocity + .64f * wave(1.66f), dt, reduceMotion),
            sleeve = sleeveAngle,
            breath = breath,
            leftEar = left.step(leftTarget, dt, reduceMotion),
            rightEar = right.step(rightTarget, dt, reduceMotion),
            leftStretch = leftStretch.step(leftGrip?.let { tugLength(it, leftRoot) } ?: 0f, dt, reduceMotion),
            rightStretch = rightStretch.step(rightGrip?.let { tugLength(it, rightRoot) } ?: 0f, dt, reduceMotion),
            zipper = pullAngle / DEG,
            eyeOpen = if (reduceMotion) 1f else openness(age),
            rightEyeOpen = if (reduceMotion) 1f else openness(age - .008f),
            squeeze = hand != null && (part == WelcomePart.LEFT_EAR || part == WelcomePart.RIGHT_EAR),
        )
    }

    private fun tugLength(hand: Offset, root: Offset): Float =
        ((hand - root).getDistance() - (anchor - root).getDistance()).coerceIn(-35f, 56f)

    private fun tugAngle(hand: Offset, root: Offset): Float {
        val before = anchor - root
        val after = hand - root
        val cross = before.x * after.y - before.y * after.x
        val dot = before.x * after.x + before.y * after.y
        return (atan2(cross, dot) * (180f / PI.toFloat())).coerceIn(-17f, 17f)
    }

    private fun tiltAim(value: Float, range: Float) =
        kotlin.math.sign(value) * ((kotlin.math.abs(value) - .022f) / range).coerceIn(0f, 1f)

    private fun openness(time: Float): Float {
        val releaseTime = time - releaseAge
        if (releaseTime >= 0f && releaseTime <= .137f) {
            val t = ((releaseTime - .001f) / .136f).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
        val phase = time % 16f
        val start = blinkStarts.firstOrNull { phase >= it && phase <= it + .265f } ?: return 1f
        val elapsed = phase - start
        val closed = when {
            elapsed < .098f -> elapsed / .098f
            elapsed < .129f -> 1f
            else -> 1f - (elapsed - .129f) / .136f
        }
        return 1f - closed * closed * (3f - 2f * closed)
    }

    private companion object {
        val blinkStarts = floatArrayOf(1.85f, 5.32f, 5.76f, 9.42f, 13.18f)
    }
}

private const val DEG = 0.01745329252f
internal fun oscillator(hz: Float, damping: Float): WelcomeSpring {
    val w = 2f * PI.toFloat() * hz
    return WelcomeSpring(w * w, 2f * w * damping)
}

internal class WelcomeSpring(private val stiffness: Float, private val damping: Float) {
    private var value = 0f
    var velocity = 0f
        private set
    fun step(target: Float, dt: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) { value = target; velocity = 0f }
        else {
            velocity += ((target - value) * stiffness - damping * velocity) * dt
            value += velocity * dt
        }
        return value
    }
}
