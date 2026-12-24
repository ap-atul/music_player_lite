package com.atul.musicplayer.player;

import static android.content.Context.RECEIVER_EXPORTED;
import static com.atul.musicplayer.MPConstants.AUDIO_FOCUSED;
import static com.atul.musicplayer.MPConstants.AUDIO_NO_FOCUS_CAN_DUCK;
import static com.atul.musicplayer.MPConstants.AUDIO_NO_FOCUS_NO_DUCK;
import static com.atul.musicplayer.MPConstants.NEXT_ACTION;
import static com.atul.musicplayer.MPConstants.NOTIFICATION_ID;
import static com.atul.musicplayer.MPConstants.PLAY_PAUSE_ACTION;
import static com.atul.musicplayer.MPConstants.PREV_ACTION;
import static com.atul.musicplayer.MPConstants.STOP_ACTION;
import static com.atul.musicplayer.MPConstants.VOLUME_DUCK;
import static com.atul.musicplayer.MPConstants.VOLUME_NORMAL;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.atul.musicplayer.model.Music;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;


public class PlayerManager implements MediaPlayer.OnBufferingUpdateListener, MediaPlayer.OnCompletionListener, MediaPlayer.OnPreparedListener {

    private static final String TAG = "PlayerManager";

    private final Context context;
    private final PlayerService playerService;
    private final AudioManager audioManager;
    private final List<PlayerListener> playerListeners = new CopyOnWriteArrayList<>();
    private final PlayerQueue playerQueue;
    private final MutableLiveData<Integer> progressPercent = new MutableLiveData<>();
    private final Observer<Integer> progressObserver;
    private MediaPlayer mediaPlayer;
    private NotificationReceiver notificationReceiver;
    // the player only accepts start/pause/seek/getDuration once it is prepared
    private boolean prepared;
    private boolean playWhenReady;
    private boolean inForeground;
    private int currentAudioFocus = AUDIO_NO_FOCUS_NO_DUCK;
    private boolean playOnFocusGain;
    private final AudioManager.OnAudioFocusChangeListener audioFocusChangeListener =
            new AudioManager.OnAudioFocusChangeListener() {

                @Override
                public void onAudioFocusChange(final int focusChange) {
                    switch (focusChange) {
                        case AudioManager.AUDIOFOCUS_GAIN:
                            currentAudioFocus = AUDIO_FOCUSED;
                            break;
                        case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                            // Audio focus was lost, but it's possible to duck (i.e.: play quietly)
                            currentAudioFocus = AUDIO_NO_FOCUS_CAN_DUCK;
                            break;
                        case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                            // Lost audio focus, but will gain it back (shortly), so note whether
                            // playback should resume
                            currentAudioFocus = AUDIO_NO_FOCUS_NO_DUCK;
                            playOnFocusGain = playOnFocusGain || isPlaying() || (isMediaPlayer() && !prepared && playWhenReady);
                            break;
                        case AudioManager.AUDIOFOCUS_LOSS:
                            // Lost audio focus, probably "permanently"
                            currentAudioFocus = AUDIO_NO_FOCUS_NO_DUCK;
                            playOnFocusGain = false;
                            break;
                    }

                    if (mediaPlayer != null) {
                        // Update the player state based on the change
                        configurePlayerState();
                    }

                }
            };
    private MediaObserver mediaObserver;

    public PlayerManager(@NonNull PlayerService playerService) {
        this.playerService = playerService;
        this.context = playerService.getApplicationContext();
        this.playerQueue = PlayerQueue.getInstance();
        this.audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);

        progressObserver = percent -> {
            for (PlayerListener playerListener : playerListeners)
                playerListener.onPositionChanged(percent);
        };
        progressPercent.observeForever(progressObserver);
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    public void registerActionsReceiver() {
        notificationReceiver = new PlayerManager.NotificationReceiver();
        final IntentFilter intentFilter = new IntentFilter();

        intentFilter.addAction(PREV_ACTION);
        intentFilter.addAction(PLAY_PAUSE_ACTION);
        intentFilter.addAction(NEXT_ACTION);
        intentFilter.addAction(STOP_ACTION);
        intentFilter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        intentFilter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        intentFilter.addAction(Intent.ACTION_HEADSET_PLUG);
        intentFilter.addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            playerService.registerReceiver(notificationReceiver, intentFilter, RECEIVER_EXPORTED);
        } else {
            playerService.registerReceiver(notificationReceiver, intentFilter);
        }
    }

    public void unregisterActionsReceiver() {
        if (playerService != null && notificationReceiver != null) {
            try {
                playerService.unregisterReceiver(notificationReceiver);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }
        }
    }

    public void attachListener(PlayerListener playerListener) {
        playerListeners.add(playerListener);
    }

    public void detachListener(PlayerListener playerListener) {
        playerListeners.remove(playerListener);
    }

    private void setPlayerState(@PlayerListener.State int state) {
        for (PlayerListener listener : playerListeners) {
            listener.onStateChanged(state);
        }

        PlayerNotificationManager nm = playerService.getNotificationManager();
        if (nm != null) nm.updateNotification();

        int playbackState = isPlaying() ? PlaybackStateCompat.STATE_PLAYING : PlaybackStateCompat.STATE_PAUSED;
        int currentPosition = getCurrentPosition();

        MediaSessionCompat mediaSession = playerService.getMediaSessionCompat();
        if (mediaSession == null) return;

        mediaSession.setPlaybackState(
                new PlaybackStateCompat.Builder()
                        .setActions(
                                PlaybackStateCompat.ACTION_PLAY |
                                        PlaybackStateCompat.ACTION_PAUSE |
                                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT |
                                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS |
                                        PlaybackStateCompat.ACTION_SEEK_TO |
                                        PlaybackStateCompat.ACTION_PLAY_PAUSE)
                        .setState(playbackState, currentPosition, 0)
                        .build());
    }

    public Music getCurrentMusic() {
        return playerQueue.getCurrentMusic();
    }

    public int getCurrentPosition() {
        return mediaPlayer != null && prepared ? mediaPlayer.getCurrentPosition() : 0;
    }

    public int getDuration() {
        return mediaPlayer != null && prepared ? mediaPlayer.getDuration() : 0;
    }

    public PlayerQueue getPlayerQueue() {
        return playerQueue;
    }

    public void setPlayerListener(PlayerListener listener) {
        playerListeners.add(listener);
        listener.onPrepared();
    }

    public void setMusicList(List<Music> musicList) {
        playerQueue.setCurrentQueue(new ArrayList<>(musicList));
        initMediaPlayer(); // play now
    }

    public void setMusic(Music music) {
        List<Music> musicList = new ArrayList<>();
        musicList.add(music);
        playerQueue.setCurrentQueue(musicList);
        initMediaPlayer();
    }

    public void addMusicQueue(List<Music> musicList) {
        playerQueue.addMusicListToQueue(new ArrayList<>(musicList));

        if (mediaPlayer == null || !mediaPlayer.isPlaying())
            initMediaPlayer();  // play when ready
    }

    public int getAudioSessionId() {
        return (mediaPlayer != null) ? mediaPlayer.getAudioSessionId() : -1;
    }

    public void detachService() {
        if (!isPlaying() && !playOnFocusGain) {
            leaveForeground();
        }
    }

    public void attachService() {
        enterForeground();
    }

    /**
     * Android 12+ does not allow an app in the background to start a foreground service, except
     * for a few cases such as media buttons and notification actions.
     *
     * @return true if the service is running in the foreground
     */
    private boolean enterForeground() {
        if (inForeground) return true;

        PlayerNotificationManager nm = playerService.getNotificationManager();
        Notification notification = nm != null ? nm.createNotification() : null;
        if (notification == null) return false;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                playerService.startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                playerService.startForeground(NOTIFICATION_ID, notification);
            }
            inForeground = true;
        } catch (IllegalStateException | SecurityException e) {
            // ForegroundServiceStartNotAllowedException is an IllegalStateException
            Log.w(TAG, "Not allowed to start in the foreground", e);
        }
        return inForeground;
    }

    private void leaveForeground() {
        playerService.stopForeground(false);
        inForeground = false;
    }

    @Override
    public void onCompletion(MediaPlayer mp) {
        playNext();
        for (PlayerListener listener : playerListeners)
            listener.onPlaybackCompleted();
    }

    @Override
    public void onPrepared(MediaPlayer mp) {
        prepared = true;
        if (playWhenReady) {
            mp.start();
            playerService.ensureStarted();
            enterForeground();
            setPlayerState(PlayerListener.State.PLAYING);
        }

        for (PlayerListener listener : playerListeners)
            listener.onMusicSet(playerQueue.getCurrentMusic());

        if (mediaObserver == null) {
            mediaObserver = new MediaObserver();
            new Thread(mediaObserver).start();
        }
    }

    public boolean isPlaying() {
        return isMediaPlayer() && mediaPlayer.isPlaying();
    }

    public boolean isMediaPlayer() {
        return mediaPlayer != null;
    }

    public void pauseMediaPlayer() {
        playOnFocusGain = false;
        pause(false);
    }

    private void pause(boolean stayInForeground) {
        if (mediaPlayer == null) return;

        playWhenReady = false;
        if (isPlaying()) mediaPlayer.pause();
        if (!stayInForeground) leaveForeground();
        setPlayerState(PlayerListener.State.PAUSED);
    }

    public void resumeMediaPlayer() {
        if (isPlaying()) return;

        if (mediaPlayer == null) {
            initMediaPlayer(); // starts once prepared
            return;
        }

        if (!prepared) {
            playWhenReady = true;
            return;
        }

        // Without the foreground service the system would kill the playback, so stay paused
        // when it isn't allowed (eg: headset connected while the app is in the background).
        playerService.ensureStarted();
        if (!enterForeground()) return;

        mediaPlayer.start();
        setPlayerState(PlayerListener.State.PLAYING);
    }

    public void playPrev() {
        playerQueue.prev();
        initMediaPlayer();
    }

    public void playNext() {
        playerQueue.next();
        initMediaPlayer();
    }

    public void playPause() {
        if (isPlaying()) {
            playOnFocusGain = false;
            pause(true);
        } else {
            resumeMediaPlayer();
        }
    }

    /**
     * Stops the playback. The manager can still be used to play again afterwards.
     */
    public void release() {
        audioManager.abandonAudioFocus(audioFocusChangeListener);
        playOnFocusGain = false;
        playWhenReady = false;
        prepared = false;

        if (mediaObserver != null) {
            mediaObserver.stop();
            mediaObserver = null;
        }

        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }

        playerService.stopForeground(true);
        inForeground = false;
        PlayerNotificationManager nm = playerService.getNotificationManager();
        if (nm != null) nm.getNotificationManager().cancel(NOTIFICATION_ID);
        playerService.stopSelf();

        for (PlayerListener playerListener : playerListeners)
            playerListener.onRelease();
    }

    /**
     * Releases everything, called when the service is destroyed.
     */
    public void destroy() {
        unregisterActionsReceiver();
        release();
        progressPercent.removeObserver(progressObserver);
        playerListeners.clear();
    }

    public void seekTo(int position) {
        if (mediaPlayer != null && prepared) {
            mediaPlayer.seekTo(position);
        }
    }

    private void configurePlayerState() {

        if (currentAudioFocus == AUDIO_NO_FOCUS_NO_DUCK) {
            // We don't have audio focus and can't duck, so we have to pause. While waiting to get
            // focus back (eg: a phone call) stay in the foreground, as the service would not be
            // allowed to return to it from the background.
            pause(playOnFocusGain);
        } else {

            if (currentAudioFocus == AUDIO_NO_FOCUS_CAN_DUCK) {
                // We're permitted to play, but only if we 'duck', ie: play softly
                mediaPlayer.setVolume(VOLUME_DUCK, VOLUME_DUCK);
            } else {
                mediaPlayer.setVolume(VOLUME_NORMAL, VOLUME_NORMAL);
            }

            // If we were playing when we lost focus, we need to resume playing.
            if (playOnFocusGain) {
                playOnFocusGain = false;
                resumeMediaPlayer();
            }
        }
    }

    private void tryToGetAudioFocus() {
        final int result = audioManager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN);
        if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            currentAudioFocus = AUDIO_FOCUSED;
        } else {
            currentAudioFocus = AUDIO_NO_FOCUS_NO_DUCK;
        }
    }

    private void initMediaPlayer() {
        Music currentMusic = playerQueue.getCurrentMusic();
        if (currentMusic == null) return;

        prepared = false;
        playWhenReady = true;

        if (mediaPlayer != null) {
            mediaPlayer.reset();
        } else {
            mediaPlayer = new MediaPlayer();

            mediaPlayer.setOnPreparedListener(this);
            mediaPlayer.setOnCompletionListener(this);
            mediaPlayer.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK);
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
        }

        tryToGetAudioFocus();
        Uri trackUri = ContentUris.withAppendedId(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, currentMusic.id);

        try {
            mediaPlayer.setDataSource(context, trackUri);
            mediaPlayer.prepareAsync();
            setPlayerState(PlayerListener.State.PLAYING);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onBufferingUpdate(MediaPlayer mp, int percent) {
    }

    public class NotificationReceiver extends BroadcastReceiver {

        @Override
        public void onReceive(@NonNull final Context context, @NonNull final Intent intent) {
            // ACTION_HEADSET_PLUG is sticky: the current state is delivered on registration,
            // which is not the user plugging in a headset
            if (isInitialStickyBroadcast()) return;

            final String action = intent.getAction();

            Music currentSong = null;
            if (playerQueue.getCurrentQueue() != null)
                currentSong = playerQueue.getCurrentMusic();


            if (action != null && currentSong != null) {

                switch (action) {
                    case PREV_ACTION:
                        playPrev();
                        break;

                    case PLAY_PAUSE_ACTION:
                        playPause();
                        break;

                    case NEXT_ACTION:
                        playNext();
                        break;

                    case STOP_ACTION:
                        release();
                        return;

                    case BluetoothDevice.ACTION_ACL_DISCONNECTED:
                        pauseMediaPlayer();
                        break;
                    case BluetoothDevice.ACTION_ACL_CONNECTED:
                        if (!isPlaying()) {
                            resumeMediaPlayer();
                        }
                        break;

                    case Intent.ACTION_HEADSET_PLUG:
                        if (intent.hasExtra("state")) {
                            switch (intent.getIntExtra("state", -1)) {
                                //0 means disconnected
                                case 0:
                                    pauseMediaPlayer();
                                    break;
                                //1 means connected
                                case 1:
                                    if (!isPlaying()) {
                                        resumeMediaPlayer();
                                    }
                                    break;
                            }
                        }
                        break;

                    case AudioManager.ACTION_AUDIO_BECOMING_NOISY:
                        if (isPlaying()) {
                            pauseMediaPlayer();
                        }
                        break;
                }
            }
        }
    }

    private class MediaObserver implements Runnable {
        private final AtomicBoolean stop = new AtomicBoolean(false);

        public void stop() {
            stop.set(true);
        }

        @Override
        public void run() {
            while (!stop.get()) {
                try {

                    if (mediaPlayer != null && isPlaying()) {
                        int duration = mediaPlayer.getDuration();
                        if (duration > 0) {
                            int percent = mediaPlayer.getCurrentPosition() * 100 / duration;
                            progressPercent.postValue(percent);
                        }
                    }

                    Thread.sleep(100);

                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }
}
