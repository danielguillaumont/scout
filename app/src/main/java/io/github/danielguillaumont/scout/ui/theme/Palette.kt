package io.github.danielguillaumont.scout.ui.theme

/**
 * Raw brand colours from BRAND.md section 10.1, as ARGB longs so plain JVM tests can check
 * contrast without Compose. Nothing outside `ui/theme` should hard-code a colour.
 */
object Palette {
    // Light
    const val BiscuitCream = 0xFFFFF7EC
    const val Paper = 0xFFFFFFFF
    const val Oat = 0xFFF3E9DA
    const val Crumb = 0xFFE3D5C0
    const val Ink = 0xFF1B2333
    const val Slate = 0xFF5A6172
    const val CollarBlue = 0xFF3049D8
    const val TagTint = 0xFFE6EAFF
    const val DeepCollar = 0xFF1E2C8C
    const val FurTan = 0xFFD9A066
    const val PatchBrown = 0xFF6B4423
    const val MuzzleCream = 0xFFFFF1DC
    const val TennisBall = 0xFFC8E64A
    const val TagGold = 0xFFF2C14E
    const val Tongue = 0xFFE88A93

    // Verdicts (light)
    const val ScamFill = 0xFFE5484D
    const val ScamTint = 0xFFFCEBEB
    const val ScamText = 0xFFA32D2D
    const val CarefulFill = 0xFFF5A524
    const val CarefulTint = 0xFFFDF1DC
    const val CarefulText = 0xFF8A5300
    const val ClearFill = 0xFF30A46C
    const val ClearTint = 0xFFE4F5EC
    const val ClearText = 0xFF1F6B45

    // Dark
    const val NightWalk = 0xFF121726
    const val NightSurface = 0xFF1C2235
    const val NightSurfaceVariant = 0xFF262D44
    const val NightOutline = 0xFF3A4260
    const val MoonCream = 0xFFF5EEE2
    const val NightSlate = 0xFFAEB4C4
    const val CollarBlueLight = 0xFF8C9BFF
    const val NightOnPrimary = 0xFF101A5C
    const val NightTagTint = 0xFF2A3470
    const val NightTagText = 0xFFDDE2FF
    const val ScamTintDark = 0xFF3D1F26
    const val ScamTextDark = 0xFFFFB3B5
    const val CarefulTintDark = 0xFF3B2E1A
    const val CarefulTextDark = 0xFFFFD38A
    const val ClearTintDark = 0xFF1B3529
    const val ClearTextDark = 0xFF8FE0B5
}
