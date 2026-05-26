package com.example.main;

import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class FragmentoPerfil extends Fragment {

    private TextView tvNombre, tvEmail;
    private LinearLayout containerGeneros;
    private database db;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View vista = inflater.inflate(R.layout.fragment_perfil, container, false);
        
        tvNombre = vista.findViewById(R.id.tv_perfil_nombre);
        tvEmail = vista.findViewById(R.id.tv_perfil_email);
        containerGeneros = vista.findViewById(R.id.container_perfil_generos);
        
        db = new database(getContext());
        cargarDatos();
        
        return vista;
    }

    private void cargarDatos() {
        if (db == null) return;
        Cursor cursor = db.obtenerPerfil();
        if (cursor != null && cursor.moveToFirst()) {
            tvNombre.setText(cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_PERFIL_NOMBRE)));
            tvEmail.setText(cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_PERFIL_EMAIL)));
            
            String generosStr = cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_PERFIL_GENEROS));
            mostrarGenerosComoLista(generosStr);
        }
        if (cursor != null) cursor.close();
    }

    private void mostrarGenerosComoLista(String generosStr) {
        if (containerGeneros == null) return;
        containerGeneros.removeAllViews();
        
        if (generosStr == null || generosStr.trim().isEmpty()) {
            TextView tv = new TextView(getContext());
            tv.setText("Ningún género seleccionado");
            tv.setTextColor(getResources().getColor(R.color.text_secondary));
            tv.setPadding(0, 8, 0, 8);
            containerGeneros.addView(tv);
            return;
        }

        // Los géneros se guardan separados por coma, los dividimos para mostrarlos como lista
        String[] generos = generosStr.split(",");
        for (String g : generos) {
            String generoLimpio = g.trim();
            if (generoLimpio.isEmpty()) continue;
            
            TextView tv = new TextView(getContext());
            tv.setText("• " + generoLimpio);
            tv.setTextColor(getResources().getColor(R.color.text_secondary));
            tv.setTextSize(16);
            tv.setPadding(0, 8, 0, 8);
            containerGeneros.addView(tv);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        cargarDatos(); // Recargar los datos al volver de la pestaña de Ajustes
    }
}
