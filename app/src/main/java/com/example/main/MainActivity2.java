package com.example.main;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;

import java.io.File;
import java.util.ArrayList;
import java.util.Locale;

import android.database.Cursor;

public class MainActivity2 extends AppCompatActivity implements ReproductorMusica.ReproductorCallback {

    private ConstraintLayout rootLayout;
    private LinearLayout roundedContainer;
    private com.google.android.material.imageview.ShapeableImageView imgCover;
    private ImageView ivLow, ivMedio;
    private TextView tvTitle, tvArtist, tvCurrent, tvDuration;
    private ImageButton btnReturn, btnOptions, btnPlay, btnSkipNext,
            btnSkipPrevious, btnPlus, btnPlaylist,
            btnRepeat, btnShuffle, btnLike;
    private SeekBar skVolume;
    private CircularSeekBar skProgress;
    private AnimatedBlobBackground blobBg;

    private boolean repeatActive = false;
    private boolean likeActive = false;

    private ReproductorMusica reproductor;
    private Handler handler = new Handler();
    private AudioManager audioManager;
    private database db;
    private int favoritosId;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.layout_player);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        reproductor = ReproductorMusica.getInstancia();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        db = new database(this);
        favoritosId = db.getFavoritosId();
        prefs = getSharedPreferences("PlayerPrefs", MODE_PRIVATE);
        
        // Cargar estado de repetición
        repeatActive = reproductor.isModoRepetir();
        
        bindViews();
        setupButtons();
        setupVolumeControl();
        
        actualizarDatosCancion(reproductor.getCancionActual());
        iniciarActualizacionProgreso();
    }

    @Override
    protected void onStart() {
        super.onStart();
        reproductor.agregarCallback(this);
        actualizarDatosCancion(reproductor.getCancionActual());
    }

    @Override
    protected void onStop() {
        super.onStop();
        reproductor.eliminarCallback(this);
    }

    private void bindViews() {
        rootLayout       = findViewById(R.id.main);
        roundedContainer = findViewById(R.id.rounded_container);
        imgCover         = findViewById(R.id.img_cover);
        ivLow            = findViewById(R.id.iv_low);
        ivMedio          = findViewById(R.id.iv_medio);
        tvTitle          = findViewById(R.id.tv_Title);
        tvArtist         = findViewById(R.id.tv_Artist);
        tvCurrent        = findViewById(R.id.tv_Current);
        tvDuration       = findViewById(R.id.tv_Duration);
        btnReturn        = findViewById(R.id.btn_return);
        btnOptions       = findViewById(R.id.btn_Options);
        btnPlay          = findViewById(R.id.btn_Play);
        btnSkipNext      = findViewById(R.id.btn_SkipNext);
        btnSkipPrevious  = findViewById(R.id.btn_SkipPrevious);
        btnPlus          = findViewById(R.id.btn_Plus);
        btnPlaylist      = findViewById(R.id.btn_Playlist);
        btnRepeat        = findViewById(R.id.btn_Repeat);
        btnShuffle       = findViewById(R.id.btn_Shuffle);
        btnLike          = findViewById(R.id.btn_Like);
        skVolume         = findViewById(R.id.sk_volume);
        skProgress       = findViewById(R.id.sk_progress);
        blobBg           = findViewById(R.id.blob_bg);
    }

    private void setupVolumeControl() {
        if (audioManager != null && skVolume != null) {
            setVolumeControlStream(AudioManager.STREAM_MUSIC);
            int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            skVolume.setMax(maxVol);
            skVolume.setProgress(curVol);
            skVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
    }

    @Override
    public void onCancionCambiada(Cancion nuevaCancion) {
        runOnUiThread(() -> actualizarDatosCancion(nuevaCancion));
    }

    @Override
    public void onEstadoPlayPauseCambiado(boolean estaReproduciendo) {
        runOnUiThread(this::actualizarBotonPlay);
    }

    @Override
    public void onPreparada(int duracion) {
        runOnUiThread(() -> {
            if (skProgress != null) {
                skProgress.setMax(duracion);
            }
            if (tvDuration != null && duracion > 0) {
                tvDuration.setText(milToTime(duracion));
            }
        });
    }

    private void actualizarDatosCancion(Cancion cancion) {
        if (cancion == null) {
            finish();
            return;
        }
        tvTitle.setText(cancion.getTitulo());
        tvArtist.setText(cancion.getArtista());
        
        int duracion = reproductor.getDuracion();
        if (duracion > 0) {
            skProgress.setMax(duracion);
            tvDuration.setText(milToTime(duracion));
        } else {
            tvDuration.setText(cancion.getDuracionFormateada());
            skProgress.setMax((int) cancion.getDuracionMs());
        }
        
        likeActive = db.estaEnLista(favoritosId, cancion.getRuta());
        repeatActive = reproductor.isModoRepetir();

        Bitmap bitmap = list_files.getAlbumArt(this, cancion.getId(), cancion.getAlbumId(), cancion.getRuta());
        
        boolean tieneImagen = bitmap != null;
        if (bitmap == null) {
            bitmap = getPlaceholderBitmap();
        }
        
        applyPaletteFromBitmap(bitmap, tieneImagen);
        actualizarBotonPlay();
    }

    private void iniciarActualizacionProgreso() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (reproductor != null && reproductor.getCancionActual() != null) {
                    int posActual = reproductor.getPosicionActual();
                    skProgress.setProgress(posActual);
                    tvCurrent.setText(milToTime(posActual));
                    
                    if (skProgress.getMax() <= 1) {
                        int dur = reproductor.getDuracion();
                        if (dur > 1) {
                            skProgress.setMax(dur);
                            tvDuration.setText(milToTime(dur));
                        }
                    }
                }
                handler.postDelayed(this, 1000);
            }
        }, 100);
    }

    public void applyPaletteFromBitmap(Bitmap bitmap, boolean tieneImagen) {
        if (bitmap == null) return;
        imgCover.setImageBitmap(bitmap);
        PaletteApplier.apply(bitmap, tieneImagen, rootLayout, roundedContainer, tvTitle, tvArtist, tvCurrent, tvDuration,
                ivLow, ivMedio, btnReturn, btnOptions, btnSkipNext, btnSkipPrevious, btnPlus, btnPlaylist,
                btnPlay, btnRepeat, repeatActive, btnShuffle, false, btnLike, likeActive, 
                skVolume, skProgress, blobBg);
        
        setLightStatusBar(!tieneImagen); 
    }

    private void setLightStatusBar(boolean light) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                if (light) {
                    controller.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                } else {
                    controller.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                }
            }
        } else {
            View decorView = getWindow().getDecorView();
            int flags = decorView.getSystemUiVisibility();
            if (light) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            decorView.setSystemUiVisibility(flags);
        }
    }

    private Bitmap getPlaceholderBitmap() {
        Drawable drawable = ResourcesCompat.getDrawable(getResources(), R.drawable.ic_music, getTheme());
        if (drawable == null) return null;
        if (drawable instanceof BitmapDrawable) return ((BitmapDrawable) drawable).getBitmap();
        
        Bitmap bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }

    private void setupButtons() {
        btnReturn.setOnClickListener(v -> finish());
        btnPlay.setOnClickListener(v -> reproductor.playPause());
        btnSkipNext.setOnClickListener(v -> reproductor.siguiente());
        btnSkipPrevious.setOnClickListener(v -> reproductor.anterior());
        skProgress.setOnProgressChangeListener((bar, progress, fromUser) -> {
            if (fromUser) {
                reproductor.seekTo(progress);
                tvCurrent.setText(milToTime(progress));
            }
        });
        
        btnRepeat.setOnClickListener(v -> { 
            repeatActive = !repeatActive; 
            reproductor.setModoRepetir(repeatActive);
            actualizarIconosBotones();
        });
        
        btnShuffle.setOnClickListener(v -> { 
            Toast.makeText(this, "No hace nada", Toast.LENGTH_SHORT).show();
        });

        btnLike.setOnClickListener(v -> { 
            Cancion actual = reproductor.getCancionActual();
            if (actual != null) {
                likeActive = !likeActive;
                if (likeActive) {
                    db.agregarCancionALista(favoritosId, actual.getId(), actual.getRuta());
                    Toast.makeText(this, "Añadido a Favoritos", Toast.LENGTH_SHORT).show();
                } else {
                    db.eliminarCancionDeLista(favoritosId, actual.getRuta());
                    Toast.makeText(this, "Eliminado de Favoritos", Toast.LENGTH_SHORT).show();
                }
                actualizarIconosBotones();
            }
        });

        btnOptions.setOnClickListener(this::mostrarMenuOpciones);
        btnPlus.setOnClickListener(v -> {
            Cancion actual = reproductor.getCancionActual();
            if (actual != null) mostrarDialogoSeleccionLista(actual);
        });
    }

    private void actualizarIconosBotones() {
        // Forzamos actualización de colores delegando a PaletteApplier con los estados actuales
        PaletteApplier.updateUI(false, rootLayout, roundedContainer, tvTitle, tvArtist, tvCurrent, tvDuration,
                ivLow, ivMedio, btnReturn, btnOptions, btnSkipNext, btnSkipPrevious, btnPlus, btnPlaylist,
                btnPlay, btnRepeat, repeatActive, btnShuffle, false, btnLike, likeActive,
                skVolume, skProgress, blobBg);
    }

    private void mostrarMenuOpciones(View v) {
        Cancion actual = reproductor.getCancionActual();
        if (actual == null) return;

        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenuInflater().inflate(R.menu.menu_player_options, popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_add_to_playlist) {
                mostrarDialogoSeleccionLista(actual);
                return true;
            } else if (id == R.id.action_delete) {
                confirmarEliminacionFisica(actual);
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void confirmarEliminacionFisica(Cancion cancion) {
        new AlertDialog.Builder(this)
                .setTitle("¿Eliminar archivo?")
                .setMessage("Esta acción borrará el archivo físico. No se puede deshacer.")
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    File file = new File(cancion.getRuta());
                    boolean borrado = false;
                    if (file.exists()) borrado = file.delete();
                    
                    if (borrado || !file.exists()) {
                        db.eliminarCancionDeTodasLasListas(cancion.getRuta());
                        reproductor.notificarCancionEliminada(cancion.getRuta());
                        Toast.makeText(this, borrado ? "Archivo eliminado" : "Registro limpiado", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Error: El sistema impidió el borrado físico.", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void mostrarDialogoSeleccionLista(Cancion cancion) {
        Cursor cursor = db.obtenerListas();
        ArrayList<String> nombresListas = new ArrayList<>();
        ArrayList<Integer> idsListas = new ArrayList<>();

        if (cursor.moveToFirst()) {
            do {
                nombresListas.add(cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_LISTA_NOMBRE)));
                idsListas.add(cursor.getInt(cursor.getColumnIndexOrThrow(database.COLUMN_LISTA_ID)));
            } while (cursor.moveToNext());
        }
        cursor.close();

        if (nombresListas.isEmpty()) {
            Toast.makeText(this, "No tienes listas creadas", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] items = nombresListas.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Seleccionar lista")
                .setItems(items, (dialog, which) -> {
                    int idLista = idsListas.get(which);
                    db.agregarCancionALista(idLista, cancion.getId(), cancion.getRuta());
                    Toast.makeText(this, "Añadida a " + items[which], Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void actualizarBotonPlay() {
        btnPlay.setImageResource(reproductor.isPlaying()
                ? android.R.drawable.ic_media_pause
                : android.R.drawable.ic_media_play);
        btnPlay.setColorFilter(PaletteApplier.resaltado);
    }

    public static String milToTime(long mil) {
        if (mil <= 0) return "0:00";
        long segundosTotales = mil / 1000;
        return String.format(Locale.getDefault(), "%d:%02d", segundosTotales / 60, segundosTotales % 60);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }
}
