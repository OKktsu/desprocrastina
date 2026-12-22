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
    val buttonRadius: Int = 16,
    val chipRadius: Int = 20,
    val serifTitles: Boolean = false,
)

val THEMES = listOf(
    Theme("escuro", "Escuro", true, "#0F1412", "#18201D", "#2C3833", "#F2F5F3", "#9AA8A1", "#5FD39A", "#08130D", "#FF7A66"),
    Theme("menta", "Menta", false, "#F6F8F7", "#FFFFFF", "#D5DEDA", "#101A15", "#55635C", "#167A4A", "#FFFFFF", "#C23A28"),
    Theme("areia", "Areia", false, "#FBF6EE", "#F1E8D8", "#DCCFB8", "#2B2318", "#6B5D49", "#4F6B2F", "#FFFFFF", "#A8431C", 8, 8, true),
    Theme("indigo", "Índigo", false, "#F3F4FD", "#FFFFFF", "#D9DBF0", "#17163A", "#585A7D", "#4B47C9", "#FFFFFF", "#B82E55", 32, 20),
)

fun themeById(id: String?): Theme = THEMES.firstOrNull { it.id == id } ?: THEMES.first()
