package com.example.main;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.Locale;

public class MainActivity extends AppCompatActivity implements ReproductorMusica.ReproductorCallback {

    private DrawerLayout disenioLateral;
    private ActionBarDrawerToggle toggle;
    private static final int REQUEST_CODE_PERMISSIONS = 100;

    private View layoutFlotante;
    private ImageView imgAlbum;
    private TextView tvNombre, tvProgreso;
    private ImageButton btnPlay, btnPrev, btnNext;
    private LinearProgressIndicator miniProgress;

    private ReproductorMusica reproductor;
    private final Handler handlerProgreso = new Handler(Looper.getMainLooper());
    private database db;

    private Fragment fragmentoInicio, fragmentoCanciones, fragmentoListas, fragmentoPerfil, fragmentoAjustes;
    private Fragment fragmentoActivo;
    private final FragmentManager fm = getSupportFragmentManager();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        aplicarPreferenciasTema();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        reproductor = ReproductorMusica.getInstancia();
        reproductor.setContext(this);
        db = new database(this);

        new Thread(() -> {
            db.verificarYLimpiarBaseDeDatos();
            DataManager.getInstancia().cargarCanciones(this);
        }).start();

        Toolbar barraSuperior = findViewById(R.id.barra_superior);
        setSupportActionBar(barraSuperior);

        disenioLateral = findViewById(R.id.contenedor_principal);
        NavigationView vistaNavegacionLateral = findViewById(R.id.vista_navegacion_lateral);
        BottomNavigationView navegacionInferior = findViewById(R.id.navegacion_inferior);

        toggle = new ActionBarDrawerToggle(
                this, disenioLateral, barraSuperior,
                R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        disenioLateral.addDrawerListener(toggle);
        toggle.syncState();

        if (savedInstanceState == null) {
            fragmentoInicio = new FragmentoInicio();
            fragmentoCanciones = new FragmentoTodasCanciones();
            fragmentoListas = new FragmentoListas();
            fragmentoPerfil = new FragmentoPerfil();
            fragmentoAjustes = new FragmentoAjustes();

            fragmentoActivo = fragmentoInicio;

            fm.beginTransaction().add(R.id.contenedor_fragmentos, fragmentoAjustes, "5").hide(fragmentoAjustes).commit();
            fm.beginTransaction().add(R.id.contenedor_fragmentos, fragmentoPerfil, "4").hide(fragmentoPerfil).commit();
            fm.beginTransaction().add(R.id.contenedor_fragmentos, fragmentoListas, "3").hide(fragmentoListas).commit();
            fm.beginTransaction().add(R.id.contenedor_fragmentos, fragmentoCanciones, "2").hide(fragmentoCanciones).commit();
            fm.beginTransaction().add(R.id.contenedor_fragmentos, fragmentoInicio, "1").commit();
        } else {
            fragmentoInicio = fm.findFragmentByTag("1");
            fragmentoCanciones = fm.findFragmentByTag("2");
            fragmentoListas = fm.findFragmentByTag("3");
            fragmentoPerfil = fm.findFragmentByTag("4");
            fragmentoAjustes = fm.findFragmentByTag("5");

            String activeTag = savedInstanceState.getString("active_fragment_tag", "1");
            fragmentoActivo = fm.findFragmentByTag(activeTag);
            if (fragmentoActivo == null) fragmentoActivo = fragmentoInicio;
        }

        navegacionInferior.setOnItemSelectedListener(item -> gestionarNavegacion(item.getItemId()));

        vistaNavegacionLateral.setNavigationItemSelectedListener(item -> {
            boolean manejado = gestionarNavegacion(item.getItemId());
            if (manejado) {
                disenioLateral.closeDrawer(GravityCompat.START);
                if (navegacionInferior.getMenu().findItem(item.getItemId()) != null) {
                    navegacionInferior.getMenu().findItem(item.getItemId()).setChecked(true);
                }
            }
            return manejado;
        });

        configurarReproductorFlotante();
        verificarPermisos();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (fragmentoActivo != null) {
            outState.putString("active_fragment_tag", fragmentoActivo.getTag());
        }
    }

    public boolean gestionarNavegacion(int id) {
        Fragment target = null;
        if (id == R.id.destino_inicio) target = fragmentoInicio;
        else if (id == R.id.destino_todas_canciones) target = fragmentoCanciones;
        else if (id == R.id.destino_listas) target = fragmentoListas;
        else if (id == R.id.destino_perfil) target = fragmentoPerfil;
        else if (id == R.id.destino_ajustes) target = fragmentoAjustes;

        if (target != null) {
            if (target != fragmentoActivo) {
                fm.beginTransaction().hide(fragmentoActivo).show(target).commit();
                fragmentoActivo = target;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (toggle.onOptionsItemSelected(item)) {
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void aplicarPreferenciasTema() {
        SharedPreferences prefs = getSharedPreferences("Configuracion", MODE_PRIVATE);
        boolean modoOscuro = prefs.getBoolean("modo_oscuro", true);
        AppCompatDelegate.setDefaultNightMode(modoOscuro ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    private void configurarReproductorFlotante() {
        layoutFlotante = findViewById(R.id.reproductor_flotante);
        imgAlbum = layoutFlotante.findViewById(R.id.imagen_album);
        tvNombre = layoutFlotante.findViewById(R.id.nombre_cancion);
        tvProgreso = layoutFlotante.findViewById(R.id.progress);
        btnPlay = layoutFlotante.findViewById(R.id.playBtn);
        btnPrev = layoutFlotante.findViewById(R.id.prevBtn);
        btnNext = layoutFlotante.findViewById(R.id.nextBtn);
        miniProgress = layoutFlotante.findViewById(R.id.mini_progress);

        btnPlay.setOnClickListener(v -> reproductor.playPause());
        btnPrev.setOnClickListener(v -> reproductor.anterior());
        btnNext.setOnClickListener(v -> reproductor.siguiente());

        layoutFlotante.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, MainActivity2.class);
            startActivity(intent);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        reproductor.agregarCallback(this);
        actualizarUI(reproductor.getCancionActual());
        iniciarSeguimientoProgreso();
    }

    @Override
    protected void onStop() {
        super.onStop();
        reproductor.eliminarCallback(this);
        handlerProgreso.removeCallbacks(runnableProgreso);
    }

    private void actualizarUI(Cancion cancion) {
        if (cancion != null) {
            layoutFlotante.setVisibility(View.VISIBLE);
            tvNombre.setText(cancion.getTitulo());
            
            Bitmap bitmap = list_files.getAlbumArt(this, cancion.getId(), cancion.getAlbumId(), cancion.getRuta());
            if (bitmap != null) {
                imgAlbum.setImageBitmap(bitmap);
            } else {
                imgAlbum.setImageResource(R.drawable.ic_music);
            }
            actualizarIconoPlay();
            
            if (miniProgress != null) {
                int dur = reproductor.getDuracion();
                miniProgress.setMax(dur > 0 ? dur : (int)cancion.getDuracionMs());
            }
        } else {
            layoutFlotante.setVisibility(View.GONE);
        }
    }

    private void actualizarIconoPlay() {
        btnPlay.setImageResource(reproductor.isPlaying()
                ? android.R.drawable.ic_media_pause
                : android.R.drawable.ic_media_play);
    }

    private final Runnable runnableProgreso = new Runnable() {
        @Override
        public void run() {
            int pos = reproductor.getPosicionActual();
            tvProgreso.setText(milToTime(pos));
            if (miniProgress != null) {
                miniProgress.setProgress(pos);
            }
            handlerProgreso.postDelayed(this, 1000);
        }
    };

    private void iniciarSeguimientoProgreso() {
        handlerProgreso.post(runnableProgreso);
    }

    @Override
    public void onCancionCambiada(Cancion nuevaCancion) {
        runOnUiThread(() -> actualizarUI(nuevaCancion));
    }

    @Override
    public void onEstadoPlayPauseCambiado(boolean estaReproduciendo) {
        runOnUiThread(this::actualizarIconoPlay);
    }

    @Override
    public void onPreparada(int duracion) {
        runOnUiThread(() -> {
            if (miniProgress != null) miniProgress.setMax(duracion);
        });
    }

    public static String milToTime(long mil) {
        if (mil <= 0) return "0:00";
        long seg = mil / 1000;
        return String.format(Locale.getDefault(), "%d:%02d", seg / 60, seg % 60);
    }

    private void verificarPermisos() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            String[] permisos = {Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS};
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, permisos, REQUEST_CODE_PERMISSIONS);
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQUEST_CODE_PERMISSIONS);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CODE_PERMISSIONS && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            new Thread(() -> DataManager.getInstancia().cargarCanciones(this)).start();
        }
    }

    @Override
    public void onBackPressed() {
        if (disenioLateral.isDrawerOpen(GravityCompat.START)) {
            disenioLateral.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}
