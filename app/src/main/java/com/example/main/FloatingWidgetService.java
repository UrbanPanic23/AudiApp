package com.example.main;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.Locale;

public class FloatingWidgetService extends Service implements ReproductorMusica.ReproductorCallback {

    private WindowManager windowManager;
    private View floatingView;
    private WindowManager.LayoutParams params;
    private ReproductorMusica reproductor;

    private ImageView imgAlbum;
    private TextView tvNombre, tvProgress;
    private ImageButton btnPlay, btnPrev, btnNext;
    private LinearProgressIndicator miniProgress;

    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (reproductor != null && reproductor.isPlaying()) {
                int pos = reproductor.getPosicionActual();
                if (miniProgress != null) miniProgress.setProgress(pos);
                if (tvProgress != null) tvProgress.setText(milToTime(pos));
            }
            progressHandler.postDelayed(this, 1000);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        reproductor = ReproductorMusica.getInstancia();
        
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        
        // Usamos ContextThemeWrapper para que MaterialCardView pueda inflarse correctamente en un Service
        ContextThemeWrapper themeWrapper = new ContextThemeWrapper(this, R.style.Theme_Main);
        floatingView = LayoutInflater.from(themeWrapper).inflate(R.layout.playing_float, null);

        int layoutType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);

        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 0;
        params.y = 100;

        bindViews();
        setupListeners();
        
        windowManager.addView(floatingView, params);

        // Agregamos el callback DESPUÉS de inflar y bindear las vistas para evitar NPE
        reproductor.agregarCallback(this);
        
        actualizarUI(reproductor.getCancionActual());
        progressHandler.post(progressRunnable);
    }

    private void bindViews() {
        imgAlbum = floatingView.findViewById(R.id.imagen_album);
        tvNombre = floatingView.findViewById(R.id.nombre_cancion);
        tvProgress = floatingView.findViewById(R.id.progress);
        btnPlay = floatingView.findViewById(R.id.playBtn);
        btnPrev = floatingView.findViewById(R.id.prevBtn);
        btnNext = floatingView.findViewById(R.id.nextBtn);
        miniProgress = floatingView.findViewById(R.id.mini_progress);
    }

    private void setupListeners() {
        btnPlay.setOnClickListener(v -> reproductor.playPause());
        btnPrev.setOnClickListener(v -> reproductor.anterior());
        btnNext.setOnClickListener(v -> reproductor.siguiente());

        // Permitir arrastrar el widget desde el contenedor de información
        View infoContainer = floatingView.findViewById(R.id.info_container);
        if (infoContainer != null) {
            infoContainer.setOnTouchListener(new View.OnTouchListener() {
                private int initialX, initialY;
                private float initialTouchX, initialTouchY;

                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    switch (event.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            initialX = params.x;
                            initialY = params.y;
                            initialTouchX = event.getRawX();
                            initialTouchY = event.getRawY();
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            params.x = initialX + (int) (event.getRawX() - initialTouchX);
                            params.y = initialY + (int) (event.getRawY() - initialTouchY);
                            windowManager.updateViewLayout(floatingView, params);
                            return true;
                        case MotionEvent.ACTION_UP:
                            v.performClick();
                            return true;
                    }
                    return false;
                }
            });
        }
    }

    private void actualizarUI(Cancion cancion) {
        if (floatingView == null) return;

        if (cancion == null) {
            floatingView.setVisibility(View.GONE);
            return;
        }
        floatingView.setVisibility(View.VISIBLE);
        if (tvNombre != null) tvNombre.setText(cancion.getTitulo());
        
        Bitmap bitmap = list_files.getAlbumArt(this, cancion.getId(), cancion.getAlbumId(), cancion.getRuta());
        if (imgAlbum != null) {
            if (bitmap != null) imgAlbum.setImageBitmap(bitmap);
            else imgAlbum.setImageResource(R.drawable.ic_music);
        }

        if (miniProgress != null) {
            int dur = reproductor.getDuracion();
            miniProgress.setMax(dur > 0 ? dur : (int) cancion.getDuracionMs());
        }

        actualizarIconoPlay();
    }

    private void actualizarIconoPlay() {
        if (btnPlay != null) {
            btnPlay.setImageResource(reproductor.isPlaying()
                    ? android.R.drawable.ic_media_pause
                    : android.R.drawable.ic_media_play);
        }
    }

    @Override
    public void onCancionCambiada(Cancion nuevaCancion) {
        actualizarUI(nuevaCancion);
    }

    @Override
    public void onEstadoPlayPauseCambiado(boolean estaReproduciendo) {
        actualizarIconoPlay();
    }

    @Override
    public void onPreparada(int duracion) {
        if (miniProgress != null) miniProgress.setMax(duracion);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    public static String milToTime(long mil) {
        if (mil <= 0) return "0:00";
        long seg = mil / 1000;
        return String.format(Locale.getDefault(), "%d:%02d", seg / 60, seg % 60);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        progressHandler.removeCallbacks(progressRunnable);
        if (floatingView != null && windowManager != null) {
            windowManager.removeView(floatingView);
        }
        if (reproductor != null) {
            reproductor.eliminarCallback(this);
        }
    }
}
