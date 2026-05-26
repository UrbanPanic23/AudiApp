package com.example.main;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.RemoteViews;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.util.Locale;

public class MusicService extends Service {

    public static final String ACTION_PLAY = "com.example.main.ACTION_PLAY";
    public static final String ACTION_PAUSE = "com.example.main.ACTION_PAUSE";
    public static final String ACTION_NEXT = "com.example.main.ACTION_NEXT";
    public static final String ACTION_PREV = "com.example.main.ACTION_PREV";
    public static final String ACTION_UPDATE = "com.example.main.ACTION_UPDATE";
    public static final String CHANNEL_ID = "MusicPlayerChannel";
    public static final int NOTIFICATION_ID = 1;

    private final Handler updateHandler = new Handler(Looper.getMainLooper());
    private final Runnable updateTask = new Runnable() {
        @Override
        public void run() {
            if (ReproductorMusica.getInstancia().isPlaying()) {
                showNotification();
                updateHandler.postDelayed(this, 1000);
            }
        }
    };
    
    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) {
                ReproductorMusica.getInstancia().pauseInterno();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        
        IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(noisyReceiver, filter);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        ReproductorMusica reproductor = ReproductorMusica.getInstancia();
        reproductor.setContext(this);
        
        if (intent != null && intent.getAction() != null) {
            switch (intent.getAction()) {
                case ACTION_PLAY:
                case ACTION_PAUSE:
                    reproductor.playPause();
                    break;
                case ACTION_NEXT:
                    reproductor.siguiente();
                    break;
                case ACTION_PREV:
                    reproductor.anterior();
                    break;
            }
        }
        
        showNotification();
        
        updateHandler.removeCallbacks(updateTask);
        if (reproductor.isPlaying()) {
            updateHandler.post(updateTask);
        }
        
        return START_STICKY;
    }

    private void showNotification() {
        ReproductorMusica reproductor = ReproductorMusica.getInstancia();
        Cancion cancion = reproductor.getCancionActual();
        if (cancion == null) {
            stopForeground(true);
            return;
        }

        RemoteViews rv = new RemoteViews(getPackageName(), R.layout.notification_player_custom);
        
        rv.setTextViewText(R.id.notif_title, cancion.getTitulo());
        rv.setTextViewText(R.id.notif_artist, cancion.getArtista());
        rv.setTextViewText(R.id.notif_time, milToTime(reproductor.getPosicionActual()) + " / " + milToTime(reproductor.getDuracion()));

        Bitmap icon = list_files.getAlbumArt(this, cancion.getId(), cancion.getAlbumId(), cancion.getRuta());
        if (icon != null) {
            rv.setImageViewBitmap(R.id.notif_img, icon);
        } else {
            rv.setImageViewResource(R.id.notif_img, R.drawable.ic_music);
        }

        int playIcon = reproductor.isPlaying() ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play;
        rv.setImageViewResource(R.id.notif_play_pause, playIcon);

        rv.setOnClickPendingIntent(R.id.notif_prev, getPendingIntent(ACTION_PREV));
        rv.setOnClickPendingIntent(R.id.notif_play_pause, getPendingIntent(reproductor.isPlaying() ? ACTION_PAUSE : ACTION_PLAY));
        rv.setOnClickPendingIntent(R.id.notif_next, getPendingIntent(ACTION_NEXT));

        Intent intent = new Intent(this, MainActivity2.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_music)
                .setCustomContentView(rv)
                .setCustomBigContentView(rv)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setColor(0xFF1A1A2E)
                .setColorized(true)
                .setSilent(true)
                .build();

        startForeground(NOTIFICATION_ID, notification);
    }

    private PendingIntent getPendingIntent(String action) {
        Intent intent = new Intent(this, MusicService.class);
        intent.setAction(action);
        return PendingIntent.getService(this, action.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Reproductor de Música", NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private String milToTime(long mil) {
        if (mil <= 0) return "0:00";
        long seg = mil / 1000;
        return String.format(Locale.getDefault(), "%d:%02d", seg / 60, seg % 60);
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        updateHandler.removeCallbacks(updateTask);
        unregisterReceiver(noisyReceiver);
    }
}
