package com.emsi.voyageplanner.receiver;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.emsi.voyageplanner.Constants;
import com.emsi.voyageplanner.R;
import com.emsi.voyageplanner.VoyageDetailActivity;

/** BroadcastReceiver : affiche la notification de rappel de départ. */
public class ReminderReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "voyage_rappels";

    @Override
    public void onReceive(Context context, Intent intent) {
        long voyageId = intent.getLongExtra(Constants.EXTRA_VOYAGE_ID, -1);
        String destination = intent.getStringExtra(Constants.EXTRA_DESTINATION);
        if (destination == null) {
            destination = "";
        }

        // Android 13+ : sans permission POST_NOTIFICATIONS, on n'affiche rien
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        createChannel(context);

        // Un clic sur la notification ouvre le détail du voyage
        Intent open = new Intent(context, VoyageDetailActivity.class);
        open.putExtra(Constants.EXTRA_VOYAGE_ID, voyageId);
        PendingIntent contentIntent = PendingIntent.getActivity(context, (int) voyageId, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_plane)
                .setContentTitle(context.getString(R.string.notif_title, destination))
                .setContentText(context.getString(R.string.notif_text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(contentIntent)
                .setAutoCancel(true);

        NotificationManagerCompat.from(context).notify((int) voyageId, builder.build());
    }

    private void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    context.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(context.getString(R.string.notif_channel_desc));
            NotificationManager nm = context.getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }
}
