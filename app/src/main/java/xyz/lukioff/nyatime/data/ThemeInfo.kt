package xyz.lukioff.nyatime.data

data class ThemeInfo(
    val id: String,
    val name: String,
    val ext: String,
    val width: Int,
    val height: Int,
    val frames: Int,
    val animated: Boolean
) {
    fun digitAssetPath(digit: Int): String = "themes/$id/${digit.coerceIn(0, 9)}.$ext"
}
