package com.example.main;

import android.app.AlertDialog;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class AdaptadorListas extends RecyclerView.Adapter<AdaptadorListas.ViewHolderLista> {

    private Cursor cursor;
    private OnItemClickListener listener;
    private ArrayList<Cancion> todasLasCanciones;
    private database db;

    public interface OnItemClickListener {
        void onItemClick(int idLista);
        void onListaEliminada();
    }

    public AdaptadorListas(Cursor cursor, ArrayList<Cancion> todasLasCanciones, OnItemClickListener listener) {
        this.cursor = cursor;
        this.todasLasCanciones = todasLasCanciones;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolderLista onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_lista, parent, false);
        db = new database(parent.getContext());
        return new ViewHolderLista(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolderLista holder, int position) {
        if (cursor.moveToPosition(position)) {
            int id = cursor.getInt(cursor.getColumnIndexOrThrow(database.COLUMN_LISTA_ID));
            String nombre = cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_LISTA_NOMBRE));
            
            holder.tvNombre.setText(nombre);
            
            List<String> rutasEnLista = db.obtenerRutasDeLista(id);
            int cantidad = rutasEnLista.size();
            String textoCantidad = cantidad + (cantidad == 1 ? " canción" : " canciones");
            holder.tvCantidad.setText(textoCantidad);

            // Cargar imagen aleatoria de la lista
            if (cantidad > 0) {
                String rutaAleatoria = rutasEnLista.get(new Random().nextInt(cantidad));
                long albumId = -1;
                for (Cancion c : todasLasCanciones) {
                    if (c.getRuta().equals(rutaAleatoria)) {
                        albumId = c.getAlbumId();
                        break;
                    }
                }

                if (albumId != -1) {
                    Bitmap bitmap = list_files.getAlbumArt(holder.itemView.getContext(), albumId);
                    if (bitmap != null) {
                        holder.imgLista.setImageBitmap(bitmap);
                    } else {
                        holder.imgLista.setImageResource(R.drawable.ic_music);
                    }
                } else {
                    holder.imgLista.setImageResource(R.drawable.ic_music);
                }
            } else {
                holder.imgLista.setImageResource(R.drawable.ic_music);
            }

            holder.itemView.setOnClickListener(v -> listener.onItemClick(id));
            
            // Permitir eliminar lista con click largo
            holder.itemView.setOnLongClickListener(v -> {
                if (nombre.equals("Favoritos")) {
                    Toast.makeText(v.getContext(), "La lista de Favoritos no se puede borrar", Toast.LENGTH_SHORT).show();
                    return true;
                }
                
                new AlertDialog.Builder(v.getContext())
                        .setTitle("Eliminar Lista")
                        .setMessage("¿Estás seguro de que quieres eliminar '" + nombre + "'?")
                        .setPositiveButton("Eliminar", (dialog, which) -> {
                            db.eliminarLista(id);
                            listener.onListaEliminada();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
                return true;
            });
        }
    }

    @Override
    public int getItemCount() {
        return cursor != null ? cursor.getCount() : 0;
    }

    public static class ViewHolderLista extends RecyclerView.ViewHolder {
        ImageView imgLista;
        TextView tvNombre, tvCantidad;

        public ViewHolderLista(@NonNull View itemView) {
            super(itemView);
            imgLista = itemView.findViewById(R.id.img_lista);
            tvNombre = itemView.findViewById(R.id.tv_nombre_lista);
            tvCantidad = itemView.findViewById(R.id.tv_cantidad_canciones);
        }
    }
}
