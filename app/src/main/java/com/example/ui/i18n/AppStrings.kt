package com.example.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.AppLanguage
import com.example.data.ThemeMode

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.VI }

@Composable
fun tr(vi: String, en: String): String =
    if (LocalAppLanguage.current == AppLanguage.EN) en else vi

fun trText(lang: AppLanguage, vi: String, en: String): String =
    if (lang == AppLanguage.EN) en else vi

fun themeModeDisplayLabel(mode: ThemeMode, lang: AppLanguage): String = when (mode) {
    ThemeMode.DARK -> trText(lang, "Tối", "Dark")
    ThemeMode.LIGHT -> trText(lang, "Sáng", "Light")
    ThemeMode.SYSTEM -> trText(lang, "Hệ thống", "System")
}

fun categoryDisplayLabel(category: String, lang: AppLanguage): String = when (category) {
    "Tất cả" -> trText(lang, "Tất cả", "All")
    "Nổi bật" -> trText(lang, "Nổi bật", "Featured")
    "Dự án" -> trText(lang, "Dự án", "Projects")
    "Sự kiện" -> trText(lang, "Sự kiện", "Events")
    "Thảo luận" -> trText(lang, "Thảo luận", "Discussion")
    else -> category
}
