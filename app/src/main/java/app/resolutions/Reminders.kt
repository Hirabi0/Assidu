package app.resolutions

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
import android.net.Uri
import android.os.Build
import androidx.core.content.edit
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private const val CHANNEL = "rappels"
private const val EVENING_ID = 1
private const val FIRE = "app.resolutions.RAPPEL"
private const val DONE = "app.resolutions.FAIT"
private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

/** Une seule alarme à la fois, pour le prochain rappel ; chaque changement la recalcule. */
object Reminders {
    private fun settings(context: Context) = context.getSharedPreferences("parametres", Context.MODE_PRIVATE)
    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)
    private fun notifications(context: Context) = context.getSystemService(NotificationManager::class.java)

    fun evening(context: Context): Int? = settings(context).getInt("rappel", -1).takeIf { it >= 0 }

    fun setEvening(context: Context, minutes: Int?) {
        settings(context).edit { putInt("rappel", minutes ?: -1) }
        refresh(context)
    }

    fun allowed(context: Context): Boolean = notifications(context).areNotificationsEnabled()

    /** Sans cette autorisation, Android peut retarder un rappel pour économiser la batterie. */
    fun punctual(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms(context).canScheduleExactAlarms()

    fun refresh(context: Context) {
        val all = Store.of(context).all
        clearDone(context, all)
        val next = nextReminder(all, evening(context), LocalDateTime.now())
        val intent = Intent(context, ReminderReceiver::class.java).setAction(FIRE)
        if (next == null) {
            alarms(context).cancel(PendingIntent.getBroadcast(context, 0, intent, FLAGS))
            return
        }
        intent.putExtra("day", next.toLocalDate().toEpochDay()).putExtra("minute", next.hour * 60 + next.minute)
        val operation = PendingIntent.getBroadcast(context, 0, intent, FLAGS)
        val time = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (punctual(context)) alarms(context).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, operation)
        else alarms(context).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, operation)
    }

    /** Retire les notifications de ce qui vient d'être coché. */
    private fun clearDone(context: Context, all: List<Resolution>) {
        val shown = notifications(context).activeNotifications
        if (shown.isEmpty()) return
        val left = remaining(all, LocalDate.now())
        shown.forEach { note ->
            val stale = if (note.tag == null) left.isEmpty() else left.none { it.habit.id == note.tag }
            if (stale) notifications(context).cancel(note.tag, note.id)
        }
    }

    fun show(context: Context, day: LocalDate, minute: Int) {
        // Un rappel livré bien après minuit ne concerne plus la journée en cours.
        if (day != LocalDate.now() || !allowed(context)) return
        val manager = notifications(context)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Rappels", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val left = remaining(Store.of(context).all, day)
        left.filter { it.habit.reminder == minute }.forEach { (resolution, habit) ->
            val done = Intent(context, ReminderReceiver::class.java).setAction(DONE)
                // L'adresse distingue les boutons de deux notifications.
                .setData(Uri.fromParts("assidu", habit.id, null))
                .putExtra("day", day.toEpochDay()).putExtra("resolution", resolution.id).putExtra("habit", habit.id)
            val text = if (resolution.subs.isEmpty()) resolution.why else resolution.title
            val note = base(context).setContentTitle(habit.title).setContentText(text)
                .addAction(
                    Notification.Action.Builder(
                        null, "C'est fait", PendingIntent.getBroadcast(context, 0, done, FLAGS),
                    ).build(),
                )
            manager.notify(habit.id, 0, note.build())
        }
        if (evening(context) == minute && left.isNotEmpty()) {
            val names = left.joinToString { it.habit.title }
            val title = if (left.size == 1) "Il te reste une chose à cocher" else "Il te reste ${left.size} choses à cocher"
            val note = base(context).setContentTitle(title).setContentText(names)
                .setStyle(Notification.BigTextStyle().bigText(names))
            manager.notify(EVENING_ID, note.build())
        }
    }

    private fun base(context: Context) = Notification.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.today)
        .setColor(context.getColor(R.color.launcher))
        .setAutoCancel(true)
        .setContentIntent(
            PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), FLAGS,
            ),
        )

    /** Faut-il encore demander l'autorisation d'afficher des notifications ? */
    fun mustAsk(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
}

/** Reçoit l'alarme, le bouton « C'est fait », et ce qui efface les alarmes (redémarrage, changement d'heure). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            FIRE -> {
                val day = LocalDate.ofEpochDay(intent.getLongExtra("day", 0))
                Reminders.show(context, day, intent.getIntExtra("minute", -1))
                Reminders.refresh(context)
            }
            DONE -> markDone(context, intent)
            else -> Reminders.refresh(context)
        }
    }

    private fun markDone(context: Context, intent: Intent) {
        val store = Store.of(context)
        val habitId = intent.getStringExtra("habit") ?: return
        context.getSystemService(NotificationManager::class.java).cancel(habitId, 0)
        val item = store.all.find { it.id == intent.getStringExtra("resolution") } ?: return
        val habit = (item.subs + daily(item)).find { it.id == habitId } ?: return
        val next = withDays(item, habitId, habit.days + intent.getLongExtra("day", 0))
        // Android peut fermer l'application dès la fin de cette méthode : on attend l'écriture.
        val pending = goAsync()
        store.change(put(store.all, next)).invokeOnCompletion { pending.finish() }
    }
}
