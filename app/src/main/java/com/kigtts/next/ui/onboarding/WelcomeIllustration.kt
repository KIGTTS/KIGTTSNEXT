package com.kigtts.next.ui.onboarding

import android.content.Context
import android.graphics.Picture
import android.util.Log

import com.caverock.androidsvg.RenderOptions
import com.caverock.androidsvg.SVG
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal const val WELCOME_ART_WIDTH = 1536
internal const val WELCOME_ART_HEIGHT = 1024
internal const val WELCOME_ART_ASPECT = WELCOME_ART_WIDTH.toFloat() / WELCOME_ART_HEIGHT
internal const val WELCOME_ORIGIN_Y = 0f

internal enum class WelcomePart(val strand: WelcomeStrand? = null) {
    BODY, COAT, HOOD, HEAD, ARM, ZIPPER,
    LEFT_HAIR(WelcomeStrand.REAR_L), RIGHT_HAIR(WelcomeStrand.REAR_R),
    LEFT_EAR(WelcomeStrand.EAR_L), RIGHT_EAR(WelcomeStrand.EAR_R),
    LEFT_LOCK(WelcomeStrand.LOCK_L), RIGHT_LOCK(WelcomeStrand.LOCK_R),
    LEFT_BANG(WelcomeStrand.BANG_L), MID_BANG(WelcomeStrand.BANG_M), RIGHT_BANG(WelcomeStrand.BANG_R)
}
internal data class WelcomeLayer(val part: WelcomePart, val picture: Picture, val mesh: WelcomeMesh? = null)
internal data class WelcomeEye(val white: Picture, val iris: Picture, val lash: Picture, val squeezed: Picture,
    val lids: WelcomeLids)
internal data class WelcomeDrawing(val still: Picture, val layers: List<WelcomeLayer> = emptyList(),
    val eyes: List<WelcomeEye> = emptyList())

/** Parse once, publish the neutral pose first, then record the independently moving vector layers. */
internal object WelcomeIllustration {
    private val started = AtomicBoolean()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val drawing = MutableStateFlow<WelcomeDrawing?>(null)
    val drawings = drawing.asStateFlow()

    fun prepare(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val assets = context.applicationContext.assets
        scope.launch {
            try {
                val source = assets.open("onboarding/welcome.svg").bufferedReader().use { it.readText() }
                val svg = SVG.getFromString(source)
                val still = svg.renderToPicture(WELCOME_ART_WIDTH, WELCOME_ART_HEIGHT)
                drawing.value = WelcomeDrawing(still)
                drawing.value = recordWelcomeLayers(source, svg, still)
            } catch (error: Exception) {
                Log.w("OnboardingWelcome", "Cannot read the bundled vector illustration", error)
            }
        }
    }
}

private val layerPlan = listOf(
    WelcomePart.LEFT_HAIR to "rear-left",
    WelcomePart.RIGHT_HAIR to "rear-right",
    WelcomePart.LEFT_EAR to "bunny-ear-left",
    WelcomePart.HOOD to "hood",
    WelcomePart.RIGHT_EAR to "bunny-ear-right",
    WelcomePart.HOOD to "hood-clasp",
    WelcomePart.HEAD to "left-nape nape face",
    WelcomePart.LEFT_LOCK to "left-cheek-cast",
    WelcomePart.RIGHT_LOCK to "right-cheek-cast",
    WelcomePart.HOOD to "hood-facing",
    WelcomePart.RIGHT_LOCK to "ear-strand",
    WelcomePart.HEAD to "right-human-ear",
    WelcomePart.LEFT_LOCK to "locks-behind-sleeve",
    WelcomePart.COAT to "coat",
    WelcomePart.ARM to "pointing-arm",
    WelcomePart.BODY to "collar-stand",
    WelcomePart.RIGHT_LOCK to "right-lock",
    WelcomePart.BODY to "lapel-shade",
    WelcomePart.ZIPPER to "zipper-assembly",
    WelcomePart.BODY to "zipper-assembly coat-lapel",
    WelcomePart.MID_BANG to "fringe-cast",
    WelcomePart.RIGHT_BANG to "bang-right",
    WelcomePart.MID_BANG to "bang-middle",
    WelcomePart.LEFT_BANG to "bang-left",
    WelcomePart.LEFT_LOCK to "left-lock",
    WelcomePart.HEAD to "brows",
)

internal fun recordWelcomeLayers(source: String, svg: SVG, still: Picture): WelcomeDrawing {
    val groups = (layerPlan.flatMap { it.second.split(' ') } + listOf("eyes", "lid-folds")).distinct()
    fun layer(selected: String, extra: String = ""): Picture {
        val visible = selected.split(' ').toSet()
        val hide = groups.filterNot(visible::contains).joinToString("") { "#$it{display:none}" }
        return svg.renderToPicture(WELCOME_ART_WIDTH, WELCOME_ART_HEIGHT, RenderOptions().css(hide + extra))
    }

    val layers = recordWelcomeMeshes(layerPlan.map { (part, selected) ->
        val extra = when {
            part == WelcomePart.ZIPPER -> "#zipper-slider{display:none}"
            "zipper-assembly" in selected -> "#zipper-pull{display:none}"
            else -> ""
        }
        WelcomeLayer(part, layer(selected, extra))
    })
    fun eye(side: String): WelcomeEye {
        val other = if (side == "left") "right" else "left"
        val prefix = "#eye-$other{display:none}"
        val normal = "eye-$side-normal"
        val iris = "eye-$side-iris"
        val contents = "eye-$side-contents"
        val lash = "#eye-$side-lash{display:none}#eye-$side-glint{display:none}"
        return WelcomeEye(
            layer("eyes", "$prefix#$iris{display:none}$lash"),
            layer("eyes", "$prefix#eye-$side-white{display:none}#eye-$side-shadow{display:none}$lash"),
            layer("eyes lid-folds", "$prefix#$contents{display:none}#eye-$other-crease{display:none}"),
            layer("eyes", "$prefix#$normal{display:none}#eye-$side-squeeze{display:inline}"),
            WelcomeLids.fromSvg(source, side),
        )
    }
    return WelcomeDrawing(still, layers, listOf(eye("left"), eye("right")))
}
