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
    val id: String,
    val name: String,
    val serial: Int,
    val pictures: Map<Place, Int>,
    val framings: Map<Place, Framing>,
    val looks: Map<Mode, Look>,
    val colors: Map<Mode, List<Int>>,
) {
    fun owns(place: Place) = place in pictures

    fun fallback(place: Place): Place? = when (place) {
        Place.HomeLight -> null
        Place.HomeDark, Place.LockLight -> Place.HomeLight
        Place.LockDark -> if (owns(Place.LockLight)) Place.LockLight else Place.HomeDark
    }

    fun source(place: Place): Place = if (owns(place)) place else source(fallback(place) ?: place)

    fun picture(place: Place): Int = pictures.getValue(source(place))

    fun framing(place: Place): Framing = framings[place] ?: fallback(place)?.takeUnless { owns(place) }?.let(::framing) ?: Framing()

    fun hasOwn(place: Place) = owns(place) || place in framings

    fun look(mode: Mode) = looks[mode] ?: Look()

    fun seed(mode: Mode): Int? = look(mode).seed ?: colors[mode]?.firstOrNull()

    val tiles get() = Place.entries.filter(::owns)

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
        .put("id", id)
        .put("name", name)
        .put("serial", serial)
        .put("pictures", JSONObject().apply { pictures.forEach { (place, stamp) -> put(place.key, stamp) } })
        .put("framing", JSONObject().apply { framings.forEach { (place, f) -> put(place.key, JSONArray().put(f.x).put(f.y).put(f.zoom)) } })
        .put(
            "looks",
            JSONObject().apply {
                looks.forEach { (mode, look) ->
                    put(
                        mode.key,
                        JSONObject()
                            .put("color", look.seed?.let(::hex) ?: JSONObject.NULL)
                            .put("dock", look.themedDock)
                            .put("drawer", look.themedDrawer),
                    )
                }
            },
        )
        .put("colors", JSONObject().apply { colors.forEach { (mode, list) -> put(mode.key, JSONArray(list.map(::hex))) } })

    companion object {
        fun fromJson(json: JSONObject, id: String = json.getString("id")): Theme {
            val pictures = json.optJSONObject("pictures")
            val framing = json.optJSONObject("framing")
            val looks = json.optJSONObject("looks")
            val colors = json.optJSONObject("colors")
            val owned = Place.entries.mapNotNull { place -> pictures?.optInt(place.key, 0)?.takeIf { it > 0 }?.let { place to it } }.toMap()
            require(Place.HomeLight in owned) { "A theme needs a home picture" }
            return Theme(
                id = id,
                name = json.optString("name").trim().take(MaxNameLength).ifEmpty { "?" },
                serial = maxOf(json.optInt("serial"), owned.values.max()),
                pictures = owned,
                framings = Place.entries.mapNotNull { place -> framing?.optJSONArray(place.key)?.toFraming()?.let { place to it } }.toMap(),
                looks = Mode.entries.mapNotNull { mode -> looks?.optJSONObject(mode.key)?.toLook()?.let { mode to it } }.toMap(),
                colors = Mode.entries.mapNotNull { mode ->
                    colors?.optJSONArray(mode.key)?.let { list -> mode to List(list.length()) { list.optString(it) }.mapNotNull(::parseHex).take(MaxColors) }
                }.toMap(),
            )
        }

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

        private fun parseHex(text: String): Int? =
            text.removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)?.let { it or OPAQUE }

        private const val OPAQUE = 0xFF shl 24
        const val MaxNameLength = 60
        private const val MaxColors = 3
    }
}

fun uniqueName(wanted: String, taken: Collection<String>): String {
    val names = taken.toHashSet()
    if (wanted !in names) return wanted
    val base = wanted.replace(NumberSuffix, "")
    return generateSequence(2) { it + 1 }.map { "$base $it" }.first { it !in names }
}

private val NumberSuffix = Regex(" \\d+$")
