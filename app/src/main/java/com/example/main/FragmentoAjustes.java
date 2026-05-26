package com.example.main;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FragmentoAjustes extends Fragment {

    private TextInputEditText etNombre, etEmail, etGeneros;
    private Button btnGuardar;
    private SwitchMaterial switchTema;
    private database db;
    private SharedPreferences prefs;

    private final String[] generosDisponibles = {"Rock", "Pop", "Jazz", "Metal", "Classical", "Hip Hop", "Electronic", "Reggaeton", "Blues", "Country"};
    private boolean[] generosSeleccionados;
    private List<Integer> mUserItems = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View vista = inflater.inflate(R.layout.fragment_ajustes, container, false);

        etNombre = vista.findViewById(R.id.et_ajustes_nombre);
        etEmail = vista.findViewById(R.id.et_ajustes_email);
        etGeneros = vista.findViewById(R.id.et_ajustes_generos);
        btnGuardar = vista.findViewById(R.id.btn_guardar_perfil);
        switchTema = vista.findViewById(R.id.switch_tema_oscuro);

        db = new database(getContext());
        prefs = requireActivity().getSharedPreferences("Configuracion", Context.MODE_PRIVATE);

        generosSeleccionados = new boolean[generosDisponibles.length];

        cargarDatosPerfil();
        configurarTema();

        etGeneros.setOnClickListener(v -> mostrarDialogoGeneros());
        btnGuardar.setOnClickListener(v -> guardarDatosPerfil());

        return vista;
    }

    private void cargarDatosPerfil() {
        Cursor cursor = db.obtenerPerfil();
        if (cursor.moveToFirst()) {
            etNombre.setText(cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_PERFIL_NOMBRE)));
            etEmail.setText(cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_PERFIL_EMAIL)));
            String generosGuardados = cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_PERFIL_GENEROS));
            etGeneros.setText(generosGuardados);
            
            // Sincronizar el array de booleanos con los datos cargados
            if (generosGuardados != null && !generosGuardados.isEmpty()) {
                List<String> list = Arrays.asList(generosGuardados.split(", "));
                for (int i = 0; i < generosDisponibles.length; i++) {
                    if (list.contains(generosDisponibles[i])) {
                        generosSeleccionados[i] = true;
                        mUserItems.add(i);
                    }
                }
            }
        }
        cursor.close();
    }

    private void mostrarDialogoGeneros() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Seleccionar Géneros");
        builder.setMultiChoiceItems(generosDisponibles, generosSeleccionados, (dialogInterface, i, isChecked) -> {
            if (isChecked) {
                if (!mUserItems.contains(i)) {
                    mUserItems.add(i);
                }
            } else {
                mUserItems.remove(Integer.valueOf(i));
            }
        });

        builder.setCancelable(false);
        builder.setPositiveButton("OK", (dialogInterface, which) -> {
            StringBuilder item = new StringBuilder();
            for (int i = 0; i < mUserItems.size(); i++) {
                item.append(generosDisponibles[mUserItems.get(i)]);
                if (i != mUserItems.size() - 1) {
                    item.append(", ");
                }
            }
            etGeneros.setText(item.toString());
        });

        builder.setNegativeButton("Cancelar", (dialogInterface, i) -> dialogInterface.dismiss());

        builder.setNeutralButton("Limpiar todo", (dialogInterface, which) -> {
            for (int i = 0; i < generosSeleccionados.length; i++) {
                generosSeleccionados[i] = false;
            }
            mUserItems.clear();
            etGeneros.setText("");
        });

        builder.show();
    }

    private void guardarDatosPerfil() {
        String nombre = etNombre.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String generos = etGeneros.getText().toString().trim();

        if (nombre.isEmpty() || email.isEmpty()) {
            Toast.makeText(getContext(), "Por favor, completa los campos obligatorios", Toast.LENGTH_SHORT).show();
            return;
        }

        db.actualizarPerfil(nombre, email, generos);
        Toast.makeText(getContext(), "Perfil actualizado correctamente", Toast.LENGTH_SHORT).show();
    }

    private void configurarTema() {
        boolean modoOscuro = prefs.getBoolean("modo_oscuro", true);
        switchTema.setChecked(modoOscuro);

        switchTema.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("modo_oscuro", isChecked).apply();
            
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            }
        });
    }
}
