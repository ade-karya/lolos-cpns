package id.lolos.cpns.ui.theme

import androidx.compose.ui.graphics.Color

/** Palet merek "Lolos CPNS": biru royal, aksen amber, hijau sukses, merah peringatan. */
object Brand {
    val Blue = Color(0xFF1D4ED8)
    val BlueBright = Color(0xFF2563EB)
    val BlueDark = Color(0xFF1E3A8A)
    val BlueSoft = Color(0xFFDBEAFE)
    val BlueTint = Color(0xFFEFF6FF)

    val Amber = Color(0xFFF59E0B)
    val AmberDark = Color(0xFF78350F)
    val AmberSoft = Color(0xFFFEF3C7)
    val AmberDeep = Color(0xFFB45309)

    val Teal = Color(0xFF0D9488)
    val TealDark = Color(0xFF115E59)
    val TealSoft = Color(0xFFCCFBF1)

    val Green = Color(0xFF16A34A)
    val GreenDark = Color(0xFF166534)
    val GreenSoft = Color(0xFFDCFCE7)

    val Red = Color(0xFFDC2626)
    val RedDark = Color(0xFF991B1B)
    val RedSoft = Color(0xFFFEE2E2)

    val Purple = Color(0xFF7C3AED)
    val PurpleDark = Color(0xFF4C1D95)
    val PurpleSoft = Color(0xFFEDE9FE)

    val Ink = Color(0xFF0F172A)
    val Slate = Color(0xFF475569)
    val SlateSoft = Color(0xFFF1F5F9)
    val Border = Color(0xFFE2E8F0)
    val BackgroundLight = Color(0xFFF5F7FF)
    val BackgroundDark = Color(0xFF0B1220)
    val SurfaceDark = Color(0xFF111A2E)
}

/** Pasangan warna latar lembut + teks kontras (tetap terbaca di tema terang maupun gelap). */
data class SoftPalette(val container: Color, val content: Color)

/** Warna badge per subtes. */
fun sectionPalette(section: String): SoftPalette = when (section.trim().uppercase()) {
    "TWK" -> SoftPalette(Brand.BlueSoft, Brand.BlueDark)
    "TIU" -> SoftPalette(Brand.PurpleSoft, Brand.PurpleDark)
    "TKP" -> SoftPalette(Brand.TealSoft, Brand.TealDark)
    "SKB" -> SoftPalette(Brand.AmberSoft, Brand.AmberDark)
    else -> SoftPalette(Color(0xFFE2E8F0), Brand.Ink)
}

val SuccessPalette = SoftPalette(Brand.GreenSoft, Brand.GreenDark)
val DangerPalette = SoftPalette(Brand.RedSoft, Brand.RedDark)
val WarningPalette = SoftPalette(Brand.AmberSoft, Brand.AmberDark)
val InfoPalette = SoftPalette(Brand.BlueSoft, Brand.BlueDark)
