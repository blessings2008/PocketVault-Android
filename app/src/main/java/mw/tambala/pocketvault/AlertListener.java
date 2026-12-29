package mw.tambala.pocketvault;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Telephony;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Keeps AIRTELMONEY texts shown by the phone's SMS app. Everything else is ignored. */
public class AlertListener extends NotificationListenerService {
    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        // Only the default SMS app: any app could post a notification titled AIRTELMONEY.
        if (!sbn.getPackageName().equals(Telephony.Sms.getDefaultSmsPackage(this))) return;
        Notification n = sbn.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        Bundle extras = n.extras;
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title == null || !title.toString().replaceAll("\\s+", "").toUpperCase(Locale.ROOT).equals("AIRTELMONEY")) return;

        boolean added = false;
        for (String text : texts(extras)) added |= AlertStore.add(this, text);
        if (added) remind();
    }

    private static List<String> texts(Bundle extras) {
        List<String> out = new ArrayList<>();
        Parcelable[] messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (messages != null) {
            for (Parcelable m : messages) {
                CharSequence text = m instanceof Bundle ? ((Bundle) m).getCharSequence("text") : null;
                if (text != null) out.add(text.toString());
            }
        }
        if (out.isEmpty()) {
            CharSequence text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (text == null) text = extras.getCharSequence(Notification.EXTRA_TEXT);
            if (text != null) out.add(text.toString());
        }
        return out;
    }

    // Saving happens in the app, so ask the user to open it.
    private void remind() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("autosave", "Auto-save", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(1, new Notification.Builder(this, "autosave")
                .setSmallIcon(R.drawable.icon)
                .setContentTitle("New Airtel Money activity")
                .setContentText("Open PocketVault to run your auto-save.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}
