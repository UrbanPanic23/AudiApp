package com.example.main;

import android.app.AlertDialog;
import android.database.Cursor;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FragmentoListas extends Fragment {

    private View contenedorListas, contenedorDetalle;
    private RecyclerView rvListas, rvCancionesDeLista;
    private FloatingActionButton fabNuevaLista;
    private ImageButton btnAtras, btnPlayAll;
    private TextView tvNombreListaDetalle;
    private ProgressBar progressBar;
    private View vistaRaiz;
    
    private database db;
    private AdaptadorListas adaptadorListas;
    private AdaptadorCanciones adaptadorCanciones;
    private ArrayList<Cancion> todasLasCanciones = new ArrayList<>();
    private ArrayList<Cancion> cancionesFiltradasActuales = new ArrayList<>();
    private int idListaAbierta = -1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        if (vistaRaiz != null) {
            // Refrescar las listas si ya tenemos la vista
            cargarListas();
            return vistaRaiz;
        }

        vistaRaiz = inflater.inflate(R.layout.diseno_fragmento_listas, container, false);
        
        db = new database(getContext());
        
        contenedorListas = vistaRaiz.findViewById(R.id.contenedor_listas);
        contenedorDetalle = vistaRaiz.findViewById(R.id.contenedor_detalle_lista);
        rvListas = vistaRaiz.findViewById(R.id.rv_listas);
        rvCancionesDeLista = vistaRaiz.findViewById(R.id.rv_canciones_de_lista);
        fabNuevaLista = vistaRaiz.findViewById(R.id.fab_nueva_lista);
        btnAtras = vistaRaiz.findViewById(R.id.btn_atras_lista);
        btnPlayAll = vistaRaiz.findViewById(R.id.btn_play_all);
        tvNombreListaDetalle = vistaRaiz.findViewById(R.id.tv_nombre_lista_detalle);
        progressBar = vistaRaiz.findViewById(R.id.progress_bar_listas);

        rvListas.setLayoutManager(new LinearLayoutManager(getContext()));
        rvCancionesDeLista.setLayoutManager(new LinearLayoutManager(getContext()));

        cargarDatosDesdeCache();

        fabNuevaLista.setOnClickListener(v -> mostrarDialogoNuevaLista());
        btnAtras.setOnClickListener(v -> mostrarVistaListas());

        btnPlayAll.setOnClickListener(v -> {
            if (!cancionesFiltradasActuales.isEmpty()) {
                ReproductorMusica.getInstancia().prepararLista(new ArrayList<>(cancionesFiltradasActuales), 0);
                Toast.makeText(getContext(), "Reproduciendo lista...", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(getContext(), "La lista está vacía", Toast.LENGTH_SHORT).show();
            }
        });

        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (contenedorDetalle.getVisibility() == View.VISIBLE) {
                    mostrarVistaListas();
                } else {
                    setEnabled(false);
                    requireActivity().onBackPressed();
                }
            }
        });

        return vistaRaiz;
    }

    private void cargarDatosDesdeCache() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        
        new Thread(() -> {
            if (!DataManager.getInstancia().isCargado()) {
                DataManager.getInstancia().cargarCanciones(getContext());
            }
            todasLasCanciones = DataManager.getInstancia().getTodasLasCanciones();
            
            new Handler(Looper.getMainLooper()).post(() -> {
                if (isAdded()) {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    cargarListas();
                }
            });
        }).start();
    }

    private void cargarListas() {
        Cursor cursor = db.obtenerListas();
        adaptadorListas = new AdaptadorListas(cursor, todasLasCanciones, new AdaptadorListas.OnItemClickListener() {
            @Override
            public void onItemClick(int idLista) {
                abrirDetalleLista(idLista);
            }

            @Override
            public void onListaEliminada() {
                cargarListas();
            }
        });
        rvListas.setAdapter(adaptadorListas);
    }

    private void abrirDetalleLista(int idLista) {
        idListaAbierta = idLista;
        Cursor c = db.getReadableDatabase().rawQuery("SELECT " + database.COLUMN_LISTA_NOMBRE + 
                " FROM " + database.TABLE_LISTAS + " WHERE " + database.COLUMN_LISTA_ID + " = ?", 
                new String[]{String.valueOf(idLista)});
        if (c != null && c.moveToFirst()) {
            tvNombreListaDetalle.setText(c.getString(0));
            c.close();
        }

        refrescarCancionesDeLista();

        contenedorListas.setVisibility(View.GONE);
        contenedorDetalle.setVisibility(View.VISIBLE);
    }

    private void refrescarCancionesDeLista() {
        List<String> rutasEnLista = db.obtenerRutasDeLista(idListaAbierta);
        cancionesFiltradasActuales.clear();
        
        for (Cancion cancion : todasLasCanciones) {
            if (rutasEnLista.contains(cancion.getRuta())) {
                cancionesFiltradasActuales.add(cancion);
            }
        }

        Collections.sort(cancionesFiltradasActuales, (c1, c2) -> {
            String s1 = c1.getTitulo().trim().toLowerCase().replaceAll("^[^a-z]+", "");
            String s2 = c2.getTitulo().trim().toLowerCase().replaceAll("^[^a-z]+", "");
            if (s1.isEmpty()) s1 = c1.getTitulo().toLowerCase();
            if (s2.isEmpty()) s2 = c2.getTitulo().toLowerCase();
            return s1.compareTo(s2);
        });

        adaptadorCanciones = new AdaptadorCanciones(cancionesFiltradasActuales);
        adaptadorCanciones.setIdListaActual(idListaAbierta, this::refrescarCancionesDeLista);
        rvCancionesDeLista.setAdapter(adaptadorCanciones);
    }

    private void mostrarVistaListas() {
        idListaAbierta = -1;
        contenedorDetalle.setVisibility(View.GONE);
        contenedorListas.setVisibility(View.VISIBLE);
        cargarListas();
    }

    private void mostrarDialogoNuevaLista() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Nueva Lista");
        final EditText input = new EditText(getContext());
        input.setHint("Nombre de la playlist");
        builder.setView(input);
        builder.setPositiveButton("Crear", (dialog, which) -> {
            String nombre = input.getText().toString().trim();
            if (!nombre.isEmpty()) {
                db.crearLista(nombre);
                cargarListas();
            }
        });
        builder.setNegativeButton("Cancelar", null);
        builder.show();
    }
}
