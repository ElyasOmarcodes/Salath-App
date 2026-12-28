package app.hod.domain

/** The hues a habit can wear, as ARGB so that Compose and widget canvases share them. */
class Hue(
    /** Top and bottom of a vivid fill; white text stays legible across both. */
    val top: Int,
    val bottom: Int,
    /** Marks and icons on a light and on a dark surface. */
    val light: Int,
    val dark: Int,
)

object Palette {
    private fun c(rgb: Long) = (0xFF000000 or rgb).toInt()

    val hues = listOf(
        Hue(c(0x7C6CFF), c(0x4A3AE0), c(0x5B4BF0), c(0x8D80FF)), // indigo
        Hue(c(0x3D9BFF), c(0x0A5BEA), c(0x0A78F5), c(0x3F9DFF)), // blue
        Hue(c(0x2FBAD9), c(0x0879A8), c(0x0590B8), c(0x3CC6E6)), // cyan
        Hue(c(0x22BFA6), c(0x07806F), c(0x049582), c(0x2FD3BA)), // mint
        Hue(c(0x3FC463), c(0x15863B), c(0x1F9E48), c(0x37D267)), // green
        Hue(c(0xF5A623), c(0xD9730A), c(0xD97B06), c(0xFFB43A)), // amber
        Hue(c(0xFF8A3D), c(0xE4500F), c(0xEE6416), c(0xFF9450)), // orange
        Hue(c(0xFF6168), c(0xD9253B), c(0xE8323F), c(0xFF5A62)), // red
        Hue(c(0xFF6FA8), c(0xD42A74), c(0xDF3480), c(0xFF69A6)), // pink
        Hue(c(0xC46BFF), c(0x842BD6), c(0x9B3BE8), c(0xC77DFF)), // purple
        Hue(c(0xB98A63), c(0x7F5534), c(0x946540), c(0xC99C76)), // brown
        Hue(c(0x708196), c(0x34414F), c(0x566578), c(0x9AAABD)), // graphite
    )

    fun hue(index: Int): Hue = hues[Math.floorMod(index, hues.size)]
}
