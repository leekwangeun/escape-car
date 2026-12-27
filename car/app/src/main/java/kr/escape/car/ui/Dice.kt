package kr.escape.car.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * One throw of the dice, about a second and all of it inside its button: it rolls off one side and the other, stops on
 * another face, and the button lights up for a moment. Worked out from the time alone, like the shows in [Show].
 */
object DiceRoll {
    const val MS = 1_160
    /** When it has stopped turning and shows its face. */
    const val LAND = 760

    /** Pictures of one quarter turn, a row of the sheet; the next row goes on from there with the next face on top. */
    const val STEPS = 6
    /** Faces in the order the sheet rolls them up: a throw goes from one to another of these. */
    val FACES = listOf(5, 6, 2, 4, 1, 3)
    /** Quarter turns of a throw: never six, which would come back to the same face. */
    private val TURNS = listOf(3, 4, 5, 7)

    fun turns(rnd: Random = Random.Default): Int = TURNS.random(rnd)

    /** The face on top after a throw of [turns] from [face], as a place in [FACES]. */
    fun next(face: Int, turns: Int): Int = (face + turns) % FACES.size

    private fun part(ms: Float, from: Int, to: Int) = ((ms - from) / (to - from)).coerceIn(0f, 1f)

    /** Up and back down, 0..1, from [from] to [to]. */
    private fun hop(ms: Float, from: Int, to: Int) = sin(PI.toFloat() * part(ms, from, to)).coerceAtLeast(0f)

    /** The picture of the sheet at [ms] into a throw of [turns] from [face]: fast at first, slower as it stops. */
    fun frame(ms: Float, face: Int, turns: Int): Int {
        val gone = 1f - (1f - part(ms, 0, LAND)).pow(2)
        return ((face + gone * turns) * STEPS).toInt() % (FACES.size * STEPS)
    }

    /** How high it is, 0..1: a hop to each side and a small one back to the middle. */
    fun height(ms: Float): Float =
        hop(ms, 0, 300) + .7f * hop(ms, 300, 560) + .3f * hop(ms, 560, LAND)

    /** How far to the side it is, -1..1: off the left side, off the right one, then to rest in the middle. */
    fun side(ms: Float): Float = when {
        ms < 300 -> -sin(PI.toFloat() / 2 * part(ms, 0, 300))
        ms < 560 -> -cos(PI.toFloat() * part(ms, 300, 560))
        else -> cos(PI.toFloat() / 2 * part(ms, 560, LAND))
    }

    /** How flat it is pressed, 0 at rest: as it stops it gives a little and is still again. */
    fun squash(ms: Float): Float = .1f * hop(ms, LAND, LAND + 200)

    /** The light in the button once it has stopped: how far it has spread, and how much of it shows. */
    fun spread(ms: Float): Float = 1f - (1f - part(ms, LAND - 40, MS)).pow(3)
    fun light(ms: Float): Float = if (ms <= LAND - 40) 0f else (1f - part(ms, LAND - 40, MS)).pow(1.4f)

    /** Which of [count] names shows in the place box: they fly past with the turns, and the last one stays. */
    fun name(ms: Float, count: Int): Int = ((1f - (1f - part(ms, 0, LAND)).pow(2)) * count).toInt().coerceAtMost(count - 1)
}

/** The dice next to the place box: its face at rest, and the throw going on. */
@Stable
class Dice {
    private val clock = Animatable(DiceRoll.MS.toFloat())
    private var face by mutableIntStateOf(0)
    private var turns by mutableIntStateOf(0)
    private var names by mutableStateOf(emptyList<String>())

    var rolling by mutableStateOf(false)
        private set

    /** The name flying past in the place box, or null when the box shows its own. */
    val name: String? by derivedStateOf { if (rolling) names[DiceRoll.name(clock.value, names.size)] else null }

    val ms: Float get() = clock.value
    val frame: Int get() = if (rolling) DiceRoll.frame(clock.value, face, turns) else face * DiceRoll.STEPS

    /** Rolls past [names]; [onLand] is called once, as the last of them stays. */
    suspend fun roll(names: List<String>, onLand: () -> Unit) {
        if (rolling) return
        this.names = names
        turns = DiceRoll.turns()
        try {
            clock.snapTo(0f)
            rolling = true
            clock.animateTo(DiceRoll.LAND.toFloat(), tween(DiceRoll.LAND, easing = LinearEasing))
        } finally {
            // the screen may close in the middle of a throw: the place is picked all the same
            if (rolling) {
                face = DiceRoll.next(face, turns)
                rolling = false
                onLand()
            }
        }
        clock.animateTo(DiceRoll.MS.toFloat(), tween(DiceRoll.MS - DiceRoll.LAND, easing = LinearEasing))
    }
}

/** How wide the dice is, in widths of its button: the same at rest and in a throw. */
private const val DIE = .72f

/** The dice as it is now in the middle of its button; nothing of it leaves the button. */
@Composable
fun DiceView(dice: Dice, modifier: Modifier = Modifier) {
    val sheet = rememberAsset("dice_roll") ?: return
    Canvas(modifier) {
        val ms = dice.ms
        val w = size.width
        val light = DiceRoll.light(ms)
        if (light > 0f) {
            val r = w * (.3f + .5f * DiceRoll.spread(ms))
            drawCircle(
                Brush.radialGradient(
                    0f to Clay.Sun.copy(alpha = .95f * light), .62f to Clay.Sun.copy(alpha = .8f * light), 1f to Clay.Sun.copy(alpha = 0f),
                    center = center, radius = r,
                ),
                r,
            )
        }
        val cell = sheet.width / DiceRoll.STEPS
        val die = w * DIE
        val high = DiceRoll.height(ms)
        val flat = DiceRoll.squash(ms)
        val x = w / 2f + DiceRoll.side(ms) * (w - die) * .5f
        val floor = (size.height + die) / 2f
        // its shadow stays on the ground, smaller and fainter the higher it is
        val shade = Size(die * .8f * (1f - .3f * high), die * .2f * (1f - .3f * high))
        withTransform({
            translate(x, floor - die * .05f)
            scale(1f, shade.height / shade.width, Offset.Zero)
        }) {
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF8A6A34).copy(alpha = .4f * (1f - .5f * high)), Color.Transparent), Offset.Zero, shade.width / 2f),
                shade.width / 2f, Offset.Zero,
            )
        }
        val scale = die / cell
        val f = dice.frame
        withTransform({
            translate(x, floor - high * (floor - die))
            scale(scale, scale * (1f - flat), Offset.Zero)
            translate(-cell / 2f, -cell.toFloat())
        }) {
            drawImage(sheet, IntOffset(f % DiceRoll.STEPS * cell, f / DiceRoll.STEPS * cell), IntSize(cell, cell), IntOffset.Zero, IntSize(cell, cell))
        }
    }
}
