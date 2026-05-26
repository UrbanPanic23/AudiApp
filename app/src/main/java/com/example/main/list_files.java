package com.example.main;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Log;
import android.util.LruCache;
import android.util.Size;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;

public class list_files {
    private final Context context;
    private static final String TAG = "list_files";

    // Cache estática para carátulas de álbumes para que persista entre fragmentos
    private static LruCache<String, Bitmap> imageCache;

    static {
        final int maxMemory = (int) (Runtime.getRuntime().maxMemory() / 1024);
        final int cacheSize = maxMemory / 8; // Usar 1/8 de la memoria disponible
        imageCache = new LruCache<String, Bitmap>(cacheSize) {
            @Override
            protected int sizeOf(String key, Bitmap bitmap) {
                return bitmap.getByteCount() / 1024;
            }
        };
    }

    public list_files(Context context) {
        this.context = context;
    }

    public ArrayList<Cancion> getCancionesDesdeMediaStore() {
        ArrayList<Cancion> listaCanciones = new ArrayList<>();
        ContentResolver contentResolver = context.getContentResolver();
        Uri uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;

        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";
        String sortOrder = MediaStore.Audio.Media.TITLE + " ASC";

        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.ALBUM_ID
        };

        try (Cursor cursor = contentResolver.query(uri, projection, selection, null, sortOrder)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
                int albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
                int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                int dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA);
                int albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);

                do {
                    String path = cursor.getString(dataCol);
                    File file = new File(path);
                    if (file.exists() && file.canRead()) {
                        long albumId = cursor.getLong(albumIdCol);
                        listaCanciones.add(new Cancion(
                                cursor.getLong(idCol),
                                cursor.getString(titleCol),
                                cursor.getString(artistCol),
                                cursor.getString(albumCol),
                                cursor.getLong(durationCol),
                                path,
                                albumId,
                                null 
                        ));
                    }
                } while (cursor.moveToNext());
            }
        } catch (Exception e) {
            Log.e(TAG, "Error en MediaStore: " + e.getMessage());
        }
        return listaCanciones;
    }

    /**
     * Obtiene la carátula del álbum de forma extremadamente robusta con caché.
     */
    public static Bitmap getAlbumArt(Context context, long songId, long albumId, String path) {
        if (context == null) return null;

        String cacheKey = (albumId > 0) ? String.valueOf(albumId) : path;
        if (cacheKey == null) return null;

        Bitmap cached = imageCache.get(cacheKey);
        if (cached != null) return cached;

        Bitmap bitmap = null;
        ContentResolver res = context.getContentResolver();

        // 1. Intentar por MediaStore moderno (Android 10+) - Usando songId
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && songId > 0) {
            try {
                Uri songUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId);
                bitmap = res.loadThumbnail(songUri, new Size(250, 250), null);
            } catch (Exception ignored) {}
        }

        // 2. Intentar por Álbum ID (Fallback tradicional)
        if (bitmap == null && albumId > 0) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Uri albumUri = ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId);
                    bitmap = res.loadThumbnail(albumUri, new Size(250, 250), null);
                } else {
                    Uri sArtworkUri = Uri.parse("content://media/external/audio/albumart");
                    Uri uri = ContentUris.withAppendedId(sArtworkUri, albumId);
                    try (InputStream in = res.openInputStream(uri)) {
                        if (in != null) {
                            BitmapFactory.Options options = new BitmapFactory.Options();
                            options.inSampleSize = 2;
                            bitmap = BitmapFactory.decodeStream(in, null, options);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        // 3. Fallback: Extraer directamente de los metadatos del archivo físico (Infalible si tiene imagen)
        if (bitmap == null && path != null && !path.isEmpty()) {
            File file = new File(path);
            if (file.exists()) {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                try {
                    retriever.setDataSource(path);
                    byte[] art = retriever.getEmbeddedPicture();
                    if (art != null) {
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inSampleSize = 2; 
                        bitmap = BitmapFactory.decodeByteArray(art, 0, art.length, options);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error fallback art para: " + path);
                } finally {
                    try { retriever.release(); } catch (Exception ignored) {}
                }
            }
        }

        if (bitmap != null) {
            imageCache.put(cacheKey, bitmap);
        }

        return bitmap;
    }

    public static Bitmap getAlbumArt(Context context, long albumId, String path) {
        return getAlbumArt(context, -1, albumId, path);
    }

    public static Bitmap getAlbumArt(Context context, long albumId) {
        return getAlbumArt(context, -1, albumId, null);
    }
}
