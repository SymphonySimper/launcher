package com.symphonysimper.launcher

import org.json.JSONArray
import org.json.JSONObject

enum class Mode(val key: String) {
    Light("light"),
    Dark("dark"),
    ;

    companion object {
        fun of(dark: Boolean) = if (dark) Dark else Light
    }
}

enum class WallpaperSlot(val screen: Screen, val mode: Mode, val key: String) {
    HomeLight(Screen.Home, Mode.Light, "homeLight"),
    HomeDark(Screen.Home, Mode.Dark, "homeDark"),
    LockLight(Screen.Lock, Mode.Light, "lockLight"),
    LockDark(Screen.Lock, Mode.Dark, "lockDark"),
    ;

    companion object {
        fun of(screen: Screen, mode: Mode) = entries.first { it.screen == screen && it.mode == mode }
    }
}

data class Theme(
    val id: Int = 0,
    val name: String = "",
    val pictures: Map<WallpaperSlot, Int> = emptyMap(),
    val framings: Map<WallpaperSlot, Framing> = emptyMap(),
    val chosenSeeds: Map<Mode, Int> = emptyMap(),
    val colors: Map<Mode, List<Int>> = emptyMap(),
    val archived: Boolean = false,
) {
    fun owns(slot: WallpaperSlot) = slot in pictures

    fun fallback(slot: WallpaperSlot): WallpaperSlot? = when (slot) {
        WallpaperSlot.HomeLight -> null
        WallpaperSlot.HomeDark, WallpaperSlot.LockLight -> WallpaperSlot.HomeLight
        WallpaperSlot.LockDark -> if (owns(WallpaperSlot.LockLight)) WallpaperSlot.LockLight else WallpaperSlot.HomeDark
    }

    fun source(slot: WallpaperSlot): WallpaperSlot = if (owns(slot)) slot else fallback(slot)?.let(::source) ?: slot

    fun picture(slot: WallpaperSlot): Int? = pictures[source(slot)]

    val hasPicture get() = pictures.isNotEmpty()

    val inShuffle get() = hasPicture && !archived

    val pictureIds get() = WallpaperSlot.entries.mapNotNull { pictures[it] }.distinct()

    fun framing(slot: WallpaperSlot): Framing = framings[slot] ?: fallback(slot)?.takeUnless { owns(slot) }?.let(::framing) ?: Framing()

    fun hasOwn(slot: WallpaperSlot) = owns(slot) || slot in framings

    fun seed(mode: Mode): Int? = chosenSeeds[mode] ?: colors[mode]?.firstOrNull()

    fun withPicture(slot: WallpaperSlot, pictureId: Int): Theme {
        val next = copy(pictures = pictures + (slot to pictureId))
        return next.copy(framings = framings - next.borrowers(slot) - slot)
    }

    fun withFraming(slot: WallpaperSlot, framing: Framing) = copy(framings = framings + (slot to framing))

    fun withoutOwn(slot: WallpaperSlot): Theme {
        if (!owns(slot)) return copy(framings = framings - slot)
        return copy(pictures = pictures - slot, framings = framings - borrowers(slot) - slot)
    }

    private fun borrowers(slot: WallpaperSlot) = WallpaperSlot.entries.filter { !owns(it) && source(it) == slot }

    fun withSeed(mode: Mode, seed: Int?) = copy(chosenSeeds = if (seed == null) chosenSeeds - mode else chosenSeeds + (mode to seed))

    fun toSharedJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("archived", archived)
        .put("framing", JSONObject().apply { framings.forEach { (slot, framing) -> put(slot.key, framing.toJson()) } })
        .apply { Mode.entries.forEach { mode -> put(mode.key, JSONObject().apply { chosenSeeds[mode]?.let { put("color", hex(it)) } }) } }

    fun toStoredJson(): JSONObject = toSharedJson()
        .put("id", id)
        .put("pictures", JSONObject().apply { pictures.forEach { (slot, pictureId) -> put(slot.key, pictureId) } })
        .put("colors", JSONObject().apply { colors.forEach { (mode, list) -> put(mode.key, JSONArray(list.map(::hex))) } })

    companion object {
        fun fromSharedJson(json: JSONObject): Theme {
            val framing = json.optJSONObject("framing")
            return Theme(
                name = json.optString("name").take(MaxName),
                framings = WallpaperSlot.entries.mapNotNull { slot -> framing?.optJSONObject(slot.key)?.toFraming()?.let { slot to it } }.toMap(),
                chosenSeeds = Mode.entries.mapNotNull { mode -> json.optJSONObject(mode.key)?.optString("color")?.let(::parseHex)?.let { mode to it } }.toMap(),
                archived = json.optBoolean("archived"),
            )
        }

        fun fromStoredJson(json: JSONObject): Theme {
            val pictures = json.optJSONObject("pictures")
            val colors = json.optJSONObject("colors")
            val owned = WallpaperSlot.entries.mapNotNull { slot -> pictures?.optInt(slot.key, 0)?.takeIf { it > 0 }?.let { slot to it } }.toMap()
            return fromSharedJson(json).copy(
                id = json.optInt("id"),
                pictures = owned.takeIf { WallpaperSlot.HomeLight in it }.orEmpty(),
                colors = Mode.entries.mapNotNull { mode ->
                    colors?.optJSONArray(mode.key)?.let { list -> mode to List(list.length()) { list.optString(it) }.mapNotNull(::parseHex).take(MaxColors) }
                }.toMap(),
            )
        }

        private fun Framing.toJson() = JSONObject().put("x", x.toBigDecimal()).put("y", y.toBigDecimal()).put("zoom", zoom.toBigDecimal())

        private fun JSONObject.toFraming(): Framing? {
            val x = optDouble("x", CENTERED.toDouble()).toFloat()
            val y = optDouble("y", CENTERED.toDouble()).toFloat()
            val zoom = optDouble("zoom", MIN_ZOOM.toDouble()).toFloat()
            if (!x.isFinite() || !y.isFinite() || !zoom.isFinite()) return null
            return Framing(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), zoom.coerceIn(MIN_ZOOM, MAX_ZOOM))
        }

        private fun hex(color: Int) = "#%06X".format(color and 0xFFFFFF)

        fun parseHex(text: String): Int? =
            text.removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)?.let { it or OPAQUE }

        private const val OPAQUE = 0xFF shl 24
        private const val MaxColors = 3
        const val MaxName = 60
    }
}
