package kr.escape.car.ui

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.escape.car.engine.Friend
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * What the child sees for a right answer, at the end, and on the home screen as a friend gets its new heart or a new
 * friend comes.
 * Everything on screen is worked out from one clock, so the light, the star and the header move as one, and a moment
 * can be checked without a screen.
 */
enum class Show(val ms: Int, /** When the star or the badge reaches its place, the friend its own in the book, or the new friend is there. */ val land: Int) {
    STAR(StarShow.MS, StarShow.LAND),
    BADGE(BadgeShow.MS, BadgeShow.LAND),
    HEART(HeartShow.MS, HeartShow.LAND),
    MEET(MeetShow.MS, MeetShow.LAND),
}

/** One thing in the air: its middle, its height on the screen, the turns it has made, and how much of it shows. */
data class Pose(val at: Offset, val size: Float, val turns: Float = 0f, val alpha: Float = 1f)

/** How far [ms] is from [from] to [to], 0..1. */
private fun part(ms: Float, from: Int, to: Int) = ((ms - from) / (to - from)).coerceIn(0f, 1f)

private fun mix(a: Float, b: Float, p: Float) = a + (b - a) * p

private fun easeOut(p: Float) = 1f - (1f - p).pow(3)

private fun smooth(p: Float) = p * p * (3f - 2f * p)

/** Pops past its size once and settles on it exactly. */
private fun spring(p: Float) = 1f - (1f - p).pow(4) * cos(p * PI.toFloat() * 2.2f)

/** Draws back a little before it sets off, and is at its fastest as it arrives. */
private fun leap(p: Float) = p * p * (1.55f * p - .55f)

/** A point [p] of the way from [a] to [b] on a path bent sideways by [bend] of its length. */
private fun arc(a: Offset, b: Offset, p: Float, bend: Float): Offset {
    val way = b - a
    return a + way * p + Offset(way.y, -way.x) * (bend * 4f * p * (1f - p))
}

/** A small glint: where it goes from the middle (in turns, and in sizes of what it flies off), its size, its delay. */
private class Glint(val turn: Float, val reach: Float, val size: Float, val late: Int)

private val GLINTS = listOf(
    Glint(.055f, .86f, 1f, 0), Glint(.17f, .72f, .55f, 90), Glint(.30f, .90f, .8f, 40), Glint(.415f, .70f, .5f, 130),
    Glint(.53f, .84f, .9f, 70), Glint(.66f, .74f, .55f, 20), Glint(.78f, .88f, .75f, 110), Glint(.91f, .72f, .6f, 60),
)

private const val GLINT_MS = 720

/** The glints flying off something [size] tall at [middle] since [from], [up] times as far upwards; [unit] is the biggest glint's size. */
private fun glints(ms: Float, from: Int, middle: Offset, size: Float, unit: Float, up: Float = 1f): List<Pose> = GLINTS.mapNotNull { g ->
    val p = part(ms, from + g.late, from + g.late + GLINT_MS)
    if (p <= 0f || p >= 1f) return@mapNotNull null
    val a = g.turn * 2f * PI.toFloat()
    val far = size * g.reach * mix(.45f, 1f, easeOut(p))
    Pose(middle + Offset(cos(a), sin(a).let { if (it < 0f) it * up else it }) * far, unit * g.size * sin(PI.toFloat() * p.pow(.7f)), alpha = 1f - p * p)
}

/**
 * A right answer, a little over two seconds: light spreads from the friend and leaves the solved scene behind it, a
 * star comes up out of the light, turns once, and flies to its place in the header.
 */
object StarShow {
    const val MS = 2_350
    const val LAND = 1_760
    private const val RISE = 180
    private const val UP = 860
    private const val LEAVE = 1_160

    /** How much of the stage the light has crossed. */
    fun reveal(ms: Float): Float = smooth(part(ms, 0, 860))

    /** The star, or null when it is not in the air: out of [born], waiting at [up], then to its place at [home]. */
    fun star(ms: Float, born: Offset, up: Offset, home: Offset, big: Float, small: Float): Pose? = when {
        ms < RISE || ms >= LAND -> null
        ms < LEAVE -> part(ms, RISE, UP).let { p ->
            Pose(lerp(born, up, easeOut(p)), big * spring(p), easeOut(part(ms, RISE, LEAVE)) - 1f, min(1f, p * 8f))
        }
        else -> part(ms, LEAVE, LAND).let { p ->
            // it gets smaller by the way it has come, not by the time
            val gone = leap(p)
            Pose(arc(up, home, gone, .16f), mix(big, small, max(0f, gone).pow(.8f)), p * p)
        }
    }

    /** The soft light behind the star while it waits. */
    fun glow(ms: Float): Float = smooth(part(ms, RISE, UP)) * (1f - smooth(part(ms, LEAVE, LAND)))

    fun glints(ms: Float, up: Offset, big: Float, unit: Float): List<Pose> = glints(ms, 420, up, big, unit)

    /** The place in the header as the star drops in: it gives a little and is still again at the end. */
    fun bump(ms: Float): Float = 1f + .42f * part(ms, LAND, LAND + 460).let { (1f - it).pow(3) * cos(it * PI.toFloat() * 2f) }
        .let { if (ms < LAND) 0f else it }

    /** The ring that runs out from the header's place. */
    fun ring(ms: Float): Float = part(ms, LAND, MS)
}

/**
 * The end of the episode, four seconds: the stars leave the header and meet in the middle of the stage, become the
 * badge, and the badge goes down into the friend's hands as the light brings the friend in.
 */
object BadgeShow {
    const val MS = 4_060
    /** When the stars have met and the badge is there. */
    const val MEET = 1_150
    const val LAND = 3_240
    private const val TRIP = 640
    private const val LEAVE = 2_580

    /** The stage goes a little dark for the stars, until the light takes it over. */
    fun dim(ms: Float): Float = smooth(part(ms, 0, 520))

    fun reveal(ms: Float): Float = smooth(part(ms, LEAVE + 90, LAND + 260))

    /** Star [i] of [count] on its way from [from] in the header to the [middle]. They leave in turn and end together. */
    fun star(ms: Float, i: Int, count: Int, from: Offset, middle: Offset, small: Float): Pose? {
        val gap = if (count > 1) min(120, 440 / (count - 1)) else 0
        val start = MEET - TRIP - (count - 1 - i) * gap
        if (ms < start || ms >= start + TRIP) return null
        val p = part(ms, start, start + TRIP)
        // bent away from the bubble, which is on the other side
        return Pose(arc(from, middle, smooth(p), if (i % 2 == 0) .10f else .24f), small * mix(1f, 2.7f, sin(PI.toFloat() * p * .62f)), p * 1.5f)
    }

    /** The badge, [big] in the [middle] and then [held] in the friend's [hands], where the picture has it already. */
    fun badge(ms: Float, middle: Offset, hands: Offset, big: Float, held: Float): Pose? {
        if (ms < MEET || ms >= LAND + 240) return null
        val go = part(ms, LEAVE, LAND)
        val at = lerp(middle, hands, smooth(go))
        val size = mix(big, held, smooth(go))
        return Pose(at, size * spring(part(ms, MEET, MEET + 720)), 1.5f * (easeOut(part(ms, MEET, MEET + 1_180)) - 1f), 1f - smooth(part(ms, LAND, LAND + 240)))
    }

    /** The light behind the badge: a flash as the stars meet, then a steady glow that ends in the friend's hands. */
    fun glow(ms: Float): Float = if (ms < MEET - 80) 0f else
        smooth(part(ms, MEET - 80, MEET + 120)) * mix(1f, .72f, part(ms, MEET + 120, MEET + 700)) * (1f - smooth(part(ms, LAND, MS)))

    fun glints(ms: Float, middle: Offset, big: Float, unit: Float): List<Pose> = glints(ms, MEET + 40, middle, big, unit)

    fun landing(ms: Float, hands: Offset, held: Float, unit: Float): List<Pose> = glints(ms, LAND - 60, hands, held, unit * .7f)
}

/**
 * Back on the home screen after a whole episode, three and a half seconds: the friend that went along is alone in the
 * friend book, its next empty heart fills from the bottom up while hearts rise beside the friend on the stage, and it
 * goes to its place among the others.
 */
object HeartShow {
    const val MS = 3_600
    /** When the friend is in its place in the book. */
    const val LAND = 3_500
    /** When the heart is full. */
    const val FULL = 1_450
    private const val START = 600
    private const val BACK = 2_750

    /** How full the heart is, from the bottom up. */
    fun fill(ms: Float): Float = smooth(part(ms, START, FULL))

    /** The heart's size: it swells as it fills, gives once when it is full, and is still before it goes. */
    fun swell(ms: Float): Float = 1f + .22f *
        if (ms < FULL) easeOut(part(ms, START - 120, FULL - 260)) else part(ms, FULL, FULL + 760).let { (1f - it).pow(3) * cos(it * PI.toFloat() * 2f) }

    /** How far the friend's face is off the ground, 0..1, once the heart is full: one hop and a smaller one. */
    fun hop(ms: Float): Float = sin(PI.toFloat() * part(ms, FULL - 60, FULL + 340)) + .4f * sin(PI.toFloat() * part(ms, FULL + 340, FULL + 620))

    /** How far the friend is on its way, from alone in the book (0) to its own place in it (1). */
    fun back(ms: Float): Float = smooth(part(ms, BACK, LAND))

    /** The same for the height and the size of the hearts: they go under the friend's face first, never across it. */
    fun drop(ms: Float): Float = smooth(part(ms, BACK, BACK + 450))

    /** How much shows of the words beside it. */
    fun words(ms: Float): Float = 1f - smooth(part(ms, BACK - 150, BACK + 200))

    /** How much the rest of the home screen shows: it is quiet until the friend's hearts have gone by those of the others. */
    fun rest(ms: Float): Float = smooth(part(ms, BACK + 560, LAND))

    /** One of the hearts on the stage: how far from its middle (in widths of the stage), its size, its delay, its time. */
    private class Rising(val out: Float, val size: Float, val late: Int, val time: Int)

    private val RISING = listOf(
        Rising(.30f, 1f, 0, 1_500), Rising(-.31f, .8f, 110, 1_450), Rising(.39f, .58f, 260, 1_350),
        Rising(-.40f, .5f, 380, 1_300), Rising(-.27f, .62f, 560, 1_350), Rising(.25f, .5f, 640, 1_300),
    )

    /** The hearts rising on both sides of the friend, who stands in the middle of the [stage]; the biggest is [unit] tall. */
    fun rising(ms: Float, stage: Rect, unit: Float): List<Pose> = RISING.mapNotNull { h ->
        val from = FULL - 100 + h.late
        val p = part(ms, from, from + h.time)
        if (p <= 0f || p >= 1f) return@mapNotNull null
        val sway = .014f * sin(PI.toFloat() * 2.4f * p)
        Pose(
            Offset(stage.center.x + stage.width * (h.out + sway), stage.top + stage.height * mix(.62f, .33f, easeOut(p))),
            unit * h.size * spring(min(1f, p * 3f)), if (h.out > 0) .03f else -.03f, 1f - smooth(part(p * 1_000f, 560, 1_000)),
        )
    }
}

/**
 * A new friend comes, four seconds: its outline from the book flies out of the bubble that asked for it to the middle of
 * the dark stage, can hardly keep still, and opens into the friend itself, whose star then shines as it joins the team.
 */
object MeetShow {
    const val MS = 4_060
    /** When the outline opens, on the big note of its sound. */
    const val OPEN = 1_150
    /** When the new friend is there to be seen and speaks for itself. */
    const val LAND = 1_700
    /** When the friend's star shines, on the last note. */
    const val SHINE = 3_200
    private const val ARRIVE = 560
    private const val CARD = 2_000
    /** How far the light has come behind the outline when it opens, still out of sight. */
    private const val HIDDEN = .15f

    /** The stage goes dark for the outline, until the light takes it over. */
    fun dim(ms: Float): Float = smooth(part(ms, 0, 420))

    /** The light is ahead of the outline, which goes: the friend shows where the outline was, never what was there before it. */
    fun reveal(ms: Float): Float = if (ms < OPEN) 0f else mix(HIDDEN, 1f, part(ms, OPEN, OPEN + 780).let { it * (2f - it) })

    /** The outline: out of [from], waiting in the [middle], and gone into the light as it opens. */
    fun medal(ms: Float, from: Offset, middle: Offset, big: Float): Pose? {
        if (ms >= OPEN + 220) return null
        val come = part(ms, 0, ARRIVE)
        // it shakes more and more, and is upright again as it opens
        val wait = part(ms, ARRIVE - 60, OPEN)
        val shake = wait * sin(PI.toFloat() * 7f * wait)
        val open = part(ms, OPEN, OPEN + 220)
        val size = big * mix(.25f, 1f, spring(come)) * (1f + .06f * wait * wait) * (1f + .3f * easeOut(open))
        return Pose(arc(from, middle, smooth(come), -.16f), size, .014f * shake, min(1f, ms / 120f) * (1f - smooth(open)))
    }

    /** The light behind the outline: it gathers while the outline waits, flashes as it opens, and is gone when the friend is there. */
    fun glow(ms: Float): Float = if (ms < OPEN) .6f * smooth(part(ms, ARRIVE - 200, OPEN)) else
        mix(.6f, 1f, part(ms, OPEN, OPEN + 70)) * (1f - smooth(part(ms, OPEN + 70, LAND)))

    /** The size of the face beside the bubble, which changes to the new friend's at [LAND]. */
    fun face(ms: Float): Float = if (ms < LAND) 1f else mix(.7f, 1f, spring(part(ms, LAND, LAND + 460)))

    /** How far the new friend's card is up, from under the stage (0) to its place (1). */
    fun card(ms: Float): Float = spring(part(ms, CARD, CARD + 640))

    fun glints(ms: Float, stage: Size, big: Float, unit: Float): List<Pose> =
        // those going up stay under the bubble
        glints(ms, OPEN + 60, friendOn(stage), big * 1.15f, unit * 1.2f, up = .78f) + glints(ms, SHINE, starOn(stage), big * .42f, unit * .7f)

    /** The middle of the friend on its home picture, which fills the [stage] cut at the sides or at the top and bottom. */
    fun friendOn(stage: Size): Offset = on(stage, 758f, 470f)

    /** The star every friend wears. */
    private fun starOn(stage: Size): Offset = on(stage, 758f, 540f)

    private fun on(stage: Size, x: Float, y: Float): Offset {
        val scale = max(stage.width / Waves.HOME_WIDTH, stage.height / Waves.HOME_HEIGHT)
        return stage.center + Offset(x - Waves.HOME_WIDTH / 2f, y - Waves.HOME_HEIGHT / 2f) * scale
    }
}

/** Where the friends' ending pictures have the badge. */
object Hands {
    /** The height of the badge's frame, in heights of the picture. */
    const val HELD = .3165f
    private const val WIDE = 1536f
    private const val TALL = 1024f

    /** The middle of the badge's frame, in pixels of the picture. */
    private fun of(friend: Friend) = when (friend.name) {
        "BANTE" -> Offset(815f, 656f)
        "CASPIN" -> Offset(767f, 671f)
        "IO" -> Offset(790f, 659f)
        "KONYANG" -> Offset(796f, 676f)
        "PAPPI" -> Offset(783f, 672f)
        "POTTO" -> Offset(783f, 668f)
        "RIA" -> Offset(786f, 688f)
        "SSOLRANG" -> Offset(797f, 670f)
        "TUBUGI" -> Offset(794f, 640f)
        else -> Offset(790f, 667f)
    }

    /** The badge's place on a [stage] the picture fills, cut at the sides or at the top and bottom. */
    fun on(stage: Size, friend: Friend): Pose {
        val scale = max(stage.width / WIDE, stage.height / TALL)
        val at = of(friend)
        return Pose(stage.center + Offset(at.x - WIDE / 2, at.y - TALL / 2) * scale, HELD * TALL * scale)
    }
}

/** One playing of a [show]: its clock, in milliseconds. */
@Stable
class Act(val show: Show) {
    private val clock = Animatable(0f)
    val ms: Float get() = clock.value
    val running by derivedStateOf { clock.value < show.ms }
    val landed by derivedStateOf { clock.value >= show.land }

    suspend fun play() {
        clock.animateTo(show.ms.toFloat(), tween(show.ms, easing = LinearEasing))
    }
}

/** Where the stage, the header's places and the picked friend's face and hearts in the book were last laid out, in root coordinates. */
class ShowSpots {
    var stage by mutableStateOf(Rect.Zero)
    var face by mutableStateOf(Rect.Zero)
    var hearts by mutableStateOf(Rect.Zero)
    val beads = mutableStateMapOf<Int, Rect>()
}

/** Reports the whole of where this is laid out, whatever a list it is in cuts off. */
fun Modifier.spot(put: (Rect) -> Unit) = onGloballyPositioned { put(Rect(it.positionInRoot(), it.size.toSize())) }

/**
 * This, on its way to where [to] is and to its size: [way] of it done sideways, [drop] of it in height and size. It is
 * laid out where it starts.
 */
@Composable
fun Modifier.goesTo(to: () -> Rect, way: () -> Float, drop: () -> Float = way): Modifier {
    var own by remember { mutableStateOf(Rect.Zero) }
    return spot { own = it }.graphicsLayer {
        val end = to()
        if (own.isEmpty || end.isEmpty) return@graphicsLayer
        val down = drop()
        scaleX = mix(1f, end.width / own.width, down)
        scaleY = mix(1f, end.height / own.height, down)
        translationX = (end.center.x - own.center.x) * way()
        translationY = (end.center.y - own.center.y) * down
    }
}

fun Modifier.beadSpot(spots: ShowSpots, index: Int) = onGloballyPositioned { spots.beads[index] = it.boundsInRoot() }

fun Modifier.stageSpot(spots: ShowSpots) = onGloballyPositioned { spots.stage = it.boundsInRoot() }

// ---------- the turning star and badge ----------

/** Frames of something turning on its upright axis, rendered in 3D. It looks the same from behind: half a turn is all. */
class Sheet(val image: ImageBitmap, private val columns: Int, private val rows: Int) {
    private val cell = IntSize(image.width / columns, image.height / rows)
    private val frames = columns * rows

    private fun frame(turns: Float): Int = ((turns * 2f).mod(1f) * frames).toInt().coerceIn(0, frames - 1)

    fun DrawScope.draw(pose: Pose) {
        val f = frame(pose.turns)
        val scale = pose.size / cell.height
        if (scale <= 0f || pose.alpha <= 0f) return
        withTransform({
            translate(pose.at.x, pose.at.y)
            scale(scale, scale, Offset.Zero)
            translate(-cell.width / 2f, -cell.height / 2f)
        }) {
            drawImage(image, IntOffset(f % columns * cell.width, f / columns * cell.height), cell, IntOffset.Zero, cell, alpha = pose.alpha)
        }
    }
}

class Sheets(val star: Sheet, val badge: Sheet)

/** The sheets, read off the main thread when [on] turns true (an episode is on) and let go after it. */
@Composable
fun rememberSheets(on: Boolean): Sheets? {
    val assets = LocalContext.current.assets
    val sheets by produceState<Sheets?>(null, on) {
        value = if (!on) null else withContext(Dispatchers.IO) {
            runCatching { Sheets(Sheet(assets.sheet("star_turn"), 6, 4), Sheet(assets.sheet("badge_turn"), 6, 4)) }.getOrNull()
        }
    }
    return sheets
}

private fun AssetManager.sheet(name: String): ImageBitmap = open("img/$name.webp").use {
    // kept on the graphics side, so the first frame it is drawn in is not the one that uploads it
    val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }
    checkNotNull(BitmapFactory.decodeStream(it, null, options)).asImageBitmap()
}

// ---------- drawing ----------

private val Light = Color(0xFFFFF0CC)
private val Warm = Color(0xFFFFB84A)

/** How soft the edge of the light is, in reaches of the light. */
internal const val FEATHER = .36f

/** Where the light starts on the stage: at the friend, and at the end in the friend's hands. */
private fun Act.source(stage: Size, friend: Friend): Offset = when (show) {
    Show.STAR -> Offset(stage.width * .5f, stage.height * .58f)
    Show.BADGE -> Hands.on(stage, friend).at
    Show.HEART -> stage.center
    Show.MEET -> MeetShow.friendOn(stage)
}

private fun Act.reveal(): Float = when (show) {
    Show.STAR -> StarShow.reveal(ms)
    Show.BADGE -> BadgeShow.reveal(ms)
    // the home screen's picture stays as it is
    Show.HEART -> 1f
    Show.MEET -> MeetShow.reveal(ms)
}

/** The edge of the light, painted once and drawn at every size: it has no outline of its own that could show as a thin line. */
private fun lightRing(): ImageBitmap {
    val half = 256f
    val stops = listOf(
        0f to Warm.copy(alpha = 0f), 1f - FEATHER * 2.2f to Warm.copy(alpha = .10f), 1f - FEATHER * 1.1f to Warm.copy(alpha = .55f),
        1f - FEATHER * .62f to Light.copy(alpha = .72f), 1f - FEATHER * .3f to Warm.copy(alpha = .38f), .99f to Warm.copy(alpha = 0f),
    )
    return ImageBitmap((half * 2).toInt(), (half * 2).toInt()).also { image ->
        val paint = Paint().apply { shader = RadialGradientShader(Offset(half, half), half, stops.map { it.second }, stops.map { it.first }) }
        androidx.compose.ui.graphics.Canvas(image).drawRect(0f, 0f, half * 2, half * 2, paint)
    }
}

/** The light's radius when it has crossed the whole [stage] from [source], soft edge and all. */
internal fun reach(stage: Size, source: Offset): Float =
    hypot(max(source.x, stage.width - source.x), max(source.y, stage.height - source.y)) / (1f - FEATHER)

/**
 * The stage's picture. While [act] runs, [before] is what was up until now and [after] comes in from the friend
 * outwards, behind a soft edge of light. The same [after] stays when the act is over, so nothing blinks.
 */
@Composable
fun LightReveal(act: Act?, friend: Friend, before: @Composable () -> Unit, after: @Composable () -> Unit) {
    val ring = remember { lightRing() }
    val on = act?.takeIf { it.running && it.show != Show.HEART }
    if (on != null) {
        before()
        if (on.show != Show.STAR) Canvas(Modifier.fillMaxSize()) {
            drawRect(Clay.NightBottom, alpha = if (on.show == Show.MEET) .78f * MeetShow.dim(on.ms) else .5f * BadgeShow.dim(on.ms))
        }
    }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { compositingStrategy = if (on != null) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
            .drawWithContent {
                if (on == null) return@drawWithContent drawContent()
                val source = on.source(size, friend)
                val r = reach(size, source) * on.reveal()
                if (r < 1f) return@drawWithContent
                drawContent()
                drawRect(
                    Brush.radialGradient(0f to Color.Black, 1f - FEATHER to Color.Black, 1f to Color.Transparent, center = source, radius = r),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) { after() }
    if (on != null) Canvas(Modifier.fillMaxSize()) {
        val p = on.reveal()
        if (p <= 0f || p >= 1f) return@Canvas
        val source = on.source(size, friend)
        val r = reach(size, source) * p
        val fade = sin(PI.toFloat() * p.pow(.6f))
        drawImage(
            ring, dstOffset = IntOffset((source.x - r).roundToInt(), (source.y - r).roundToInt()), dstSize = IntSize((r * 2f).roundToInt(), (r * 2f).roundToInt()),
            alpha = fade, blendMode = BlendMode.Screen,
        )
    }
}

/** The size of the new friend's outline as it waits. */
private val MEDAL = 340.dp

/** A new friend's outline in a round frame over the stage ([MeetShow]), out of [from] (its distance from the stage's upper left corner). */
@Composable
fun BoxScope.MeetMedal(friend: Friend, act: Act?, from: DpOffset) {
    if (act?.show != Show.MEET || act.landed) return
    Canvas(Modifier.matchParentSize()) { glow(MeetShow.friendOn(size), MEDAL.toPx() * .95f, MeetShow.glow(act.ms)) }
    Box(
        Modifier.matchParentSize().graphicsLayer {
            val pose = MeetShow.medal(act.ms, Offset(from.x.toPx(), from.y.toPx()), MeetShow.friendOn(size), MEDAL.toPx())
            alpha = pose?.alpha ?: 0f
            if (pose == null) return@graphicsLayer
            translationX = pose.at.x - size.width / 2
            translationY = pose.at.y - size.height / 2
            scaleX = pose.size / MEDAL.toPx()
            scaleY = scaleX
            rotationZ = pose.turns * 360f
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.shadow(28.dp, CircleShape)) {
            FriendFace("${friend.picture}_silhouette", "?", MEDAL, ring = Clay.Sun, ringWidth = 14.dp)
        }
    }
}

/** What flies over the whole screen: the star to the header, its stars and the badge, the hearts and glints around the friend. Never takes a touch. */
@Composable
fun ShowOverlay(act: Act?, sheets: Sheets?, spots: ShowSpots, stars: Int, friend: Friend) {
    if (act == null || !act.running) return
    var origin by remember { mutableStateOf(Offset.Zero) }
    Canvas(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        val stage = spots.stage.translate(-origin)
        if (stage.isEmpty) return@Canvas
        if (act.show == Show.HEART) return@Canvas HeartShow.rising(act.ms, stage, 84.dp.toPx()).forEach(::risingHeart)
        if (act.show == Show.MEET) return@Canvas translate(stage.left, stage.top) {
            MeetShow.glints(act.ms, stage.size, MEDAL.toPx(), 60.dp.toPx()).forEach { glint(it) }
        }
        if (sheets == null) return@Canvas
        fun bead(i: Int): Offset = spots.beads[i]?.center?.minus(origin) ?: Offset(stage.right - 80.dp.toPx(), stage.top - 60.dp.toPx())
        val small = BEAD_STAR.toPx()
        val unit = 60.dp.toPx()
        when (act.show) {
            Show.STAR -> star(act.ms, sheets, stage, bead(stars - 1), small, unit)
            Show.BADGE -> badge(act.ms, sheets, stage, List(stars, ::bead), Hands.on(stage.size, friend), small, unit)
            Show.HEART, Show.MEET -> Unit
        }
    }
}

/** The star's height in the header, and as it arrives there. */
val BEAD_STAR = 54.dp

private fun DrawScope.star(ms: Float, sheets: Sheets, stage: Rect, home: Offset, small: Float, unit: Float) {
    val big = min(stage.height * .30f, stage.width * .27f)
    val born = Offset(stage.left + stage.width * .5f, stage.top + stage.height * .58f)
    // beside the friend, who stands in the middle, and under the bubble
    val up = Offset(stage.left + stage.width * .81f, stage.top + stage.height * .345f)
    fun at(t: Float) = StarShow.star(t, born, up, home, big, small)
    glow(up, big * 1.15f, StarShow.glow(ms))
    at(ms)?.let { now ->
        // a short tail of light, only while it flies fast
        for (k in 8 downTo 1) at(ms - k * 20f)?.let { past ->
            val far = (past.at - now.at).getDistance() / big
            glow(past.at, past.size * .62f * (1f - k / 10f), min(1f, far * 1.4f) * .42f * (1f - k / 9f))
        }
        with(sheets.star) { draw(now) }
    }
    StarShow.glints(ms, up, big, unit).forEach(::glint)
    val ring = StarShow.ring(ms)
    if (ring > 0f && ring < 1f) {
        glow(home, small * 1.5f, (1f - ring).pow(2))
        drawCircle(Light, small * mix(.5f, 1.15f, easeOut(ring)), home, alpha = .8f * (1f - ring), style = Stroke(4.dp.toPx() * (1f - ring)))
    }
}

private fun DrawScope.risingHeart(pose: Pose) = withTransform({
    translate(pose.at.x, pose.at.y)
    rotate(pose.turns * 360f, Offset.Zero)
    translate(-pose.size / 2f, -pose.size / 2f)
}) {
    // lit from the upper left like everything on the stage, so it does not lie flat on the picture
    val w = pose.size
    drawPath(
        heartPath(w),
        Brush.radialGradient(0f to Color(0xFFFFA68E), .45f to Clay.Coral, 1f to Color(0xFFE45A3C), center = Offset(w * .32f, w * .3f), radius = w * .82f),
        alpha = pose.alpha,
    )
    withTransform({ rotate(-32f, Offset(w * .27f, w * .3f)) }) {
        drawOval(Color.White, Offset(w * .185f, w * .255f), Size(w * .17f, w * .09f), alpha = .55f * pose.alpha)
    }
}

private fun DrawScope.badge(ms: Float, sheets: Sheets, stage: Rect, homes: List<Offset>, hands: Pose, small: Float, unit: Float) {
    val big = min(stage.height * .50f, stage.width * .60f)
    val middle = Offset(stage.left + stage.width * .5f, stage.top + stage.height * .55f)
    val held = hands.copy(at = hands.at + stage.topLeft)
    homes.forEachIndexed { i, from ->
        fun at(t: Float) = BadgeShow.star(t, i, homes.size, from, middle, small)
        at(ms)?.let { now ->
            for (k in 7 downTo 1) at(ms - k * 20f)?.let { glow(it.at, it.size * .6f * (1f - k / 9f), .34f * (1f - k / 8f)) }
            with(sheets.star) { draw(now) }
        }
    }
    val badge = BadgeShow.badge(ms, middle, held.at, big, held.size)
    val lit = BadgeShow.glow(ms)
    glow(badge?.at ?: if (ms < BadgeShow.LAND) middle else held.at, (badge?.size?.coerceAtLeast(held.size) ?: held.size) * .95f, lit)
    badge?.let { with(sheets.badge) { draw(it) } }
    (BadgeShow.glints(ms, middle, big, unit * 1.2f) + BadgeShow.landing(ms, held.at, held.size, unit)).forEach(::glint)
}

private fun DrawScope.glow(at: Offset, radius: Float, strength: Float) {
    if (strength <= 0f || radius < 1f) return
    drawCircle(
        Brush.radialGradient(
            0f to Light.copy(alpha = .95f * strength), .38f to Warm.copy(alpha = .50f * strength), 1f to Warm.copy(alpha = 0f),
            center = at, radius = radius,
        ),
        radius, at, blendMode = BlendMode.Screen,
    )
}

/** Four thin points with hollow sides. */
private fun DrawScope.glint(pose: Pose) {
    val r = pose.size / 2f
    if (r < .5f) return
    val w = r * .13f
    val (x, y) = pose.at
    val path = Path().apply {
        moveTo(x, y - r)
        quadraticTo(x + w, y - w, x + r, y)
        quadraticTo(x + w, y + w, x, y + r)
        quadraticTo(x - w, y + w, x - r, y)
        quadraticTo(x - w, y - w, x, y - r)
        close()
    }
    drawCircle(Brush.radialGradient(listOf(Light.copy(alpha = .55f * pose.alpha), Color.Transparent), pose.at, r), r, pose.at)
    drawPath(path, Color.White, alpha = pose.alpha)
}
