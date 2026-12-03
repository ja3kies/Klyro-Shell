package com.oryn.terminal.ui

/** Local subset of meodai/color-names. See assets/licenses/color-names.txt. */
internal object KlyroColorNames {
    private val palette = mapOf(
        0xFFBF00 to "Amber",
        0xFFB16D to "Apricot",
        0x2EE8BB to "Aquamarine",
        0xE6DAA6 to "Beige",
        0x000000 to "Black",
        0x0000FF to "Blue",
        0x653700 to "Brown",
        0x900020 to "Burgundy",
        0x343837 to "Charcoal",
        0xD2691E to "Chocolate",
        0xFF7F50 to "Coral",
        0xFFBCD9 to "Cotton Candy",
        0xFFFFC2 to "Cream",
        0x8C000F to "Crimson",
        0x00FFFF to "Cyan",
        0x028F1E to "Emerald",
        0x154406 to "Forest Green",
        0xFFD700 to "Gold",
        0x00FF00 to "Green",
        0x808080 to "Grey",
        0x4B0082 to "Indigo",
        0xFFFFF0 to "Ivory",
        0xB56EDC to "Lavender",
        0xFFF700 to "Lemon",
        0xCEA2FD to "Lilac",
        0xAAFF32 to "Lime",
        0xFF00FF to "Magenta",
        0x800000 to "Maroon",
        0x3EB489 to "Mint",
        0xCEB301 to "Mustard",
        0x000080 to "Navy Blue",
        0x808010 to "Olive",
        0xFFA500 to "Orange",
        0xFFB07C to "Peach",
        0xFFC0CB to "Pink",
        0x66386A to "Plum",
        0x800080 to "Purple",
        0xFF0000 to "Red",
        0xFF007F to "Rose",
        0x4169E1 to "Royal Blue",
        0xFF796C to "Salmon",
        0xFF2400 to "Scarlet",
        0x53FCA1 to "Sea Green",
        0xC0C0C0 to "Silver",
        0x9FB9E2 to "Sky Blue",
        0xD1B26F to "Tan",
        0x008080 to "Teal",
        0x06C2AC to "Turquoise",
        0x9A0EEA to "Violet",
        0xFFFFFF to "White",
        0xFFFF00 to "Yellow",
    )

    fun label(argb: Int): String {
        val rgb = argb and 0xFFFFFF
        palette[rgb]?.let { return it }
        val nearest = palette.minBy { (candidate, _) ->
            val red = (rgb shr 16) - (candidate shr 16)
            val green = ((rgb shr 8) and 255) - ((candidate shr 8) and 255)
            val blue = (rgb and 255) - (candidate and 255)
            2 * red * red + 4 * green * green + 3 * blue * blue
        }
        return "Near ${nearest.value}"
    }
}
