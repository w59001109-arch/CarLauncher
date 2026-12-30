package tw.hrv.v9;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.util.List;

/** Owns the Android session listener, active controller and transport commands. */
final class MusicSessions {
    private final Main app;
    final MediaStrip strip;
    private MediaController controller;
    private boolean watching;
    private long nextSessionCheck;

    MusicSessions(Main app) {
        this.app = app;
        strip = new MediaStrip(app, this);
    }

    void check(long now) {
        if (now >= nextSessionCheck) sync();
        else strip.refresh();
    }

    void stop() {
        nextSessionCheck = 0;
        disconnect();
    }

    String status() {
        return strip.status() + " listener=" + watching;
    }

    String activePackage() {
        return controller == null ? null : controller.getPackageName();
    }

    PlaybackState playbackState() {
        try {
            return controller == null ? null : controller.getPlaybackState();
        } catch (SecurityException denied) {
            return null;
        }
    }

    private static int priority(PlaybackState state) {
        if (state == null) return 0;
        switch (state.getState()) {
            case PlaybackState.STATE_PLAYING : return 3;
            case PlaybackState.STATE_BUFFERING :
            case PlaybackState.STATE_CONNECTING : return 2;
            case PlaybackState.STATE_PAUSED :
            case PlaybackState.STATE_STOPPED : return 1;
            default: return 0;
        }
    }

    private static MediaController preferred(List<MediaController> sessions) {
        MediaController current = null;
        int best = 0;
        for (MediaController candidate : sessions) {
            int score = priority(candidate.getPlaybackState());
            if (score > best) {
                current = candidate;
                best = score;
                if (best == 3) break;
            }
        }
        return current;
    }

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionChanges = list -> sync();
    private final MediaController.Callback tracks = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata meta) {
            if (controller != null) strip.metadata(controller.getMetadata());
        }
        @Override public void onPlaybackStateChanged(PlaybackState state) { sync(); }
        @Override public void onSessionDestroyed() { sync(); }
    };
    private void disconnect() {
        if (watching) app.getSystemService(MediaSessionManager.class).removeOnActiveSessionsChangedListener(sessionChanges);
        watching = false;
        if (controller != null) controller.unregisterCallback(tracks);
        controller = null;
    }

    private void sync() {
        if (!app.started) return;
        nextSessionCheck = SystemClock.elapsedRealtime() + 3000;
        try {
            MediaSessionManager manager = app.getSystemService(MediaSessionManager.class);
            ComponentName listener = new ComponentName(app, Alerts.class);
            if (!watching) {
                manager.addOnActiveSessionsChangedListener(sessionChanges, listener, app.ui);
                watching = true;
            }
            MediaController current = preferred(manager.getActiveSessions(listener));
            if (controller != null && current != null && controller.getSessionToken().equals(current.getSessionToken())) {
                strip.refresh();
                return;
            }
            if (controller != null) controller.unregisterCallback(tracks);
            controller = current;
            if (controller != null) controller.registerCallback(tracks, app.ui);
            strip.metadata(current == null ? null : current.getMetadata());
        } catch (SecurityException denied) {
            disconnect();
            strip.accessNeeded();
        }
    }

    void key(int code) {
        if (sendToSession(code)) return;
        // Players that don't advertise transport actions may still accept media keys.
        AudioManager audio = app.getSystemService(AudioManager.class);
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }

    private boolean sendToSession(int code) {
        PlaybackState state = playbackState();
        if (state == null) return false;
        MediaController.TransportControls transport = controller.getTransportControls();
        long actions = state.getActions();
        switch (code) {
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                if ((actions & PlaybackState.ACTION_SKIP_TO_PREVIOUS) == 0) return false;
                transport.skipToPrevious();
                return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                if ((actions & PlaybackState.ACTION_SKIP_TO_NEXT) == 0) return false;
                transport.skipToNext();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (state.getState() == PlaybackState.STATE_PLAYING && (actions & PlaybackState.ACTION_PAUSE) != 0) {
                    transport.pause();
                    return true;
                }
                if (state.getState() == PlaybackState.STATE_PAUSED && (actions & PlaybackState.ACTION_PLAY) != 0) {
                    transport.play();
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    void mediaSettings() {
        new AlertDialog.Builder(app).setTitle("神盾與音樂")
            .setItems(new String[]{ "開啟神盾", "開啟通知存取設定", "音樂播放器" }, (d, i) -> {
                if (i == 0) app.launch(Main.RADAR);
                else if (i == 1) {
                    try { app.startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
                    catch (RuntimeException e) { app.toast("請至系統設定開啟通知存取"); }
                } else app.launch("com.syu.media");
            }).show();
    }
}
