package com.atul.musicplayer.player;

import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.PowerManager;
import android.support.v4.media.session.MediaSessionCompat;
import android.util.Log;
import android.view.KeyEvent;

import com.atul.musicplayer.MPConstants;

public class PlayerService extends Service {

    private final IBinder iBinder = new LocalBinder();
    private PlayerManager playerManager;
    private PlayerNotificationManager notificationManager;
    private MediaSessionCompat mediaSessionCompat;
    private final MediaSessionCompat.Callback mediaSessionCallback = new MediaSessionCompat.Callback() {

        @Override
        public void onPlay() {
            if (playerManager != null) playerManager.resumeMediaPlayer();
        }

        @Override
        public void onPause() {
            if (playerManager != null) playerManager.pauseInForeground();
        }

        @Override
        public void onSkipToNext() {
            if (playerManager != null) playerManager.playNext();
        }

        @Override
        public void onSkipToPrevious() {
            if (playerManager != null) playerManager.playPrev();
        }

        @Override
        public void onFastForward() {
            super.onFastForward();
        }

        @Override
        public void onRewind() {
            if (playerManager != null) playerManager.seekTo(0);
        }

        @Override
        public void onStop() {
            if (playerManager != null) playerManager.pauseMediaPlayer();
        }

        @Override
        public void onSeekTo(long pos) {
            if (playerManager != null) playerManager.seekTo((int) pos);
        }

        @Override
        public boolean onMediaButtonEvent(Intent mediaButtonEvent) {
            return handleMediaButtonEvent(mediaButtonEvent);
        }
    };
    private PowerManager.WakeLock wakeLock;

    public PlayerService() {
    }

    public PlayerManager getPlayerManager() {
        return playerManager;
    }

    public PlayerNotificationManager getNotificationManager() {
        return notificationManager;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            // START_STICKY restarted the service after the OS killed it.
            // There is no player state to restore, so cancel any stale notification
            // that may have survived the kill and shut down cleanly.
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(MPConstants.NOTIFICATION_ID);
            stopSelf();
            return START_NOT_STICKY;
        }

        // App brought back to foreground via notification tap — re-attach as foreground
        // service so the notification stays pinned while music is playing.
        if (playerManager != null && playerManager.isPlaying())
            playerManager.attachService();

        return START_STICKY;
    }

    private void configureMediaSession() {
        Intent mediaButtonIntent = new Intent(Intent.ACTION_MEDIA_BUTTON);
        ComponentName mediaButtonReceiverComponentName = new ComponentName(this, PlayerManager.NotificationReceiver.class);
        PendingIntent mediaButtonReceiverPendingIntent = PendingIntent.getBroadcast(this, 0, mediaButtonIntent, PendingIntent.FLAG_IMMUTABLE);

        mediaSessionCompat = new MediaSessionCompat(this, MPConstants.MEDIA_SESSION_TAG, mediaButtonReceiverComponentName, mediaButtonReceiverPendingIntent);
        mediaSessionCompat.setActive(true);
        mediaSessionCompat.setCallback(mediaSessionCallback);
        mediaSessionCompat.setMediaButtonReceiver(mediaButtonReceiverPendingIntent);
    }

    private boolean handleMediaButtonEvent(Intent mediaButtonEvent) {
        boolean isSuccess = false;
        if (mediaButtonEvent == null || playerManager == null) {
            return false;
        }

        KeyEvent keyEvent = mediaButtonEvent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
        if (keyEvent == null) {
            return false;
        }

        if (keyEvent.getAction() == KeyEvent.ACTION_DOWN) {
            switch (keyEvent.getKeyCode()) {
                case KeyEvent.KEYCODE_MEDIA_PAUSE:
                    playerManager.pauseInForeground();
                    isSuccess = true;
                    break;

                case KeyEvent.KEYCODE_MEDIA_PLAY:
                    playerManager.resumeMediaPlayer();
                    isSuccess = true;
                    break;

                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_HEADSETHOOK:
                    playerManager.playPause();
                    isSuccess = true;
                    break;

                case KeyEvent.KEYCODE_MEDIA_CLOSE:
                case KeyEvent.KEYCODE_MEDIA_STOP:
                    playerManager.pauseMediaPlayer();
                    isSuccess = true;
                    break;

                case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                    playerManager.playPrev();
                    isSuccess = true;
                    break;

                case KeyEvent.KEYCODE_MEDIA_NEXT:
                    playerManager.playNext();
                    isSuccess = true;
                    break;

                case KeyEvent.KEYCODE_MEDIA_REWIND:
                    playerManager.seekTo(0);
                    isSuccess = true;
                    break;
            }
        }

        return isSuccess;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (playerManager != null) {
            if (playerManager.isPlaying()) {
                // Music is active — re-confirm foreground so OS won't kill the service.
                playerManager.attachService();
            } else {
                // Nothing playing — clean up so no orphaned notification lingers.
                playerManager.release();
            }
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return iBinder;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (wakeLock == null) {
            PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, getClass().getName());
            wakeLock.setReferenceCounted(false);
        }

        configureMediaSession();

        // Lives as long as the service: onBind isn't called again when re-binding, and the media
        // session can call back at any time.
        notificationManager = new PlayerNotificationManager(this);
        playerManager = new PlayerManager(this);
        playerManager.registerActionsReceiver();
    }

    /**
     * Keeps the service alive after the activity unbinds.
     */
    void ensureStarted() {
        try {
            startService(new Intent(this, PlayerService.class));
        } catch (IllegalStateException e) {
            // not allowed from the background
            Log.w(MPConstants.MEDIA_SESSION_TAG, "Could not start the player service", e);
        }
    }

    @Override
    public void onDestroy() {
        if (playerManager != null) {
            playerManager.destroy();
        }
        if (mediaSessionCompat != null) {
            mediaSessionCompat.setActive(false);
            mediaSessionCompat.release();
            mediaSessionCompat = null;
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        notificationManager = null;
        playerManager = null;

        super.onDestroy();
    }

    public MediaSessionCompat getMediaSessionCompat() {
        return mediaSessionCompat;
    }

    class LocalBinder extends Binder {
        public PlayerService getInstance() {
            return PlayerService.this;
        }
    }
}