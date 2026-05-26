package com.example.main;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;

public class ReproductorMusica implements MediaPlayer.OnPreparedListener, MediaPlayer.OnErrorListener, MediaPlayer.OnCompletionListener {

    private static final String TAG = "ReproductorMusica";

    public interface ReproductorCallback {
        void onCancionCambiada(Cancion nuevaCancion);
        void onEstadoPlayPauseCambiado(boolean estaReproduciendo);
        default void onPreparada(int duracion) {}
    }

    private static ReproductorMusica instancia;
    private MediaPlayer mediaPlayer;
    private ArrayList<Cancion> listaCanciones = new ArrayList<>();
    private int indiceActual = -1;
    private Context context;
    
    private volatile boolean isPrepared = false;
    private volatile boolean isPreparing = false;
    private boolean modoRepetir = false;
    
    // Gestión de Foco de Audio (Comunicación con el sistema y otras apps)
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private final Object focusLock = new Object();
    private boolean resumeOnFocusGain = false;

    private final HandlerThread playerThread;
    private final Handler playerHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    
    private final CopyOnWriteArrayList<ReproductorCallback> callbacks = new CopyOnWriteArrayList<>();

    // Manejador de cambios de foco de audio
    private final AudioManager.OnAudioFocusChangeListener afChangeListener;

    private ReproductorMusica() {
        playerThread = new HandlerThread("MusicPlayerThread");
        playerThread.start();
        playerHandler = new Handler(playerThread.getLooper());

        afChangeListener = focusChange -> {
            switch (focusChange) {
                case AudioManager.AUDIOFOCUS_LOSS:
                    // Otra app (ej. Spotify) tomó el control permanentemente
                    synchronized (focusLock) { resumeOnFocusGain = false; }
                    pauseInterno();
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                    // Interrupción temporal (ej. llamada entrante)
                    synchronized (focusLock) { resumeOnFocusGain = isPlaying(); }
                    pauseInterno();
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                    // Interrupción leve (ej. notificación), bajamos el volumen
                    playerHandler.post(() -> {
                        synchronized (this) {
                            if (mediaPlayer != null && isPrepared) mediaPlayer.setVolume(0.15f, 0.15f);
                        }
                    });
                    break;
                case AudioManager.AUDIOFOCUS_GAIN:
                    // Recuperamos el control total del audio
                    playerHandler.post(() -> {
                        synchronized (this) {
                            if (mediaPlayer != null && isPrepared) mediaPlayer.setVolume(1.0f, 1.0f);
                        }
                    });
                    synchronized (focusLock) {
                        if (resumeOnFocusGain) {
                            resumeOnFocusGain = false;
                            playInterno();
                        }
                    }
                    break;
            }
        };

        playerHandler.post(this::inicializarMediaPlayer);
    }

    private void inicializarMediaPlayer() {
        try {
            synchronized (this) {
                isPrepared = false;
                isPreparing = false;
                if (mediaPlayer != null) {
                    try {
                        if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                        mediaPlayer.reset();
                        mediaPlayer.release();
                    } catch (Exception ignored) {}
                }
                mediaPlayer = new MediaPlayer();
                // Evita que el sistema mate el proceso de audio al apagar la pantalla
                if (context != null) mediaPlayer.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK);
                
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build());
                mediaPlayer.setOnPreparedListener(this);
                mediaPlayer.setOnErrorListener(this);
                mediaPlayer.setOnCompletionListener(this);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error inicializando MediaPlayer: " + e.getMessage());
        }
    }

    public static synchronized ReproductorMusica getInstancia() {
        if (instancia == null) instancia = new ReproductorMusica();
        return instancia;
    }

    public void setContext(Context context) {
        this.context = context.getApplicationContext();
        this.audioManager = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
        
        // Cargar estado de repetición desde SharedPreferences
        SharedPreferences prefs = this.context.getSharedPreferences("PlayerPrefs", Context.MODE_PRIVATE);
        this.modoRepetir = prefs.getBoolean("repeat", false);
    }

    public void agregarCallback(ReproductorCallback callback) {
        if (callback != null && !callbacks.contains(callback)) {
            callbacks.add(callback);
            Cancion actual = getCancionActual();
            if (actual != null) {
                callback.onCancionCambiada(actual);
                callback.onEstadoPlayPauseCambiado(isPlaying());
                if (isPrepared) callback.onPreparada(getDuracion());
            }
        }
    }

    public void eliminarCallback(ReproductorCallback callback) {
        callbacks.remove(callback);
    }

    public void prepararLista(ArrayList<Cancion> canciones, int indice) {
        playerHandler.post(() -> {
            synchronized (this) {
                this.listaCanciones = (canciones != null) ? new ArrayList<>(canciones) : new ArrayList<>();
                if (indice >= 0 && indice < this.listaCanciones.size()) {
                    this.indiceActual = indice;
                    reproducirCancionInterno(this.listaCanciones.get(this.indiceActual));
                }
            }
        });
    }

    private void reproducirCancionInterno(Cancion cancion) {
        if (cancion == null) return;
        try {
            synchronized (this) {
                isPrepared = false;
                isPreparing = true;
                if (mediaPlayer == null) inicializarMediaPlayer();
                mediaPlayer.reset();
                mediaPlayer.setDataSource(cancion.getRuta());
                mediaPlayer.prepareAsync();
            }
            notificarCancionCambiada(cancion);
        } catch (Exception e) {
            isPreparing = false;
            Log.e(TAG, "Error cargando archivo: " + cancion.getRuta(), e);
            mainHandler.post(this::siguiente);
        }
    }

    @Override
    public void onPrepared(MediaPlayer mp) {
        int duration;
        synchronized (this) {
            isPrepared = true;
            isPreparing = false;
            duration = mp.getDuration();
        }
        playInterno(); 
        notificarPreparada(duration);
    }

    private void playInterno() {
        playerHandler.post(() -> {
            if (requestAudioFocus()) {
                synchronized (this) {
                    if (mediaPlayer != null && isPrepared) {
                        mediaPlayer.start();
                        notificarEstadoCambiado(true);
                        actualizarService();
                    }
                }
            }
        });
    }

    public void pauseInterno() {
        playerHandler.post(() -> {
            synchronized (this) {
                if (mediaPlayer != null && isPrepared && mediaPlayer.isPlaying()) {
                    mediaPlayer.pause();
                    notificarEstadoCambiado(false);
                    actualizarService();
                }
            }
        });
    }

    private boolean requestAudioFocus() {
        if (audioManager == null) return true;
        
        if (focusRequest == null) {
            AudioAttributes playbackAttributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(playbackAttributes)
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener(afChangeListener)
                    .build();
        }
        
        int result = audioManager.requestAudioFocus(focusRequest);
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonAudioFocus() {
        if (audioManager != null && focusRequest != null) {
            audioManager.abandonAudioFocusRequest(focusRequest);
        }
    }

    @Override
    public boolean onError(MediaPlayer mp, int what, int extra) {
        synchronized (this) {
            isPrepared = false;
            isPreparing = false;
        }
        abandonAudioFocus();
        playerHandler.post(this::inicializarMediaPlayer);
        return true;
    }

    @Override
    public void onCompletion(MediaPlayer mp) {
        if (modoRepetir) {
            reproducirMismaCancion();
        } else {
            siguiente();
        }
    }

    private void reproducirMismaCancion() {
        playerHandler.post(() -> {
            synchronized (this) {
                if (indiceActual >= 0 && indiceActual < listaCanciones.size()) {
                    reproducirCancionInterno(listaCanciones.get(indiceActual));
                }
            }
        });
    }

    public void playPause() {
        playerHandler.post(() -> {
            synchronized (this) {
                if (isPrepared && mediaPlayer.isPlaying()) {
                    pauseInterno();
                    abandonAudioFocus();
                } else {
                    playInterno();
                }
            }
        });
    }

    public void siguiente() {
        playerHandler.post(() -> {
            synchronized (this) {
                if (listaCanciones.isEmpty()) return;
                indiceActual = (indiceActual + 1) % listaCanciones.size();
                reproducirCancionInterno(listaCanciones.get(indiceActual));
            }
        });
    }

    public void anterior() {
        playerHandler.post(() -> {
            synchronized (this) {
                if (listaCanciones.isEmpty()) return;
                int pos = 0;
                if (isPrepared) {
                    try { pos = mediaPlayer.getCurrentPosition(); } catch (Exception ignored) {}
                }
                if (pos > 3000) {
                    if (isPrepared) mediaPlayer.seekTo(0);
                } else {
                    indiceActual = (indiceActual - 1 + listaCanciones.size()) % listaCanciones.size();
                    reproducirCancionInterno(listaCanciones.get(indiceActual));
                }
            }
        });
    }

    public void seekTo(int msec) {
        playerHandler.removeCallbacksAndMessages("SEEK_TOKEN");
        playerHandler.postAtTime(() -> {
            synchronized (this) {
                if (mediaPlayer != null && isPrepared) {
                    try { mediaPlayer.seekTo(msec); } catch (Exception ignored) {}
                }
            }
        }, "SEEK_TOKEN", android.os.SystemClock.uptimeMillis());
    }

    public int getPosicionActual() {
        synchronized (this) {
            if (mediaPlayer != null && isPrepared) {
                try { return mediaPlayer.getCurrentPosition(); } catch (Exception e) { return 0; }
            }
        }
        return 0;
    }

    public int getDuracion() {
        synchronized (this) {
            if (mediaPlayer != null && isPrepared) {
                try { return mediaPlayer.getDuration(); } catch (Exception e) { return 0; }
            }
        }
        return 0;
    }

    public boolean isPlaying() {
        synchronized (this) {
            try { return mediaPlayer != null && isPrepared && mediaPlayer.isPlaying(); }
            catch (Exception e) { return false; }
        }
    }

    public Cancion getCancionActual() {
        synchronized (this) {
            if (indiceActual >= 0 && indiceActual < listaCanciones.size()) return listaCanciones.get(indiceActual);
        }
        return null;
    }

    public void setModoRepetir(boolean modoRepetir) {
        this.modoRepetir = modoRepetir;
        if (context != null) {
            SharedPreferences prefs = context.getSharedPreferences("PlayerPrefs", Context.MODE_PRIVATE);
            prefs.edit().putBoolean("repeat", modoRepetir).apply();
        }
    }

    public boolean isModoRepetir() {
        return modoRepetir;
    }

    private void notificarCancionCambiada(Cancion cancion) {
        mainHandler.post(() -> {
            for (ReproductorCallback cb : callbacks) cb.onCancionCambiada(cancion);
        });
    }

    private void notificarEstadoCambiado(boolean estaReproduciendo) {
        mainHandler.post(() -> {
            for (ReproductorCallback cb : callbacks) cb.onEstadoPlayPauseCambiado(estaReproduciendo);
        });
    }

    private void notificarPreparada(int duracion) {
        mainHandler.post(() -> {
            for (ReproductorCallback cb : callbacks) cb.onPreparada(duracion);
        });
    }

    private void actualizarService() {
        if (context != null) {
            mainHandler.post(() -> {
                try {
                    Intent intent = new Intent(context, MusicService.class);
                    intent.setAction(MusicService.ACTION_UPDATE);
                    ContextCompat.startForegroundService(context, intent);
                } catch (Exception e) {
                    Log.e(TAG, "Error actualizando servicio foreground", e);
                }
            });
        }
    }

    public void notificarCancionEliminada(String ruta) {
        playerHandler.post(() -> {
            synchronized (this) {
                for (int i = 0; i < listaCanciones.size(); i++) {
                    if (listaCanciones.get(i).getRuta().equals(ruta)) {
                        boolean esActual = (i == indiceActual);
                        listaCanciones.remove(i);
                        if (esActual) {
                            if (listaCanciones.isEmpty()) stopInterno();
                            else {
                                indiceActual = i % listaCanciones.size();
                                reproducirCancionInterno(listaCanciones.get(indiceActual));
                            }
                        } else if (i < indiceActual) {
                            indiceActual--;
                        }
                        break;
                    }
                }
            }
        });
    }

    private void stopInterno() {
        synchronized (this) {
            abandonAudioFocus();
            if (mediaPlayer != null) {
                try {
                    if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                    mediaPlayer.reset();
                } catch (Exception ignored) {}
                isPrepared = false;
                isPreparing = false;
                indiceActual = -1;
            }
        }
        notificarCancionCambiada(null);
        notificarEstadoCambiado(false);
    }
}
