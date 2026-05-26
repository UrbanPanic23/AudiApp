package com.example.main;

import java.io.Serializable;

public class Cancion implements Serializable {

    private final long id;
    private final String titulo;
    private final String artista;
    private final String album;
    private final long duracionMs;
    private final String ruta;
    private final long albumId;
    private final byte[] imagenAlbum;

    public Cancion(long id, String titulo, String artista, String album,
                   long duracionMs, String ruta, long albumId, byte[] imagenAlbum) {
        this.id        = id;
        this.titulo    = titulo   != null ? titulo   : "Sin título";
        this.artista   = artista  != null ? artista  : "Artista desconocido";
        this.album     = album    != null ? album    : "Álbum desconocido";
        this.duracionMs = duracionMs;
        this.ruta      = ruta    != null ? ruta     : "";
        this.albumId   = albumId;
        this.imagenAlbum = imagenAlbum;
    }

    public long   getId()        { return id; }
    public String getTitulo()    { return titulo; }
    public String getArtista()   { return artista; }
    public String getAlbum()     { return album; }
    public long   getDuracionMs(){ return duracionMs; }
    public String getRuta()      { return ruta; }
    public long   getAlbumId()   { return albumId; }
    public byte[] getImagenAlbum() { return imagenAlbum; }

    /** Devuelve la duración formateada como "3:45" */
    public String getDuracionFormateada() {
        long seg  = duracionMs / 1000;
        long min  = seg / 60;
        long rest = seg % 60;
        return min + ":" + String.format("%02d", rest);
    }
}
