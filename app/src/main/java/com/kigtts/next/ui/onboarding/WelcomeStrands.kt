package com.kigtts.next.ui.onboarding

import androidx.compose.ui.geometry.Offset
import kotlin.math.exp
import kotlin.math.sin

/** Two spring joints along each sewn strand. Angles and rest positions come from the SVG rig. */
internal enum class WelcomeStrand(
    val root: Offset, val hinge: Offset, val tip: Offset,
    val rootHz: Float, val tipHz: Float, val damping: Float,
    val wind: Float, val impulse: Float, val nod: Float, val period: Float, val phase: Float,
) {
    EAR_L(Offset(862f,86f), Offset(716f,297f), Offset(529f,506f), 1.38f,1.10f,.55f,.88f,1.13f,-.50f,1.12f,.1f),
    EAR_R(Offset(1098f,73f), Offset(1274f,274f), Offset(1452f,521f), 1.22f,1f,.54f,.96f,1.20f,.47f,1.04f,1.10f),
    LOCK_L(Offset(865f,210f), Offset(860f,571f), Offset(752f,892f), 1.31f,1.02f,.56f,1.04f,1.14f,-.25f,1.17f,-.35f),
    LOCK_R(Offset(1117f,233f), Offset(1173f,446f), Offset(1122f,652f), 1.57f,1.20f,.58f,1.48f,1.49f,.27f,1.31f,.50f),
    REAR_L(Offset(783f,567f), Offset(567f,781f), Offset(420f,1001f), .97f,.79f,.59f,1.65f,1.46f,-.50f,.94f,-.85f),
    REAR_R(Offset(1196f,549f), Offset(1348f,767f), Offset(1490f,1001f), 1.03f,.87f,.54f,1.70f,1.52f,.51f,1.04f,1.16f),
    BANG_L(Offset(948f,177f), Offset(939f,304f), Offset(984f,392f), 1.83f,1.42f,.59f,1.95f,2.20f,-.37f,1.49f,-.48f),
    BANG_M(Offset(987f,190f), Offset(997f,286f), Offset(1016f,362f), 2.16f,1.60f,.61f,1.73f,2.01f,.28f,1.67f,.65f),
    BANG_R(Offset(1042f,204f), Offset(1073f,260f), Offset(1119f,336f), 1.72f,1.33f,.57f,2.18f,2.31f,.42f,1.42f,1.21f);

    fun weights(point: Offset): Offset {
        if (this == REAR_L || this == REAR_R) return Offset(
            smooth(root.y + 5f, hinge.y, point.y), smooth(hinge.y + 4f, 888f, point.y))
        fun along(start: Offset, end: Offset): Float {
            val dir = end - start
            return ((point.x - start.x) * dir.x + (point.y - start.y) * dir.y) / dir.getDistanceSquared()
        }
        val seam = when (this) {
            BANG_L, BANG_M -> smooth(257f, 329f, point.y)
            BANG_R -> smooth(207f, 264f, point.y)
            else -> 1f
        }
        return Offset(smooth(.14f,1.01f,along(root,hinge)) * seam, smooth(.01f,.97f,along(hinge,tip)))
    }

    companion object {
        fun smooth(start: Float, end: Float, value: Float): Float {
            val t = ((value - start) / (end - start)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
    }
}

internal class WelcomeChain(private val strand: WelcomeStrand) {
    private val root = oscillator(strand.rootHz, strand.damping)
    private val tip = oscillator(strand.tipHz, strand.damping * .94f)

    fun step(t: Float, dt: Float, driveX: Float, driveY: Float, lean: Float, reduce: Boolean): Offset {
        fun wave(rate: Float, phase: Float) = if (reduce) 0f else sin(t * rate + phase)
        val breeze = strand.wind * (.78f * wave(strand.period, strand.phase) + .32f * wave(strand.period * 1.78f, strand.phase - .69f))
        val up = root.step((strand.impulse * driveX + strand.nod * driveY + lean + breeze).coerceIn(-4.5f,4.5f), dt, reduce)
        val tipWind = strand.wind * .35f * wave(strand.period * 1.37f, strand.phase - .92f)
        return Offset(up, tip.step((.66f * up - .12f * root.velocity + .15f * strand.impulse * driveX + tipWind)
            .coerceIn(-3.7f,3.7f), dt, reduce))
    }
}

/** Pre-bind the shoulder, elbow, wrist, sleeve and cloth weights once per mesh vertex. */
internal class WelcomeGarmentWeights(private val p: Offset, private val part: WelcomePart) {
    private fun turn(x: Float, y: Float, w: Float) = Offset(y - p.y, p.x - x) * (.01745329252f * w)
    private fun mound(x: Float,y: Float,rx: Float,ry: Float): Float {
        val dx = (p.x - x) / rx
        val dy = (p.y - y) / ry
        return exp(-dx * dx - dy * dy)
    }
    private val shoulder = turn(801f,659f,1f - WelcomeStrand.smooth(609f,821f,p.x))
    private val elbow = turn(496f,563f,1f - WelcomeStrand.smooth(434f,618f,p.x))
    private val wrist = turn(261f,456f,1f - WelcomeStrand.smooth(216f,346f,p.x))
    private val cuff = mound(682f,667f,62f,119f) + .48f * mound(263f,473f,46f,71f)
    private val sleeve = turn(1171f,674f,WelcomeStrand.smooth(1100f,1229f,p.x) * WelcomeStrand.smooth(677f,944f,p.y))
    private val hem = WelcomeStrand.smooth(949f,1024f,p.y)
    fun point(pose: WelcomePose): Offset {
        if (part == WelcomePart.COAT) {
            val delta = sleeve * pose.sleeve
            return p + Offset(delta.x, delta.y * (1f - hem) + 3.15f * pose.breath * hem)
        }
        return p + shoulder * pose.armRoll + elbow * pose.elbow + wrist * pose.wrist + Offset(cuff,-.28f*cuff) * pose.cuff
    }
}
