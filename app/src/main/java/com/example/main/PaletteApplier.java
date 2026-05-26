package com.example.main;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.graphics.ColorUtils;
import androidx.palette.graphics.Palette;

public class PaletteApplier {

    public static int fondoCover = Color.BLACK;
    public static int blobColor = Color.DKGRAY;
    public static int solidoUI = Color.WHITE;
    public static int resaltado = Color.CYAN;

    private static Bitmap currentToken;

    public static void apply(
            Bitmap bitmap,
            boolean tieneImagen,
            ConstraintLayout rootLayout,
            LinearLayout roundedContainer,
            TextView tvTitle, TextView tvArtist,
            TextView tvCurrent, TextView tvDuration,
            ImageView ivLow, ImageView ivMedio,
            ImageButton btnReturn, ImageButton btnOptions,
            ImageButton btnSkipNext, ImageButton btnSkipPrevious,
            ImageButton btnPlus, ImageButton btnPlaylist,
            ImageButton btnPlay,
            ImageButton btnRepeat, boolean repeatActive,
            ImageButton btnShuffle, boolean shuffleActive,
            ImageButton btnLike, boolean likeActive,
            SeekBar skVolume,
            CircularSeekBar skProgress,
            AnimatedBlobBackground blobBg
    ) {
        currentToken = bitmap;

        if (!tieneImagen) {
            fondoCover = Color.WHITE;
            blobColor = Color.parseColor("#F2F2F2");
            solidoUI = Color.BLACK;
            resaltado = Color.parseColor("#00BCD4"); 
            
            updateUI(true, rootLayout, roundedContainer, tvTitle, tvArtist, tvCurrent, tvDuration,
                    ivLow, ivMedio, btnReturn, btnOptions, btnSkipNext, btnSkipPrevious, btnPlus, btnPlaylist,
                    btnPlay, btnRepeat, repeatActive, btnShuffle, shuffleActive, btnLike, likeActive,
                    skVolume, skProgress, blobBg);
            return;
        }

        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, 150, 150, false);

        new Thread(() -> {
            Palette palette = Palette.from(scaled).maximumColorCount(16).generate();
            int rawFondo = extraerFondo(scaled);
            
            if (currentToken != bitmap) return;

            float[] hsvF = new float[3];
            Color.colorToHSV(rawFondo, hsvF);
            if (hsvF[2] > 0.88f) hsvF[2] = 0.88f; 
            
            int tempFondo = Color.HSVToColor(hsvF);
            int tempBlob  = extraerBlobSecundario(palette, tempFondo);
            int tempSolido = extraerSolido(tempFondo);
            int tempResaltado = extraerResaltado(palette, tempFondo, tempBlob);

            new Handler(Looper.getMainLooper()).post(() -> {
                if (currentToken != bitmap) return;
                
                fondoCover = tempFondo;
                blobColor = tempBlob;
                solidoUI = tempSolido;
                resaltado = tempResaltado;

                updateUI(false, rootLayout, roundedContainer, tvTitle, tvArtist, tvCurrent, tvDuration,
                        ivLow, ivMedio, btnReturn, btnOptions, btnSkipNext, btnSkipPrevious, btnPlus, btnPlaylist,
                        btnPlay, btnRepeat, repeatActive, btnShuffle, shuffleActive, btnLike, likeActive,
                        skVolume, skProgress, blobBg);
            });
        }).start();
    }

    public static void updateUI(
            boolean forceLight,
            ConstraintLayout rootLayout,
            LinearLayout roundedContainer,
            TextView tvTitle, TextView tvArtist,
            TextView tvCurrent, TextView tvDuration,
            ImageView ivLow, ImageView ivMedio,
            ImageButton btnReturn, ImageButton btnOptions,
            ImageButton btnSkipNext, ImageButton btnSkipPrevious,
            ImageButton btnPlus, ImageButton btnPlaylist,
            ImageButton btnPlay,
            ImageButton btnRepeat, boolean repeatActive,
            ImageButton btnShuffle, boolean shuffleActive,
            ImageButton btnLike, boolean likeActive,
            SeekBar skVolume,
            CircularSeekBar skProgress,
            AnimatedBlobBackground blobBg
    ) {
        if (rootLayout == null) return;

        boolean isLightBg = forceLight || ColorUtils.calculateLuminance(fondoCover) > 0.40;
        int finalTextColor = isLightBg ? Color.BLACK : Color.WHITE;

        TextView[] labels = {tvTitle, tvArtist, tvCurrent, tvDuration};
        for (TextView tv : labels) {
            if (tv != null) {
                tv.setTextColor(finalTextColor);
                if (isLightBg) {
                    tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT);
                } else {
                    tv.setShadowLayer(12f, 0f, 4f, Color.argb(180, 0, 0, 0));
                }
            }
        }

        ImageButton[] buttons = {btnReturn, btnOptions, btnSkipNext, btnSkipPrevious, btnPlus, btnPlaylist};
        for (ImageButton btn : buttons) {
            if (btn != null) btn.setColorFilter(finalTextColor);
        }
        if (ivLow != null) ivLow.setColorFilter(finalTextColor);
        if (ivMedio != null) ivMedio.setColorFilter(finalTextColor);

        // REPETIR: Blanco por defecto, Resaltado si está activo
        if (btnRepeat != null) {
            btnRepeat.setColorFilter(repeatActive ? resaltado : Color.WHITE);
        }

        // COMPARTIR (Shuffle ID): Siempre Blanco
        if (btnShuffle != null) {
            btnShuffle.setColorFilter(Color.WHITE);
        }

        // FAVORITOS: Blanco por defecto, Rojo si está activo
        if (btnLike != null) {
            btnLike.setColorFilter(likeActive ? Color.RED : Color.WHITE);
        }

        if (btnPlay != null) btnPlay.setColorFilter(resaltado);
        if (skVolume != null) {
            skVolume.getProgressDrawable().setColorFilter(resaltado, android.graphics.PorterDuff.Mode.SRC_IN);
            if (skVolume.getThumb() != null) skVolume.getThumb().setColorFilter(resaltado, android.graphics.PorterDuff.Mode.SRC_IN);
        }
        if (skProgress != null) skProgress.setColor(resaltado);

        if (roundedContainer != null) {
            float[] hsv = new float[3];
            Color.colorToHSV(fondoCover, hsv);
            hsv[2] = isLightBg ? Math.max(0f, hsv[2] - 0.08f) : Math.min(1f, hsv[2] + 0.12f);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(48f);
            gd.setColor(Color.HSVToColor(isLightBg ? 50 : 180, hsv));
            roundedContainer.setBackground(gd);
        }

        if (blobBg != null) blobBg.setColors(fondoCover, blobColor);
    }

    private static int extraerFondo(Bitmap scaled) {
        int w = scaled.getWidth(), h = scaled.getHeight();
        int[] pixels = new int[w * h];
        scaled.getPixels(pixels, 0, w, 0, 0, w, h);
        int[] freq = new int[4096];
        long[] sumR = new long[4096], sumG = new long[4096], sumB = new long[4096];
        for (int px : pixels) {
            if (Color.alpha(px) < 180) continue;
            int r = Color.red(px), g = Color.green(px), b = Color.blue(px);
            int idx = (r >> 4) * 256 + (g >> 4) * 16 + (b >> 4);
            freq[idx]++; sumR[idx] += r; sumG[idx] += g; sumB[idx] += b;
        }
        int maxIdx = 0;
        for (int i = 1; i < freq.length; i++) if (freq[i] > freq[maxIdx]) maxIdx = i;
        if (freq[maxIdx] == 0) return Color.WHITE;
        return Color.rgb((int)(sumR[maxIdx]/freq[maxIdx]), (int)(sumG[maxIdx]/freq[maxIdx]), (int)(sumB[maxIdx]/freq[maxIdx]));
    }

    private static int extraerBlobSecundario(Palette palette, int fondo) {
        Palette.Swatch s = palette.getVibrantSwatch();
        if (s == null) s = palette.getMutedSwatch();
        if (s != null) return s.getRgb();
        float[] hsv = new float[3]; Color.colorToHSV(fondo, hsv); hsv[0] = (hsv[0] + 180f) % 360f; return Color.HSVToColor(hsv);
    }

    private static int extraerSolido(int fondo) {
        return ColorUtils.calculateLuminance(fondo) > 0.40 ? Color.BLACK : Color.WHITE;
    }

    private static int extraerResaltado(Palette palette, int fondo, int blob) {
        Palette.Swatch s = palette.getLightVibrantSwatch();
        if (s == null) s = palette.getVibrantSwatch();
        if (s != null) {
            float[] hsv = new float[3]; Color.colorToHSV(s.getRgb(), hsv);
            if (ColorUtils.calculateLuminance(fondo) > 0.5) hsv[2] = Math.min(hsv[2], 0.4f);
            else hsv[2] = Math.max(hsv[2], 0.85f);
            return Color.HSVToColor(hsv);
        }
        return blob;
    }
}
