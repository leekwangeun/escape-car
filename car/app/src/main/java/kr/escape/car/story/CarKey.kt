package kr.escape.car.story

import kr.escape.car.engine.Age
import kr.escape.car.engine.CarState
import kr.escape.car.engine.Device
import kr.escape.car.engine.Dial
import kr.escape.car.engine.Planner
import kr.escape.car.engine.Puzzle
import kr.escape.car.engine.Questions

/** A car button the puzzles use: its key (assets/img key_*.webp), the name the car's manual gives it and what it does. */
enum class CarKey(
    val device: Device, private val picture: String, val label: String, val does: String,
    /** Whether the key has a lamp that lights while the function is on; the others go up and down. */
    val lamp: Boolean = true,
) {
    FAN(Device.FAN_SPEED, "key_fan", "풍량 조절", "바람을 세게, 약하게 해.", lamp = false),
    AC(Device.AC, "key_ac", "에어컨 선택", "바람을 차갑게 해."),
    TEMP(Device.TEMPERATURE, "key_temp", "온도 조절", "차 안을 더 따뜻하게, 더 시원하게 해.", lamp = false),
    SEAT(Device.SEAT_HEAT, "key_seat", "열선 시트", "안전 지킴이 의자를 데워."),
    RECIRC(Device.RECIRCULATION, "key_recirc", "내기/외기 선택", "켜면 바깥 공기를 막고, 끄면 바깥 새 공기가 들어와."),
    DEFROST(Device.DEFROST, "key_defrost", "앞유리 서리 제거", "앞유리에 바람을 보내서 뿌연 걸 없애."),
    LIGHT(Device.READING_LIGHT, "key_light", "독서등", "자리를 환하게 비춰.");

    /** What the friend says to show this button; a slash is not read aloud. */
    val line: String get() = "${label.replace('/', ' ')}! $does"

    fun picture(on: Boolean): String = if (!lamp) picture else if (on) "${picture}_on" else "${picture}_off"

    /** Whether the function is on in the car now; null when the car has not said. */
    fun on(s: CarState): Boolean? = when (this) {
        FAN -> s.fanSpeed?.let { it > 0 }
        AC -> s.acOn
        TEMP -> null
        SEAT -> s.seatHeat?.let { it > 0 }
        RECIRC -> s.recirculation
        DEFROST -> s.defrostFront
        LIGHT -> s.readingLights.takeIf { it.isNotEmpty() }?.values?.any { it }
    }

    companion object {
        fun of(d: Dial): CarKey = entries.first { it.device == d.device }

        /** Every button a puzzle at [age] can need on a car with [devices]; one never asked at that age is left out. */
        fun asked(age: Age, devices: Set<Device>, questions: Questions): List<CarKey> = entries.filter { key ->
            key.device in devices && Dial.entries.filter { it.device == key.device }.any { d ->
                d.kinds.any { kind -> d.values(kind).any { v -> Puzzle.Quiz(kind, d, v).let { Planner.allowed(it, age) && questions.has(it, age) } } }
            }
        }

        fun degrees(c: Float) = if (c % 1f == 0f) c.toInt().toString() else c.toString()
    }
}
