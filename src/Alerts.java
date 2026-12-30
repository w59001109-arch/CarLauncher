package tw.hrv.v9;

import android.service.notification.*;
import android.app.Notification;
import android.os.*;

public class Alerts extends NotificationListenerService {
    static volatile String warning = "";
    static volatile long until;
    static String active;
    @Override public void onNotificationPosted(StatusBarNotification n) {
        if (!n.getPackageName().equals("tw.com.ainvest.outpack")) return;
        Bundle b = n.getNotification().extras;
        String content = (b.getCharSequence(Notification.EXTRA_TITLE, "") + "  "
                + b.getCharSequence(Notification.EXTRA_TEXT, "")).trim();
        if (content.matches(".*(測速|照相|區間|限速).*") &&
                content.matches(".*[0-9]+\\s*(公尺|公里|m|M|km/h|KM/H).*")) {
            active = n.getKey();
            warning = content;
            until = SystemClock.elapsedRealtime() + 12000;
        } else onNotificationRemoved(n);
    }
    @Override public void onNotificationRemoved(StatusBarNotification n) {
        if(n.getKey().equals(active)) until = 0;
    }
    @Override public void onListenerDisconnected() { until = 0; }
}
