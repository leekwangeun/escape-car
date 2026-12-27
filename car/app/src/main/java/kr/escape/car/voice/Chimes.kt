package kr.escape.car.voice

import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.SoundPool

/**
 * A short sound before a line, in step with what the screen shows. The line waits [lineAfterMs], so its words never
 * run under the first notes.
 */
enum class Chime(val file: String, val lineAfterMs: Long) {
    /** A right answer: three notes as the star comes up, a small one as it lands. */
    STAR("star", 1_000),

    /** The end: the stars gather, the badge appears, and it reaches the friend's hands. A new friend comes on the same notes. */
    BADGE("badge", 2_150),
}

/** The chimes shipped in assets/sound, ready before they are needed. Played on the same car volume as the voice. */
class Chimes(assets: AssetManager) {
    private val pool = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val ids = Chime.entries.associateWith { c ->
        runCatching { assets.openFd("sound/${c.file}.ogg").use { pool.load(it, 1) } }.getOrDefault(0)
    }
    private var playing = 0

    fun play(chime: Chime) {
        val id = ids.getValue(chime)
        if (id != 0) playing = pool.play(id, 1f, 1f, 1, 0, 1f)
    }

    fun stop() {
        if (playing != 0) pool.stop(playing)
        playing = 0
    }

    fun release() = pool.release()
}
