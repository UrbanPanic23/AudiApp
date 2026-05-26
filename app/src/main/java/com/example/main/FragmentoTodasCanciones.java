package com.example.main;

import android.database.Cursor;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.io.File;
import java.util.ArrayList;

public class FragmentoTodasCanciones extends Fragment {

    private RecyclerView recyclerView;
    private AdaptadorCanciones adaptador;
    private TextView tvContador, tvTitulo, tvSubtitulo;
    private ImageButton btnAtras;
    private EditText etBuscador;
    private View vistaVacia;
    private ProgressBar progressBar;
    private View vistaRaiz;
    
    private database db;
    private String modoActual = "todas"; 
    private String filtroActual = null;
    private boolean vieneDeInicio = false;

    private final Handler handlerBusqueda = new Handler(Looper.getMainLooper());
    private Runnable runnableBusqueda;

    private final TextWatcher buscadorWatcher = new TextWatcher() {
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
            handlerBusqueda.removeCallbacks(runnableBusqueda);
            runnableBusqueda = () -> realizarBusquedaSQL(s.toString());
            handlerBusqueda.postDelayed(runnableBusqueda, 200); 
        }
        @Override public void afterTextChanged(Editable s) {}
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        if (vistaRaiz != null) {
            return vistaRaiz;
        }

        vistaRaiz = inflater.inflate(R.layout.diseno_fragmento_todas_canciones, container, false);

        db = new database(getContext());
        recyclerView = vistaRaiz.findViewById(R.id.lista_canciones);
        tvContador = vistaRaiz.findViewById(R.id.texto_contador);
        tvTitulo = vistaRaiz.findViewById(R.id.tv_titulo_biblioteca);
        tvSubtitulo = vistaRaiz.findViewById(R.id.tv_subtitulo_biblioteca);
        btnAtras = vistaRaiz.findViewById(R.id.btn_atras_canciones);
        etBuscador = vistaRaiz.findViewById(R.id.campo_busqueda);
        vistaVacia = vistaRaiz.findViewById(R.id.vista_vacia);
        progressBar = vistaRaiz.findViewById(R.id.progress_bar_canciones);
        
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adaptador = new AdaptadorCanciones(new ArrayList<>());
        recyclerView.setAdapter(adaptador);

        btnAtras.setOnClickListener(v -> manejarAtras());
        etBuscador.addTextChangedListener(buscadorWatcher);

        if (getArguments() != null) {
            modoActual = getArguments().getString("modo", "todas");
            vieneDeInicio = getArguments().getBoolean("vieneDeInicio", false);
        }

        cargarDesdeCache();

        return vistaRaiz;
    }

    public void setModo(String modo, boolean desdeInicio) {
        this.modoActual = modo;
        this.filtroActual = null;
        this.vieneDeInicio = desdeInicio;
        if (isAdded() && vistaRaiz != null) {
            aplicarConfiguracionUI();
        }
    }

    private void cargarDesdeCache() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        
        new Thread(() -> {
            if (!DataManager.getInstancia().isCargado()) {
                DataManager.getInstancia().cargarCanciones(getContext());
            }
            
            ArrayList<Cancion> list = DataManager.getInstancia().getTodasLasCanciones();
            db.sincronizarBiblioteca(list);
            
            new Handler(Looper.getMainLooper()).post(() -> {
                if (isAdded()) {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    aplicarConfiguracionUI();
                }
            });
        }).start();
    }

    private void realizarBusquedaSQL(String query) {
        new Thread(() -> {
            Cursor cursor = db.buscarMusica(query, modoActual, filtroActual);
            ArrayList<Cancion> resultados = new ArrayList<>();
            
            if (cursor != null) {
                int idCol = cursor.getColumnIndex(database.COLUMN_BIB_ID);
                int tituloCol = cursor.getColumnIndex(database.COLUMN_BIB_TITULO);
                int artistaCol = cursor.getColumnIndex(database.COLUMN_BIB_ARTISTA);
                int albumCol = cursor.getColumnIndex(database.COLUMN_BIB_ALBUM);
                int duracionCol = cursor.getColumnIndex(database.COLUMN_BIB_DURACION);
                int rutaCol = cursor.getColumnIndex(database.COLUMN_BIB_RUTA);
                int albumIdCol = cursor.getColumnIndex(database.COLUMN_BIB_ALBUM_ID);

                while (cursor.moveToNext()) {
                    resultados.add(new Cancion(
                            idCol != -1 ? cursor.getLong(idCol) : 0,
                            tituloCol != -1 ? cursor.getString(tituloCol) : "Sin título",
                            artistaCol != -1 ? cursor.getString(artistaCol) : "Artista desconocido",
                            albumCol != -1 ? cursor.getString(albumCol) : "Álbum desconocido",
                            duracionCol != -1 ? cursor.getLong(duracionCol) : 0,
                            rutaCol != -1 ? cursor.getString(rutaCol) : "",
                            albumIdCol != -1 ? cursor.getLong(albumIdCol) : 0,
                            null
                    ));
                }
                cursor.close();
            }

            new Handler(Looper.getMainLooper()).post(() -> {
                if (isAdded()) renderizarLista(resultados);
            });
        }).start();
    }

    private void aplicarConfiguracionUI() {
        pausarBuscador();
        if (modoActual.equals("artistas") && filtroActual == null) {
            tvTitulo.setText("Artistas"); tvSubtitulo.setText("Explorar");
        } else if (modoActual.equals("albums") && filtroActual == null) {
            tvTitulo.setText("Álbumes"); tvSubtitulo.setText("Explorar");
        } else if (filtroActual != null) {
            tvTitulo.setText(filtroActual);
            tvSubtitulo.setText(modoActual.equals("artistas") ? "Canciones del artista" : "Canciones del álbum");
        } else {
            tvTitulo.setText("Todas las canciones"); tvSubtitulo.setText("Biblioteca");
        }
        btnAtras.setVisibility((vieneDeInicio || filtroActual != null || !modoActual.equals("todas")) ? View.VISIBLE : View.GONE);
        realizarBusquedaSQL(etBuscador.getText().toString()); 
        reanudarBuscador();
    }

    private void filtrarPorGrupo(String nombre) {
        filtroActual = nombre;
        etBuscador.setText(""); 
        aplicarConfiguracionUI();
    }

    private void renderizarLista(ArrayList<Cancion> lista) {
        if (tvContador != null) tvContador.setText(String.valueOf(lista.size()));
        if (lista.isEmpty()) {
            recyclerView.setVisibility(View.GONE);
            if (vistaVacia != null) vistaVacia.setVisibility(View.VISIBLE);
        } else {
            recyclerView.setVisibility(View.VISIBLE);
            if (vistaVacia != null) vistaVacia.setVisibility(View.GONE);
            adaptador.updateList(lista);
            if (filtroActual == null && (modoActual.equals("artistas") || modoActual.equals("albums"))) {
                adaptador.setModoGrupo(true);
                adaptador.setOnItemClickListener((c, p) -> filtrarPorGrupo(c.getTitulo()));
            } else {
                adaptador.setModoGrupo(false);
                adaptador.setOnItemClickListener(null);
            }
        }
    }

    private void manejarAtras() {
        if (filtroActual != null) {
            filtroActual = null; aplicarConfiguracionUI();
        } else if (!modoActual.equals("todas")) {
            modoActual = "todas"; aplicarConfiguracionUI();
        } else {
            if (vieneDeInicio) {
                 if (getActivity() instanceof MainActivity) {
                     ((MainActivity) getActivity()).gestionarNavegacion(R.id.destino_inicio);
                     BottomNavigationView nav = getActivity().findViewById(R.id.navegacion_inferior);
                     if (nav != null) nav.getMenu().findItem(R.id.destino_inicio).setChecked(true);
                 }
            }
        }
    }

    private void pausarBuscador() { etBuscador.removeTextChangedListener(buscadorWatcher); etBuscador.setText(""); }
    private void reanudarBuscador() { etBuscador.addTextChangedListener(buscadorWatcher); }
}
