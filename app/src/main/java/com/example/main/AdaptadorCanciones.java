package com.example.main;

import android.app.AlertDialog;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdaptadorCanciones extends RecyclerView.Adapter<AdaptadorCanciones.ViewHolderCancion> {

    protected ArrayList<Cancion> listaCanciones;
    private database db;
    private int idListaActual = -1; 
    private OnCancionEliminadaListener eliminarListener;
    private OnItemClickListener itemClickListener;
    private boolean modoGrupo = false; 

    // Pool de hilos para cargar imágenes sin bloquear la UI
    private final ExecutorService imageExecutor = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface OnCancionEliminadaListener {
        void onEliminada();
    }

    public interface OnItemClickListener {
        void onItemClick(Cancion cancion, int position);
    }

    public AdaptadorCanciones(ArrayList<Cancion> listaCanciones) {
        this.listaCanciones = new ArrayList<>(listaCanciones);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.itemClickListener = listener;
    }

    public void setModoGrupo(boolean modoGrupo) {
        this.modoGrupo = modoGrupo;
        notifyDataSetChanged();
    }

    public void updateList(ArrayList<Cancion> newList) {
        this.listaCanciones = new ArrayList<>(newList);
        notifyDataSetChanged();
    }

    public void setIdListaActual(int id, OnCancionEliminadaListener listener) {
        this.idListaActual = id;
        this.eliminarListener = listener;
    }

    @NonNull
    @Override
    public ViewHolderCancion onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vista = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_cancion, parent, false);
        db = new database(parent.getContext());
        return new ViewHolderCancion(vista);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolderCancion holder, int position) {
        Cancion cancion = listaCanciones.get(position);
        Context context = holder.itemView.getContext();
        
        holder.numero.setText(String.format(Locale.getDefault(), "%02d", position + 1));
        holder.titulo.setText(cancion.getTitulo());
        holder.artista.setText(cancion.getArtista());
        
        if (modoGrupo) {
            holder.duracion.setVisibility(View.GONE);
            holder.botonOpciones.setVisibility(View.GONE);
        } else {
            holder.duracion.setVisibility(View.VISIBLE);
            holder.botonOpciones.setVisibility(View.VISIBLE);
            holder.duracion.setText(cancion.getDuracionFormateada());
        }

        // CARGA ASÍNCRONA DE IMÁGENES: No bloquea el scroll de la lista
        holder.imagenAlbum.setImageResource(R.drawable.ic_music); // Placeholder inicial
        long albumId = cancion.getAlbumId();
        String ruta = cancion.getRuta();
        long songId = cancion.getId();

        imageExecutor.execute(() -> {
            Bitmap bitmap = list_files.getAlbumArt(context, songId, albumId, ruta);
            if (bitmap != null) {
                mainHandler.post(() -> {
                    // Verificar que el holder todavía tenga la misma canción asignada (debido al reciclaje de vistas)
                    if (holder.getAdapterPosition() == position) {
                        holder.imagenAlbum.setImageBitmap(bitmap);
                    }
                });
            }
        });

        holder.itemView.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            
            if (itemClickListener != null) {
                itemClickListener.onItemClick(listaCanciones.get(pos), pos);
            } else if (!modoGrupo) {
                ReproductorMusica.getInstancia().prepararLista(new ArrayList<>(listaCanciones), pos);
            }
        });

        holder.botonOpciones.setOnClickListener(v -> mostrarMenuOpciones(v, cancion, holder.getAdapterPosition()));
    }

    private void mostrarMenuOpciones(View v, Cancion cancion, int position) {
        ArrayList<OptionItem> opciones = new ArrayList<>();
        opciones.add(new OptionItem("Añadir a lista de reproducción", android.R.drawable.ic_input_add, Color.BLACK));
        
        if (idListaActual != -1) {
            opciones.add(new OptionItem("Quitar de esta lista", android.R.drawable.ic_menu_close_clear_cancel, Color.BLACK));
        }
        
        opciones.add(new OptionItem("Eliminar permanentemente", android.R.drawable.ic_menu_close_clear_cancel, Color.RED));

        OptionAdapter adapter = new OptionAdapter(v.getContext(), opciones);

        new AlertDialog.Builder(v.getContext())
                .setTitle(cancion.getTitulo())
                .setAdapter(adapter, (dialog, which) -> {
                    OptionItem seleccion = opciones.get(which);
                    if (seleccion.text.equals("Añadir a lista de reproducción")) {
                        mostrarDialogoSeleccionLista(v, cancion);
                    } else if (seleccion.text.equals("Quitar de esta lista")) {
                        db.eliminarCancionDeLista(idListaActual, cancion.getRuta());
                        if (eliminarListener != null) eliminarListener.onEliminada();
                        Toast.makeText(v.getContext(), "Eliminada de la lista", Toast.LENGTH_SHORT).show();
                    } else if (seleccion.text.equals("Eliminar permanentemente")) {
                        confirmarEliminacionFisica(v, cancion, position);
                    }
                }).show();
    }

    private void confirmarEliminacionFisica(View v, Cancion cancion, int position) {
        new AlertDialog.Builder(v.getContext())
                .setTitle("¿Eliminar archivo?")
                .setMessage("Esta acción borrará el archivo real del almacenamiento. No se puede deshacer.")
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    File file = new File(cancion.getRuta());
                    boolean borradoFisico = false;
                    
                    if (file.exists()) {
                        borradoFisico = file.delete();
                    }

                    if (borradoFisico || !file.exists()) {
                        db.eliminarCancionDeTodasLasListas(cancion.getRuta());
                        ReproductorMusica.getInstancia().notificarCancionEliminada(cancion.getRuta());
                        
                        if (position < listaCanciones.size()) {
                            listaCanciones.remove(position);
                            notifyItemRemoved(position);
                            notifyItemRangeChanged(position, listaCanciones.size());
                        }
                        
                        Toast.makeText(v.getContext(), borradoFisico ? "Archivo eliminado" : "Registro limpiado", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(v.getContext(), "Error: El sistema impidió el borrado archivo físico.", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void mostrarDialogoSeleccionLista(View v, Cancion cancion) {
        Cursor cursor = db.obtenerListas();
        ArrayList<String> nombresListas = new ArrayList<>();
        ArrayList<Integer> idsListas = new ArrayList<>();

        if (cursor.moveToFirst()) {
            do {
                nombresListas.add(cursor.getString(cursor.getColumnIndexOrThrow(database.COLUMN_LISTA_NOMBRE)));
                idsListas.add(cursor.getInt(cursor.getColumnIndexOrThrow(database.COLUMN_LISTA_ID)));
            } while (cursor.moveToNext());
        }
        cursor.close();

        if (nombresListas.isEmpty()) {
            Toast.makeText(v.getContext(), "No tienes listas creadas", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] items = nombresListas.toArray(new String[0]);
        new AlertDialog.Builder(v.getContext())
                .setTitle("Seleccionar lista")
                .setItems(items, (dialog, which) -> {
                    int idLista = idsListas.get(which);
                    db.agregarCancionALista(idLista, cancion.getId(), cancion.getRuta());
                    Toast.makeText(v.getContext(), "Añadida a " + items[which], Toast.LENGTH_SHORT).show();
                }).show();
    }

    @Override
    public int getItemCount() {
        return listaCanciones.size();
    }

    public static class ViewHolderCancion extends RecyclerView.ViewHolder {
        TextView numero, titulo, artista, duracion;
        ImageView imagenAlbum;
        ImageButton botonOpciones;

        public ViewHolderCancion(@NonNull View itemView) {
            super(itemView);
            numero = itemView.findViewById(R.id.numero_cancion);
            titulo = itemView.findViewById(R.id.nombre_cancion);
            artista = itemView.findViewById(R.id.nombre_artista);
            duracion = itemView.findViewById(R.id.progress);
            imagenAlbum = itemView.findViewById(R.id.imagen_album);
            botonOpciones = itemView.findViewById(R.id.boton_opciones);
        }
    }

    private static class OptionItem {
        String text;
        int iconRes;
        int textColor;

        OptionItem(String text, int iconRes, int textColor) {
            this.text = text;
            this.iconRes = iconRes;
            this.textColor = textColor;
        }
    }

    private static class OptionAdapter extends ArrayAdapter<OptionItem> {
        OptionAdapter(Context context, ArrayList<OptionItem> items) {
            super(context, 0, items);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(getContext()).inflate(android.R.layout.activity_list_item, parent, false);
            }
            
            OptionItem item = getItem(position);
            ImageView icon = convertView.findViewById(android.R.id.icon);
            TextView text = convertView.findViewById(android.R.id.text1);

            if (item != null) {
                text.setText(item.text);
                text.setTextColor(item.textColor);
                icon.setImageResource(item.iconRes);
                if (item.textColor == Color.RED) {
                    icon.setColorFilter(Color.RED);
                } else {
                    icon.clearColorFilter();
                }
            }
            return convertView;
        }
    }
}
