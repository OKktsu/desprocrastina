package app.desprocrastina

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import app.desprocrastina.core.Pomodoro
import app.desprocrastina.core.PomodoroConfig

/** Liga e desliga o Pomodoro e agenda o aviso de cada troca de fase. */
object PomodoroControl {
    private const val CHANNEL = "pomodoro"
    private const val ID = 1

    fun start(context: Context, config: PomodoroConfig) {
        Prefs(context).pomodoroConfig = config
        Prefs(context).pomodoroStartedAt = System.currentTimeMillis()
        announce(context)
    }

    fun stop(context: Context) {
        Prefs(context).pomodoroStartedAt = 0
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(alarm(context))
        manager(context).cancel(ID)
    }

    /** Reagenda sem notificar (ex.: ao abrir o app depois de reiniciar o celular). */
    fun schedule(context: Context) {
        val now = Pomodoro.at(Prefs(context).pomodoroStartedAt, System.currentTimeMillis(), Prefs(context).pomodoroConfig) ?: return
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now.endsAt, alarm(context))
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now.endsAt, alarm(context))
        }
    }

    /** Avisa o que fazer agora e agenda o próximo aviso. */
    fun announce(context: Context) {
        val prefs = Prefs(context)
        if (prefs.pomodoroStartedAt == 0L) return
        val now = Pomodoro.at(prefs.pomodoroStartedAt, System.currentTimeMillis(), prefs.pomodoroConfig)
        if (now == null) {
            prefs.pomodoroStartedAt = 0
            val config = prefs.pomodoroConfig
            if (config.rounds == 1) {
                notify(context, "${config.focus} minutos feitos", "O pior já passou. Quer continuar? Inicie um Pomodoro.")
            } else {
                notify(context, "Ciclo completo", "Você fechou os ${config.rounds} focos. Muito bem.")
            }
            return
        }
        notify(context, "${now.phase.title} · ${now.minutes} min", now.phase.instruction)
        schedule(context)
    }

    private fun alarm(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, PomodoroReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun manager(context: Context) =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun notify(context: Context, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        manager(context).createNotificationChannel(
            NotificationChannel(CHANNEL, "Pomodoro", NotificationManager.IMPORTANCE_HIGH),
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_ring)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager(context).notify(ID, notification)
    }
}

class PomodoroReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = PomodoroControl.announce(context)
}
