package com.example.main;

import android.content.Context;
import java.util.ArrayList;

public class DataManager {
    private static DataManager instancia;
    private ArrayList<Cancion> todasLasCanciones = new ArrayList<>();
    private boolean cargado = false;

    private DataManager() {}

    public static synchronized DataManager getInstancia() {
        if (instancia == null) {
            instancia = new DataManager();
        }
        return instancia;
    }

    public void cargarCanciones(Context context) {
        if (!cargado) {
            list_files gestor = new list_files(context);
            todasLasCanciones = gestor.getCancionesDesdeMediaStore();
            cargado = true;
        }
    }

    public ArrayList<Cancion> getTodasLasCanciones() {
        return todasLasCanciones;
    }

    public boolean isCargado() {
        return cargado;
    }
}
