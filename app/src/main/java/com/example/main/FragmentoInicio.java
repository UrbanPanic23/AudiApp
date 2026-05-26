package com.example.main;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class FragmentoInicio extends Fragment {

    private TextView tvTotalCanciones, tvTotalArtistas, tvTotalAlbums;
    private RecyclerView rvRecientes;
    private AdaptadorCanciones adaptador;
    private LinearLayout layoutCanciones, layoutArtistas, layoutAlbums;
    private View vistaRaiz;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        if (vistaRaiz != null) {
            actualizarEstadisticasUI();
            return vistaRaiz;
        }

        vistaRaiz = inflater.inflate(R.layout.diseno_fragmento_inicio, container, false);

        tvTotalCanciones = vistaRaiz.findViewById(R.id.texto_total_canciones);
        tvTotalArtistas = vistaRaiz.findViewById(R.id.texto_total_artistas);
        tvTotalAlbums = vistaRaiz.findViewById(R.id.texto_total_albums);
        rvRecientes = vistaRaiz.findViewById(R.id.lista_recientes);
        TextView btnVerTodas = vistaRaiz.findViewById(R.id.boton_ver_todas);

        layoutCanciones = vistaRaiz.findViewById(R.id.layout_stat_canciones);
        layoutArtistas = vistaRaiz.findViewById(R.id.layout_stat_artistas);
        layoutAlbums = vistaRaiz.findViewById(R.id.layout_stat_albums);

        rvRecientes.setLayoutManager(new LinearLayoutManager(getContext()));
        adaptador = new AdaptadorCanciones(new ArrayList<>());
        rvRecientes.setAdapter(adaptador);

        View.OnClickListener listener = v -> {
            MainActivity activity = (MainActivity) getActivity();
            if (activity == null) return;

            String modo = "todas";
            int id = v.getId();
            if (id == R.id.layout_stat_artistas) modo = "artistas";
            else if (id == R.id.layout_stat_albums) modo = "albums";

            // Navegar a la pestaña de todas las canciones
            activity.gestionarNavegacion(R.id.destino_todas_canciones);
            
            // Actualizar visualmente la barra de navegación inferior
            BottomNavigationView navView = activity.findViewById(R.id.navegacion_inferior);
            if (navView != null) {
                navView.getMenu().findItem(R.id.destino_todas_canciones).setChecked(true);
            }

            // Buscar el fragmento de canciones (añadido con tag "2" en MainActivity)
            Fragment fragmento = getParentFragmentManager().findFragmentByTag("2");
            if (fragmento instanceof FragmentoTodasCanciones) {
                ((FragmentoTodasCanciones) fragmento).setModo(modo, true);
            }
        };

        if (btnVerTodas != null) btnVerTodas.setOnClickListener(listener);
        if (layoutCanciones != null) layoutCanciones.setOnClickListener(listener);
        if (layoutArtistas != null) layoutArtistas.setOnClickListener(listener);
        if (layoutAlbums != null) layoutAlbums.setOnClickListener(listener);

        cargarEstadisticasAsync();

        return vistaRaiz;
    }

    private void cargarEstadisticasAsync() {
        new Thread(() -> {
            try {
                if (!DataManager.getInstancia().isCargado()) {
                    DataManager.getInstancia().cargarCanciones(getContext());
                }
                actualizarEstadisticasUI();
            } catch (Exception e) { e.printStackTrace(); }
        }).start();
    }

    private void actualizarEstadisticasUI() {
        ArrayList<Cancion> listaCanciones = DataManager.getInstancia().getTodasLasCanciones();
        if (listaCanciones.isEmpty()) return;

        Set<String> artistasUnicos = new HashSet<>();
        Set<String> albumsUnicos = new HashSet<>();
        for (Cancion c : listaCanciones) {
            artistasUnicos.add(c.getArtista());
            albumsUnicos.add(c.getAlbum());
        }

        ArrayList<Cancion> recientes = new ArrayList<>();
        int limite = Math.min(5, listaCanciones.size());
        for (int i = 0; i < limite; i++) recientes.add(listaCanciones.get(i));

        new Handler(Looper.getMainLooper()).post(() -> {
            if (isAdded()) {
                if (tvTotalCanciones != null) tvTotalCanciones.setText(String.valueOf(listaCanciones.size()));
                if (tvTotalArtistas != null) tvTotalArtistas.setText(String.valueOf(artistasUnicos.size()));
                if (tvTotalAlbums != null) tvTotalAlbums.setText(String.valueOf(albumsUnicos.size()));
                adaptador.updateList(recientes);
            }
        });
    }
}
