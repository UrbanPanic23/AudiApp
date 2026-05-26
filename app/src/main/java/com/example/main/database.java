package com.example.main;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;
import androidx.annotation.Nullable;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class database extends SQLiteOpenHelper {

    private static final String TAG = "AudiApp_DB";
    private static final String DATABASE_NAME = "reproductor_pro.db";
    private static final int DATABASE_VERSION = 301; // Incrementado para añadir album_id

    public static final String TABLE_LISTAS = "listas";
    public static final String COLUMN_LISTA_ID = "id_lista";
    public static final String COLUMN_LISTA_NOMBRE = "nombre";

    public static final String TABLE_CANCIONES_LISTA = "canciones_lista";
    public static final String COLUMN_CL_LISTA_ID = "id_lista";
    public static final String COLUMN_CL_CANCION_ID = "id_cancion";
    public static final String COLUMN_CL_RUTA = "ruta";

    public static final String TABLE_PERFIL = "perfil";
    public static final String COLUMN_PERFIL_ID = "id";
    public static final String COLUMN_PERFIL_NOMBRE = "nombre";
    public static final String COLUMN_PERFIL_EMAIL = "email";
    public static final String COLUMN_PERFIL_GENEROS = "generos";

    public static final String TABLE_BIBLIOTECA = "biblioteca";
    public static final String COLUMN_BIB_ID = "id";
    public static final String COLUMN_BIB_TITULO = "titulo";
    public static final String COLUMN_BIB_ARTISTA = "artista";
    public static final String COLUMN_BIB_ALBUM = "album";
    public static final String COLUMN_BIB_RUTA = "ruta";
    public static final String COLUMN_BIB_DURACION = "duracion";
    public static final String COLUMN_BIB_IMAGEN = "imagen";
    public static final String COLUMN_BIB_ALBUM_ID = "album_id";

    public database(@Nullable Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        try {
            db.execSQL("CREATE TABLE " + TABLE_LISTAS + "(" + COLUMN_LISTA_ID + " INTEGER PRIMARY KEY AUTOINCREMENT," + COLUMN_LISTA_NOMBRE + " TEXT" + ")");
            db.execSQL("CREATE TABLE " + TABLE_CANCIONES_LISTA + "(" + COLUMN_CL_LISTA_ID + " INTEGER," + COLUMN_CL_CANCION_ID + " INTEGER," + COLUMN_CL_RUTA + " TEXT," + "PRIMARY KEY (" + COLUMN_CL_LISTA_ID + ", " + COLUMN_CL_RUTA + ")," + "FOREIGN KEY(" + COLUMN_CL_LISTA_ID + ") REFERENCES " + TABLE_LISTAS + "(" + COLUMN_LISTA_ID + ") ON DELETE CASCADE" + ")");
            db.execSQL("CREATE TABLE " + TABLE_PERFIL + "(" + COLUMN_PERFIL_ID + " INTEGER PRIMARY KEY," + COLUMN_PERFIL_NOMBRE + " TEXT," + COLUMN_PERFIL_EMAIL + " TEXT," + COLUMN_PERFIL_GENEROS + " TEXT" + ")");
            db.execSQL("CREATE TABLE " + TABLE_BIBLIOTECA + "(" + COLUMN_BIB_ID + " INTEGER PRIMARY KEY AUTOINCREMENT," + COLUMN_BIB_TITULO + " TEXT," + COLUMN_BIB_ARTISTA + " TEXT," + COLUMN_BIB_ALBUM + " TEXT," + COLUMN_BIB_RUTA + " TEXT UNIQUE," + COLUMN_BIB_DURACION + " INTEGER," + COLUMN_BIB_IMAGEN + " BLOB," + COLUMN_BIB_ALBUM_ID + " INTEGER" + ")");

            ContentValues v = new ContentValues();
            v.put(COLUMN_PERFIL_ID, 1); v.put(COLUMN_PERFIL_NOMBRE, "Usuario"); v.put(COLUMN_PERFIL_EMAIL, "usuario@ejemplo.com"); v.put(COLUMN_PERFIL_GENEROS, "Rock, Pop, Jazz");
            db.insert(TABLE_PERFIL, null, v);

            v = new ContentValues(); v.put(COLUMN_LISTA_NOMBRE, "Favoritos");
            db.insert(TABLE_LISTAS, null, v);
        } catch (Exception e) {
            Log.e(TAG, "Error fatal en onCreate DB: " + e.getMessage());
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 301) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_BIBLIOTECA + " ADD COLUMN " + COLUMN_BIB_ALBUM_ID + " INTEGER DEFAULT 0");
            } catch (Exception e) {
                onUpgradeLegacy(db);
            }
        } else {
            onUpgradeLegacy(db);
        }
    }

    private void onUpgradeLegacy(SQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_BIBLIOTECA);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CANCIONES_LISTA);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_LISTAS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PERFIL);
        onCreate(db);
    }

    public synchronized void sincronizarBiblioteca(List<Cancion> lista) {
        if (lista == null) return;
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        try {
            for (Cancion c : lista) {
                if (c == null) continue;
                ContentValues v = new ContentValues();
                v.put(COLUMN_BIB_TITULO, c.getTitulo());
                v.put(COLUMN_BIB_ARTISTA, c.getArtista());
                v.put(COLUMN_BIB_ALBUM, c.getAlbum());
                v.put(COLUMN_BIB_RUTA, c.getRuta());
                v.put(COLUMN_BIB_DURACION, c.getDuracionMs());
                v.put(COLUMN_BIB_ALBUM_ID, c.getAlbumId());
                db.insertWithOnConflict(TABLE_BIBLIOTECA, null, v, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } catch (Exception e) {
            Log.e(TAG, "Fallo en sincronización: " + e.getMessage());
        } finally {
            try { db.endTransaction(); } catch (Exception ignored) {}
        }
    }

    public Cursor buscarMusica(String query, String modo, String filtro) {
        try {
            SQLiteDatabase db = this.getReadableDatabase();
            String q = (query == null) ? "" : query.trim();
            String like = "%" + q + "%";
            
            if (modo.equals("artistas") && filtro == null) {
                String sql = "SELECT MIN(" + COLUMN_BIB_ID + ") as " + COLUMN_BIB_ID + ", " +
                             COLUMN_BIB_ARTISTA + " as " + COLUMN_BIB_TITULO + ", " +
                             "COUNT(*) || ' canciones' as " + COLUMN_BIB_ARTISTA + ", " +
                             "'Artista' as " + COLUMN_BIB_ALBUM + ", " +
                             "MIN(" + COLUMN_BIB_RUTA + ") as " + COLUMN_BIB_RUTA + ", 0 as " + COLUMN_BIB_DURACION + ", " +
                             "MIN(" + COLUMN_BIB_ALBUM_ID + ") as " + COLUMN_BIB_ALBUM_ID + 
                             " FROM " + TABLE_BIBLIOTECA + " WHERE " + COLUMN_BIB_ARTISTA + " LIKE ? " +
                             " GROUP BY " + COLUMN_BIB_ARTISTA + " ORDER BY " + COLUMN_BIB_ARTISTA + " ASC";
                return db.rawQuery(sql, new String[]{like});
            } else if (modo.equals("albums") && filtro == null) {
                String sql = "SELECT MIN(" + COLUMN_BIB_ID + ") as " + COLUMN_BIB_ID + ", " +
                             COLUMN_BIB_ALBUM + " as " + COLUMN_BIB_TITULO + ", " +
                             "MAX(" + COLUMN_BIB_ARTISTA + ") as " + COLUMN_BIB_ARTISTA + ", " +
                             "'Álbum' as " + COLUMN_BIB_ALBUM + ", " +
                             "MIN(" + COLUMN_BIB_RUTA + ") as " + COLUMN_BIB_RUTA + ", 0 as " + COLUMN_BIB_DURACION + ", " +
                             "MIN(" + COLUMN_BIB_ALBUM_ID + ") as " + COLUMN_BIB_ALBUM_ID +
                             " FROM " + TABLE_BIBLIOTECA + " WHERE " + COLUMN_BIB_ALBUM + " LIKE ? OR " + COLUMN_BIB_ARTISTA + " LIKE ? " +
                             " GROUP BY " + COLUMN_BIB_ALBUM + " ORDER BY " + COLUMN_BIB_ALBUM + " ASC";
                return db.rawQuery(sql, new String[]{like, like});
            } else {
                StringBuilder sb = new StringBuilder("SELECT * FROM " + TABLE_BIBLIOTECA + " WHERE 1=1");
                List<String> args = new ArrayList<>();
                if (filtro != null) {
                    sb.append(" AND " + (modo.equals("artistas") ? COLUMN_BIB_ARTISTA : COLUMN_BIB_ALBUM) + " = ?");
                    args.add(filtro);
                }
                if (!q.isEmpty()) {
                    sb.append(" AND (" + COLUMN_BIB_TITULO + " LIKE ? OR " + COLUMN_BIB_ARTISTA + " LIKE ?)");
                    args.add(like); args.add(like);
                }
                // Agrupamos por título para no mostrar duplicados
                sb.append(" GROUP BY " + COLUMN_BIB_TITULO);
                sb.append(" ORDER BY " + COLUMN_BIB_TITULO + " ASC");
                return db.rawQuery(sb.toString(), args.toArray(new String[0]));
            }
        } catch (Exception e) {
            Log.e(TAG, "Error en búsqueda SQL: " + e.getMessage());
            return null;
        }
    }

    public void actualizarPerfil(String n, String e, String g) {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            ContentValues v = new ContentValues(); v.put(COLUMN_PERFIL_NOMBRE, n); v.put(COLUMN_PERFIL_EMAIL, e); v.put(COLUMN_PERFIL_GENEROS, g);
            db.update(TABLE_PERFIL, v, COLUMN_PERFIL_ID + " = ?", new String[]{"1"});
        } catch (Exception ex) { Log.e(TAG, "Error perfil: " + ex.getMessage()); }
    }

    public Cursor obtenerPerfil() {
        try { return getReadableDatabase().rawQuery("SELECT * FROM " + TABLE_PERFIL + " WHERE " + COLUMN_PERFIL_ID + " = 1", null); }
        catch (Exception e) { return null; }
    }

    public void verificarYLimpiarBaseDeDatos() {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            Cursor c = db.rawQuery("SELECT DISTINCT " + COLUMN_CL_RUTA + " FROM " + TABLE_CANCIONES_LISTA, null);
            if (c == null) return;
            List<String> toDel = new ArrayList<>();
            while (c.moveToNext()) {
                String r = c.getString(0);
                if (r != null && !new File(r).exists()) toDel.add(r);
            }
            c.close();
            for (String r : toDel) {
                db.delete(TABLE_CANCIONES_LISTA, COLUMN_CL_RUTA + " = ?", new String[]{r});
                db.delete(TABLE_BIBLIOTECA, COLUMN_BIB_RUTA + " = ?", new String[]{r});
            }
        } catch (Exception e) { Log.e(TAG, "Error limpieza: " + e.getMessage()); }
    }

    public boolean estaEnLista(int idL, String r) {
        try {
            Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM " + TABLE_CANCIONES_LISTA + " WHERE " + COLUMN_CL_LISTA_ID + " = ? AND " + COLUMN_CL_RUTA + " = ?", new String[]{String.valueOf(idL), r});
            boolean ex = (c != null && c.getCount() > 0);
            if (c != null) c.close();
            return ex;
        } catch (Exception e) { return false; }
    }

    public List<Long> obtenerCancionesDeLista(int idL) {
        List<Long> ids = new ArrayList<>();
        try {
            Cursor c = getReadableDatabase().rawQuery("SELECT " + COLUMN_CL_CANCION_ID + " FROM " + TABLE_CANCIONES_LISTA + " WHERE " + COLUMN_CL_LISTA_ID + " = ?", new String[]{String.valueOf(idL)});
            if (c != null) {
                while (c.moveToNext()) ids.add(c.getLong(0));
                c.close();
            }
        } catch (Exception e) { Log.e(TAG, "Error obtener canciones: " + e.getMessage()); }
        return ids;
    }

    public List<String> obtenerRutasDeLista(int idL) {
        List<String> rutas = new ArrayList<>();
        try {
            Cursor c = getReadableDatabase().rawQuery("SELECT " + COLUMN_CL_RUTA + " FROM " + TABLE_CANCIONES_LISTA + " WHERE " + COLUMN_CL_LISTA_ID + " = ?", new String[]{String.valueOf(idL)});
            if (c != null) {
                while (c.moveToNext()) rutas.add(c.getString(0));
                c.close();
            }
        } catch (Exception e) { Log.e(TAG, "Error obtener rutas: " + e.getMessage()); }
        return rutas;
    }

    public long crearLista(String n) {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            ContentValues v = new ContentValues(); v.put(COLUMN_LISTA_NOMBRE, n);
            return db.insert(TABLE_LISTAS, null, v);
        } catch (Exception e) { return -1; }
    }

    public void eliminarLista(int idL) {
        try { getWritableDatabase().delete(TABLE_LISTAS, COLUMN_LISTA_ID + " = ?", new String[]{String.valueOf(idL)}); }
        catch (Exception e) { Log.e(TAG, "Error eliminar lista: " + e.getMessage()); }
    }

    public Cursor obtenerListas() {
        try { return getReadableDatabase().rawQuery("SELECT * FROM " + TABLE_LISTAS, null); }
        catch (Exception e) { return null; }
    }

    public int getFavoritosId() {
        try {
            Cursor c = getReadableDatabase().rawQuery("SELECT " + COLUMN_LISTA_ID + " FROM " + TABLE_LISTAS + " WHERE " + COLUMN_LISTA_NOMBRE + " = 'Favoritos' LIMIT 1", null);
            int id = -1; if (c != null && c.moveToFirst()) { id = c.getInt(0); c.close(); }
            return id;
        } catch (Exception e) { return -1; }
    }

    public void eliminarCancionDeLista(int idL, String r) {
        try {
            getWritableDatabase().delete(TABLE_CANCIONES_LISTA, COLUMN_CL_LISTA_ID + " = ? AND " + COLUMN_CL_RUTA + " = ?", new String[]{String.valueOf(idL), r});
        } catch (Exception e) { Log.e(TAG, "Error eliminar cancion de lista: " + e.getMessage()); }
    }

    public void eliminarCancionDeTodasLasListas(String r) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.delete(TABLE_CANCIONES_LISTA, COLUMN_CL_RUTA + " = ?", new String[]{r});
            db.delete(TABLE_BIBLIOTECA, COLUMN_BIB_RUTA + " = ?", new String[]{r});
        } catch (Exception e) { Log.e(TAG, "Error eliminar de todas las listas: " + e.getMessage()); }
    }

    public void agregarCancionALista(int idL, long idC, String r) {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            ContentValues v = new ContentValues();
            v.put(COLUMN_CL_LISTA_ID, idL);
            v.put(COLUMN_CL_CANCION_ID, idC);
            v.put(COLUMN_CL_RUTA, r);
            db.insertWithOnConflict(TABLE_CANCIONES_LISTA, null, v, SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception e) { Log.e(TAG, "Error agregar a lista: " + e.getMessage()); }
    }
}
