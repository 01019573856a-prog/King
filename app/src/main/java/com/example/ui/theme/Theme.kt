package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class AppThemeStyle(
    val arabicName: String,
    val subtitle: String,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewTertiary: Color,
    val previewDarkBg: Color,
    val previewLightBg: Color,
) {
    KING_CORAL(
        arabicName = "الكينج الكلاسيكي",
        subtitle = "مرجاني حيوي مع سماوي عصري",
        previewPrimary = CoralPrimary,
        previewSecondary = CyanSecondary,
        previewTertiary = AmberAccent,
        previewDarkBg = ObsidianBg,
        previewLightBg = AlabasterBg,
    ),
    ROYAL_GOLD(
        arabicName = "الذهب الملكي",
        subtitle = "فخامة ذهبية تليق بالأسد الملكي",
        previewPrimary = Color(0xFFF59E0B),
        previewSecondary = Color(0xFF38BDF8),
        previewTertiary = Color(0xFFFB7185),
        previewDarkBg = Color(0xFF0A0D16),
        previewLightBg = Color(0xFFFBF8F1),
    ),
    EMERALD_OASIS(
        arabicName = "الزمرد الفاخر",
        subtitle = "أخضر زمردي هادئ ولمسة ذهبية",
        previewPrimary = Color(0xFF10B981),
        previewSecondary = Color(0xFFFBBF24),
        previewTertiary = Color(0xFF2DD4BF),
        previewDarkBg = Color(0xFF061311),
        previewLightBg = Color(0xFFF2FBF8),
    ),
    NEON_VIOLET(
        arabicName = "ليالي البنفسج",
        subtitle = "بنفسجي مشرق ووردي نيون أنيق",
        previewPrimary = Color(0xFFA855F7),
        previewSecondary = Color(0xFFF472B6),
        previewTertiary = Color(0xFF38BDF8),
        previewDarkBg = Color(0xFF0E091A),
        previewLightBg = Color(0xFFFAF7FF),
    ),
    DEEP_OCEAN(
        arabicName = "أعماق المحيط",
        subtitle = "أزرق ياقوتي وأكوا مريح للعين",
        previewPrimary = Color(0xFF3B82F6),
        previewSecondary = Color(0xFF06B6D4),
        previewTertiary = Color(0xFFF59E0B),
        previewDarkBg = Color(0xFF060E1F),
        previewLightBg = Color(0xFFF3F8FF),
    ),
    CRIMSON_RUBY(
        arabicName = "الياقوت الناري",
        subtitle = "أحمر ياقوتي جريء مع كهرمان دافئ",
        previewPrimary = Color(0xFFF43F5E),
        previewSecondary = Color(0xFFFB923C),
        previewTertiary = Color(0xFFFACC15),
        previewDarkBg = Color(0xFF14080D),
        previewLightBg = Color(0xFFFFF6F8),
    ),
    DYNAMIC_YOU(
        arabicName = "ألوان النظام الذكية",
        subtitle = "تناسق تلقائي مع خلفية جهازك (أندرويد 12+)",
        previewPrimary = Color(0xFF6366F1),
        previewSecondary = Color(0xFF14B8A6),
        previewTertiary = Color(0xFFF59E0B),
        previewDarkBg = Color(0xFF0F172A),
        previewLightBg = Color(0xFFF8FAFC),
    ),
}

private val KingCoralDark = darkColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralContainerDark,
    onPrimaryContainer = Color(0xFFFFDAD2),
    secondary = CyanSecondary,
    onSecondary = Color(0xFF003640),
    secondaryContainer = CyanContainerDark,
    onSecondaryContainer = Color(0xFFA5F3FC),
    tertiary = AmberAccent,
    onTertiary = Color(0xFF332000),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHigh = SlateSurfaceHigh,
    outline = SlateOutline,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFECACA),
)

private val KingCoralLight = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralContainerLight,
    onPrimaryContainer = Color(0xFF4A180D),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = Color(0xFF083344),
    tertiary = AmberAccent,
    onTertiary = Color(0xFF332000),
    background = AlabasterBg,
    onBackground = TextPrimaryLight,
    surface = PureWhiteSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftGraySurface,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerHigh = SoftGraySurface,
    outline = LightOutline,
    error = ErrorRed,
    onError = Color.White,
)

private val RoyalGoldDark = darkColorScheme(
    primary = Color(0xFFF59E0B),
    onPrimary = Color(0xFF281800),
    primaryContainer = Color(0xFF452A00),
    onPrimaryContainer = Color(0xFFFDE68A),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF002B42),
    secondaryContainer = Color(0xFF0A344D),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFFFB7185),
    onTertiary = Color(0xFF3B0714),
    background = Color(0xFF0A0D16),
    onBackground = Color(0xFFFAF6EE),
    surface = Color(0xFF131826),
    onSurface = Color(0xFFFAF6EE),
    surfaceVariant = Color(0xFF1D2436),
    onSurfaceVariant = Color(0xFFA8B0C2),
    surfaceContainerHigh = Color(0xFF263047),
    outline = Color(0xFF36415C),
    error = ErrorRed,
    onError = Color.White,
)

private val RoyalGoldLight = lightColorScheme(
    primary = Color(0xFFD97706),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF451A03),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFFE11D48),
    onTertiary = Color.White,
    background = Color(0xFFFBF8F1),
    onBackground = Color(0xFF1C1917),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFF3EDE0),
    onSurfaceVariant = Color(0xFF57534E),
    surfaceContainerHigh = Color(0xFFEAE2D3),
    outline = Color(0xFFD6CEC0),
    error = ErrorRed,
    onError = Color.White,
)

private val EmeraldDark = darkColorScheme(
    primary = Color(0xFF10B981),
    onPrimary = Color(0xFF00281B),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF302000),
    secondaryContainer = Color(0xFF473100),
    onSecondaryContainer = Color(0xFFFEF08A),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF002B26),
    background = Color(0xFF061311),
    onBackground = Color(0xFFECFDF5),
    surface = Color(0xFF0D201D),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF152E2A),
    onSurfaceVariant = Color(0xFF94B5AC),
    surfaceContainerHigh = Color(0xFF1D3D38),
    outline = Color(0xFF28524B),
    error = ErrorRed,
    onError = Color.White,
)

private val EmeraldLight = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = Color(0xFF0D9488),
    onTertiary = Color.White,
    background = Color(0xFFF2FBF8),
    onBackground = Color(0xFF0F241E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F241E),
    surfaceVariant = Color(0xFFE3F5EE),
    onSurfaceVariant = Color(0xFF3E6257),
    surfaceContainerHigh = Color(0xFFD5ECE3),
    outline = Color(0xFFBCDCD0),
    error = ErrorRed,
    onError = Color.White,
)

private val NeonVioletDark = darkColorScheme(
    primary = Color(0xFFA855F7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = Color(0xFFE9D5FF),
    secondary = Color(0xFFF472B6),
    onSecondary = Color(0xFF420624),
    secondaryContainer = Color(0xFF631039),
    onSecondaryContainer = Color(0xFFFBCFE8),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF002B42),
    background = Color(0xFF0E091A),
    onBackground = Color(0xFFF5F3FF),
    surface = Color(0xFF171029),
    onSurface = Color(0xFFF5F3FF),
    surfaceVariant = Color(0xFF23193D),
    onSurfaceVariant = Color(0xFFB4A8D1),
    surfaceContainerHigh = Color(0xFF2D214F),
    outline = Color(0xFF3D2E6B),
    error = ErrorRed,
    onError = Color.White,
)

private val NeonVioletLight = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B0764),
    secondary = Color(0xFFDB2777),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF500724),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = Color(0xFFFAF7FF),
    onBackground = Color(0xFF1E1033),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E1033),
    surfaceVariant = Color(0xFFF0E9FE),
    onSurfaceVariant = Color(0xFF5B4C7A),
    surfaceContainerHigh = Color(0xFFE4D9FC),
    outline = Color(0xFFD5C4FA),
    error = ErrorRed,
    onError = Color.White,
)

private val DeepOceanDark = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF06B6D4),
    onSecondary = Color(0xFF002A33),
    secondaryContainer = Color(0xFF0E4A5C),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF2B1A00),
    background = Color(0xFF060E1F),
    onBackground = Color(0xFFF0F6FF),
    surface = Color(0xFF0D1A33),
    onSurface = Color(0xFFF0F6FF),
    surfaceVariant = Color(0xFF16274A),
    onSurfaceVariant = Color(0xFF9BB2D9),
    surfaceContainerHigh = Color(0xFF1F3561),
    outline = Color(0xFF2A467D),
    error = ErrorRed,
    onError = Color.White,
)

private val DeepOceanLight = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF083344),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = Color(0xFFF3F8FF),
    onBackground = Color(0xFF0B1C3D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0B1C3D),
    surfaceVariant = Color(0xFFE4EEFE),
    onSurfaceVariant = Color(0xFF445C85),
    surfaceContainerHigh = Color(0xFFD6E4FC),
    outline = Color(0xFFC2D6FA),
    error = ErrorRed,
    onError = Color.White,
)

private val CrimsonRubyDark = darkColorScheme(
    primary = Color(0xFFF43F5E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF6B0F26),
    onPrimaryContainer = Color(0xFFFFE4E6),
    secondary = Color(0xFFFB923C),
    onSecondary = Color(0xFF381600),
    secondaryContainer = Color(0xFF5C2805),
    onSecondaryContainer = Color(0xFFFFEDD5),
    tertiary = Color(0xFFFACC15),
    onTertiary = Color(0xFF2E2200),
    background = Color(0xFF14080D),
    onBackground = Color(0xFFFFF1F2),
    surface = Color(0xFF210F17),
    onSurface = Color(0xFFFFF1F2),
    surfaceVariant = Color(0xFF301622),
    onSurfaceVariant = Color(0xFFD6A8B8),
    surfaceContainerHigh = Color(0xFF3D1D2C),
    outline = Color(0xFF52283B),
    error = ErrorRed,
    onError = Color.White,
)

private val CrimsonRubyLight = lightColorScheme(
    primary = Color(0xFFE11D48),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E6),
    onPrimaryContainer = Color(0xFF4C0519),
    secondary = Color(0xFFEA580C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEDD5),
    onSecondaryContainer = Color(0xFF431407),
    tertiary = Color(0xFFCA8A04),
    onTertiary = Color.White,
    background = Color(0xFFFFF6F8),
    onBackground = Color(0xFF2E0B16),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2E0B16),
    surfaceVariant = Color(0xFFFCE7EC),
    onSurfaceVariant = Color(0xFF7D4959),
    surfaceContainerHigh = Color(0xFFF9D5DF),
    outline = Color(0xFFF4BDCB),
    error = ErrorRed,
    onError = Color.White,
)

val MediaFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MediaFlowTheme(
    darkTheme: Boolean = true,
    themeStyle: AppThemeStyle = AppThemeStyle.KING_CORAL,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme: ColorScheme = when (themeStyle) {
        AppThemeStyle.KING_CORAL -> if (darkTheme) KingCoralDark else KingCoralLight
        AppThemeStyle.ROYAL_GOLD -> if (darkTheme) RoyalGoldDark else RoyalGoldLight
        AppThemeStyle.EMERALD_OASIS -> if (darkTheme) EmeraldDark else EmeraldLight
        AppThemeStyle.NEON_VIOLET -> if (darkTheme) NeonVioletDark else NeonVioletLight
        AppThemeStyle.DEEP_OCEAN -> if (darkTheme) DeepOceanDark else DeepOceanLight
        AppThemeStyle.CRIMSON_RUBY -> if (darkTheme) CrimsonRubyDark else CrimsonRubyLight
        AppThemeStyle.DYNAMIC_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) RoyalGoldDark else RoyalGoldLight
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MediaFlowTypography,
            shapes = MediaFlowShapes,
            content = content,
        )
    }
}
