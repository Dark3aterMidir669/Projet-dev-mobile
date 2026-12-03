package com.emsi.voyageplanner.util;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.emsi.voyageplanner.Constants;
import com.emsi.voyageplanner.model.Voyage;
import com.emsi.voyageplanner.receiver.ReminderReceiver;

import java.util.Calendar;

/**
 * Programme (ou annule) le rappel de départ : une alarme AlarmManager déclenche
 * le BroadcastReceiver {@link ReminderReceiver} la veille du départ à 09h00.
 */
public final class ReminderScheduler {
    private ReminderScheduler() {
    }

    public static void schedule(Context context, Voyage voyage) {
        cancel(context, voyage.getId());
        if (!voyage.isRappel()) {
            return;
        }
        Calendar c = DateUtils.isoToCalendar(voyage.getDateDebut());
        c.add(Calendar.DAY_OF_MONTH, -1);
        c.set(Calendar.HOUR_OF_DAY, 9);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long triggerAt = c.getTimeInMillis();
        if (triggerAt <= System.currentTimeMillis()) {
            return; // la veille du départ est déjà passée
        }
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(context, (int) voyage.getId(),
                intentFor(context, voyage.getId(), voyage.getDestination()),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (am != null) {
            // set() = alarme non exacte : aucune permission spéciale nécessaire
            am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        }
    }

    public static void cancel(Context context, long voyageId) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(context, (int) voyageId,
                intentFor(context, voyageId, ""),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (am != null && pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }

    /** Envoie immédiatement le broadcast (pratique pour la démonstration). */
    public static void sendTest(Context context, Voyage voyage) {
        context.sendBroadcast(intentFor(context, voyage.getId(), voyage.getDestination()));
    }

    private static Intent intentFor(Context context, long voyageId, String destination) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra(Constants.EXTRA_VOYAGE_ID, voyageId);
        intent.putExtra(Constants.EXTRA_DESTINATION, destination);
        return intent;
    }
}
