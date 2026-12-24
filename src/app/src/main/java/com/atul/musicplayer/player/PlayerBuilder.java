package com.atul.musicplayer.player;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.NonNull;

public class PlayerBuilder {
    private final Context context;
    private final PlayerListener playerListener;
    private PlayerService playerService;
    private PlayerManager playerManager;
    private boolean bound;
    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(@NonNull final ComponentName componentName, @NonNull final IBinder iBinder) {
            playerService = ((PlayerService.LocalBinder) iBinder).getInstance();
            playerManager = playerService.getPlayerManager();

            if (playerListener != null) {
                playerManager.setPlayerListener(playerListener);
            }
        }

        @Override
        public void onServiceDisconnected(@NonNull final ComponentName componentName) {
            playerService = null;
        }
    };

    public PlayerBuilder(Context context, PlayerListener listener) {
        this.context = context;
        this.playerListener = listener;

        bindService();
    }

    public PlayerManager getPlayerManager() {
        return playerManager;
    }

    public void bindService() {
        Intent intent = new Intent(context, PlayerService.class);
        bound = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE);
        try {
            context.startService(intent);
        } catch (IllegalStateException e) {
            // Not allowed when the activity is created in the background. The service is still
            // bound, and it starts itself when the playback starts.
            Log.w("PlayerBuilder", "Could not start the player service", e);
        }
    }

    public void unBindService() {
        if (playerManager != null) {
            playerManager.detachListener(playerListener);
            playerManager.detachService();
        }
        if (bound) {
            context.unbindService(serviceConnection);
            bound = false;
        }
    }
}
