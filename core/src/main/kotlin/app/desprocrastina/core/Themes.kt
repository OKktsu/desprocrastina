package app.desprocrastina.core

/** Paleta de um tema. Cores em "#RRGGBB"; raios em dp. A extensão tem a mesma lista em themes.js. */
data class Theme(
    val id: String,
    val label: String,
    val dark: Boolean,
    val bg: String,
    val surface: String,
    val line: String,
    val text: String,
    val muted: String,
    val primary: String,
    val onPrimary: String,
    val alert: String,
    val buttonRadius: Int = 4,
    val chipRadius: Int = 4,
    val serifTitles: Boolean = false,
)

val THEMES = listOf(
    Theme("escuro", "Preto", true, "#000000", "#0E0E0E", "#2A2A2A", "#FFFFFF", "#9A9A9A", "#FF5A2C", "#000000", "#FF5A2C"),
    Theme("menta", "Menta", false, "#F6F8F7", "#FFFFFF", "#D5DEDA", "#101A15", "#55635C", "#167A4A", "#FFFFFF", "#C23A28"),
    Theme("areia", "Areia", false, "#FBF6EE", "#F1E8D8", "#DCCFB8", "#2B2318", "#6B5D49", "#4F6B2F", "#FFFFFF", "#A8431C"),
    Theme("indigo", "Índigo", false, "#F3F4FD", "#FFFFFF", "#D9DBF0", "#17163A", "#585A7D", "#4B47C9", "#FFFFFF", "#B82E55"),
)

fun themeById(id: String?): Theme = THEMES.firstOrNull { it.id == id } ?: THEMES.first()
