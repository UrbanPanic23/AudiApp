package com.example.main;

import android.app.Application;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;

public class AudiApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        
        // Accedemos a las preferencias
        SharedPreferences prefs = getSharedPreferences("Configuracion", MODE_PRIVATE);
        
        // El valor por defecto es TRUE (Modo Oscuro)
        boolean modoOscuro = prefs.getBoolean("modo_oscuro", true);
        
        if (modoOscuro) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }
    }
}
