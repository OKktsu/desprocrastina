package app.desprocrastina

import android.content.Context
import android.content.SharedPreferences
import app.desprocrastina.core.GuardEngine
import app.desprocrastina.core.GuardStore
import app.desprocrastina.core.KNOWN_APPS
import app.desprocrastina.core.PomodoroConfig

/** Configuração e estado persistidos em SharedPreferences. */
class Prefs(context: Context) : GuardStore {
    private val sp = context.applicationContext.getSharedPreferences("desprocrastina", Context.MODE_PRIVATE)

    var monitored: Set<String>
        get() = sp.getStringSet(KEY_MONITORED, null)
            ?: KNOWN_APPS.filter { it.defaultOn }.map { it.pkg }.toSet()
        set(value) = sp.edit().putStringSet(KEY_MONITORED, value).apply()

    var blockMinutes: Int
        get() = sp.getInt(KEY_BLOCK_MIN, 5)
        set(value) = sp.edit().putInt(KEY_BLOCK_MIN, value).apply()

    var graceMinutes: Int
        get() = sp.getInt(KEY_GRACE_MIN, 10)
        set(value) = sp.edit().putInt(KEY_GRACE_MIN, value).apply()

    var themeId: String
        get() = sp.getString(KEY_THEME, null) ?: "escuro"
        set(value) = sp.edit().putString(KEY_THEME, value).apply()

    override var pomodoroStartedAt: Long
        get() = sp.getLong(KEY_POMODORO, 0L)
        set(value) = sp.edit().putLong(KEY_POMODORO, value).apply()

    /** Avisa quando o Pomodoro liga ou desliga. Guarde a referência devolvida. */
    fun onPomodoroChange(action: () -> Unit): SharedPreferences.OnSharedPreferenceChangeListener {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == KEY_POMODORO) action() }
        sp.registerOnSharedPreferenceChangeListener(listener)
        return listener
    }

    /** Tempos que a pessoa escolheu na tela de ajuda. */
    var chosenConfig: PomodoroConfig
        get() = PomodoroConfig.decode(sp.getString("pomodoro_chosen", null))
        set(value) = sp.edit().putString("pomodoro_chosen", value.encode()).apply()

    /** Tempos do ciclo em andamento (o "só 5 minutos" não muda os escolhidos). */
    override var pomodoroConfig: PomodoroConfig
        get() = PomodoroConfig.decode(sp.getString("pomodoro_run", null))
        set(value) = sp.edit().putString("pomodoro_run", value.encode()).apply()

    var planTask: String
        get() = sp.getString("plan_task", "").orEmpty()
        set(value) = sp.edit().putString("plan_task", value).apply()
    var planStep: String
        get() = sp.getString("plan_step", "").orEmpty()
        set(value) = sp.edit().putString("plan_step", value).apply()
    var planWhen: String
        get() = sp.getString("plan_when", "").orEmpty()
        set(value) = sp.edit().putString("plan_when", value).apply()

    override var blockedUntil: Long
        get() = sp.getLong(KEY_BLOCKED_UNTIL, 0L)
        set(value) = sp.edit().putLong(KEY_BLOCKED_UNTIL, value).apply()

    override fun allowedUntil(pkg: String) = sp.getLong(ALLOWED_PREFIX + pkg, 0L)
    override fun setAllowedUntil(pkg: String, until: Long) {
        sp.edit().putLong(ALLOWED_PREFIX + pkg, until).apply()
    }
    override fun clearAllowed() {
        val ed = sp.edit()
        sp.all.keys.filter { it.startsWith(ALLOWED_PREFIX) }.forEach(ed::remove)
        ed.apply()
    }

    /** As lambdas leem as prefs a cada chamada, então mudanças na tela de configuração valem na hora. */
    fun engine() = GuardEngine(
        store = this,
        monitored = { monitored },
        blockMs = { blockMinutes * 60_000L },
        graceMs = { graceMinutes * 60_000L },
    )

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_POMODORO = "pomodoro_started_at"
        const val KEY_MONITORED = "monitored"
        const val KEY_BLOCK_MIN = "block_minutes"
        const val KEY_GRACE_MIN = "grace_minutes"
        const val KEY_BLOCKED_UNTIL = "blocked_until"
        const val ALLOWED_PREFIX = "allowed_until:"
    }
}
