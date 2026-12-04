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

enum class Place(val screen: Screen, val mode: Mode, val key: String) {
    HomeLight(Screen.Home, Mode.Light, "homeLight"),
    HomeDark(Screen.Home, Mode.Dark, "homeDark"),
    LockLight(Screen.Lock, Mode.Light, "lockLight"),
    LockDark(Screen.Lock, Mode.Dark, "lockDark"),
    ;

    companion object {
        fun of(screen: Screen, mode: Mode) = entries.first { it.screen == screen && it.mode == mode }
    }
}

data class Look(val seed: Int? = null, val themedDock: Boolean = true, val themedDrawer: Boolean = false)

data class Theme(
    val serial: Int = 0,
    val pictures: Map<Place, Int> = emptyMap(),
    val framings: Map<Place, Framing> = emptyMap(),
    val looks: Map<Mode, Look> = emptyMap(),
    val colors: Map<Mode, List<Int>> = emptyMap(),
) {
    fun owns(place: Place) = place in pictures

    fun fallback(place: Place): Place? = when (place) {
        Place.HomeLight -> null
        Place.HomeDark, Place.LockLight -> Place.HomeLight
        Place.LockDark -> if (owns(Place.LockLight)) Place.LockLight else Place.HomeDark
    }

    fun source(place: Place): Place = if (owns(place)) place else fallback(place)?.let(::source) ?: place

    fun picture(place: Place): Int? = pictures[source(place)]

    val hasPicture get() = pictures.isNotEmpty()

    fun framing(place: Place): Framing = framings[place] ?: fallback(place)?.takeUnless { owns(place) }?.let(::framing) ?: Framing()

    fun hasOwn(place: Place) = owns(place) || place in framings

    fun look(mode: Mode) = looks[mode] ?: Look()

    fun seed(mode: Mode): Int? = look(mode).seed ?: colors[mode]?.firstOrNull()

    fun withPicture(place: Place, stamp: Int): Theme {
        val next = copy(pictures = pictures + (place to stamp), serial = maxOf(serial, stamp))
        return next.copy(framings = framings - next.borrowers(place) - place)
    }

    fun withFraming(place: Place, framing: Framing) = copy(framings = framings + (place to framing))

    fun withoutOwn(place: Place): Theme {
        if (!owns(place)) return copy(framings = framings - place)
        return copy(pictures = pictures - place, framings = framings - borrowers(place) - place)
    }

    private fun borrowers(place: Place) = Place.entries.filter { !owns(it) && source(it) == place }

    fun withLook(mode: Mode, look: Look) = copy(looks = looks + (mode to look))

    fun nextStamp() = serial + 1

    fun toJson(): JSONObject = JSONObject()
        .put("serial", serial)
        .put("pictures", JSONObject().apply { pictures.forEach { (place, stamp) -> put(place.key, stamp) } })
        .put("framing", JSONObject().apply { framings.forEach { (place, f) -> put(place.key, JSONArray().put(f.x).put(f.y).put(f.zoom)) } })
        .put("looks", looksJson())
        .put("colors", JSONObject().apply { colors.forEach { (mode, list) -> put(mode.key, JSONArray(list.map(::hex))) } })

    fun looksJson(): JSONObject = JSONObject().apply {
        looks.forEach { (mode, look) ->
            put(
                mode.key,
                JSONObject()
                    .put("color", look.seed?.let(::hex) ?: JSONObject.NULL)
                    .put("dock", look.themedDock)
                    .put("drawer", look.themedDrawer),
            )
        }
    }

    companion object {
        fun fromJson(json: JSONObject): Theme {
            val pictures = json.optJSONObject("pictures")
            val framing = json.optJSONObject("framing")
            val colors = json.optJSONObject("colors")
            val owned = Place.entries.mapNotNull { place -> pictures?.optInt(place.key, 0)?.takeIf { it > 0 }?.let { place to it } }.toMap()
                .takeIf { Place.HomeLight in it }.orEmpty()
            return Theme(
                serial = maxOf(json.optInt("serial"), owned.values.maxOrNull() ?: 0),
                pictures = owned,
                framings = Place.entries.mapNotNull { place -> framing?.optJSONArray(place.key)?.toFraming()?.let { place to it } }.toMap(),
                looks = looksFrom(json.optJSONObject("looks")),
                colors = Mode.entries.mapNotNull { mode ->
                    colors?.optJSONArray(mode.key)?.let { list -> mode to List(list.length()) { list.optString(it) }.mapNotNull(::parseHex).take(MaxColors) }
                }.toMap(),
            )
        }

        fun looksFrom(json: JSONObject?): Map<Mode, Look> =
            Mode.entries.mapNotNull { mode -> json?.optJSONObject(mode.key)?.toLook()?.let { mode to it } }.toMap()

        private fun JSONArray.toFraming(): Framing? {
            if (length() != 3) return null
            val (x, y, zoom) = List(3) { optDouble(it).toFloat() }
            if (!x.isFinite() || !y.isFinite() || !zoom.isFinite()) return null
            return Framing(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), zoom.coerceIn(MIN_ZOOM, MAX_ZOOM))
        }

        private fun JSONObject.toLook() = Look(
            seed = if (isNull("color")) null else parseHex(optString("color")),
            themedDock = optBoolean("dock", true),
            themedDrawer = optBoolean("drawer", false),
        )

        private fun hex(color: Int) = "#%06X".format(color and 0xFFFFFF)

        fun parseHex(text: String): Int? =
            text.removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)?.let { it or OPAQUE }

        private const val OPAQUE = 0xFF shl 24
        private const val MaxColors = 3
    }
}
