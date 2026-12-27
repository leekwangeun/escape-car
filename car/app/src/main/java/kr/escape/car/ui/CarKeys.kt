package kr.escape.car.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kr.escape.car.engine.CarState
import kr.escape.car.story.CarKey

/** The printed symbols' white, for a temperature drawn on its key. */
private val Print = Color(0xFFE4E4E1)

/** One car key [width] wide, lit as the car has it. The temperature stands between its arrows as on the car's screen. */
@Composable
fun KeyFace(key: CarKey, car: CarState, width: Dp) {
    Box(Modifier.size(width, width * 37 / 44), contentAlignment = Alignment.Center) {
        rememberAsset(key.picture(on = key.on(car) == true))?.let {
            Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High)
        }
        if (key == CarKey.TEMP) Text(
            car.tempLeft?.let { "${CarKey.degrees(it)}°" } ?: "°C", color = Print,
            fontSize = (width.value * 0.25f).sp, lineHeight = (width.value * 0.25f).sp, fontWeight = FontWeight.SemiBold,
        )
    }
}
