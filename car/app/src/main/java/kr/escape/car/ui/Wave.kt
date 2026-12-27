package kr.escape.car.ui

import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntRect
import kotlin.coroutines.resume
import kr.escape.car.engine.Friend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Friends that wave from their home picture, and where on it (in its own pixels) the moving part lies. The part begins
 * and ends as the picture is, so nothing jumps, and is clear where the room stands still.
 */
object Waves {
    const val HOME_WIDTH = 1536
    const val HOME_HEIGHT = 1024
    val AREAS = mapOf(
        Friend.BANTE to IntRect(492, 208, 984, 700),
        Friend.KONYANG to IntRect(516, 184, 992, 720),
        Friend.RIA to IntRect(560, 148, 980, 720),
        Friend.TUBUGI to IntRect(564, 256, 960, 712),
        Friend.PAPPI to IntRect(460, 236, 1160, 720),
        Friend.POTTO to IntRect(528, 208, 972, 724),
        Friend.IO to IntRect(500, 180, 984, 692),
        Friend.SSOLRANG to IntRect(540, 196, 1056, 712),
        Friend.CASPIN to IntRect(548, 184, 988, 704),
    )

    fun asset(friend: Friend) = "wave_${friend.name.lowercase()}"
}

/** [friend] waves once over its home picture, which fills the same place cropped around its middle; then [onEnd]. */
@Composable
fun FriendWave(friend: Friend, modifier: Modifier, onEnd: () -> Unit) {
    val area = Waves.AREAS[friend]
    val ended by rememberUpdatedState(onEnd)
    val context = LocalContext.current
    var wave by remember { mutableStateOf<AnimatedImageDrawable?>(null) }
    var drawn by remember { mutableIntStateOf(0) }
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val moving = if (area == null) null else withContext(Dispatchers.IO) {
            runCatching {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.assets, "img/${Waves.asset(friend)}.webp")) as AnimatedImageDrawable
            }.getOrNull()
        }
        if (moving != null && area != null) try {
            moving.repeatCount = 0
            moving.setBounds(0, 0, area.width, area.height)
            moving.callback = Redraw { drawn++ }
            wave = moving
            moving.start()
            shown.animateTo(1f, tween(120))
            moving.awaitEnd()
            shown.animateTo(0f, tween(200))
        } finally {
            moving.stop()
            moving.callback = null
        }
        ended()
    }
    Canvas(modifier) {
        val moving = wave
        if (moving == null || area == null || drawn < 0) return@Canvas
        val scale = maxOf(size.width / Waves.HOME_WIDTH, size.height / Waves.HOME_HEIGHT)
        withTransform({
            translate((size.width - Waves.HOME_WIDTH * scale) / 2, (size.height - Waves.HOME_HEIGHT * scale) / 2)
            scale(scale, scale, Offset.Zero)
            translate(area.left.toFloat(), area.top.toFloat())
        }) {
            moving.alpha = (shown.value * 255).toInt()
            drawIntoCanvas { moving.draw(it.nativeCanvas) }
        }
    }
}

private suspend fun AnimatedImageDrawable.awaitEnd() = suspendCancellableCoroutine { going ->
    val end = object : Animatable2.AnimationCallback() {
        override fun onAnimationEnd(drawable: Drawable?) {
            unregisterAnimationCallback(this)
            if (going.isActive) going.resume(Unit)
        }
    }
    registerAnimationCallback(end)
    going.invokeOnCancellation { unregisterAnimationCallback(end) }
}

/** Lets a drawable that moves by itself ask for the next picture. */
private class Redraw(private val draw: () -> Unit) : Drawable.Callback {
    private val main = Handler(Looper.getMainLooper())
    override fun invalidateDrawable(who: Drawable) = draw()
    override fun scheduleDrawable(who: Drawable, what: Runnable, at: Long) { main.postAtTime(what, who, at) }
    override fun unscheduleDrawable(who: Drawable, what: Runnable) = main.removeCallbacks(what, who)
}
