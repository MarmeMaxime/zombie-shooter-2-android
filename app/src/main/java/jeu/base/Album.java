package jeu.base;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.MediaStore;
import awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Les photos du jeu dans la galerie, lues à part pendant que le jeu continue : on redemande l'image à chaque fois, elle finit par arriver.
 *  Le jeu ne voit que celles qu'il a prises : Android ne lui demande donc aucune autorisation. */
public final class Album {
    /** Ce qu'on rend pour une photo effacée ou abîmée. */
    public static final BufferedImage ILLISIBLE = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
    private static final int GARDEES = 36, EN_MEME_TEMPS = 2;
    public static volatile ContentResolver galerie;
    private static volatile List<Path> photos;          // null : on regarde encore dans la galerie
    private static final Set<String> EN_COURS = ConcurrentHashMap.newKeySet();
    private static final Map<String, BufferedImage> PRETES = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> e) { return size() > GARDEES; }
    });

    /** Regarde de nouveau dans la galerie. */
    public static void ouvrir() {
        photos = null;
        new Thread(() -> {
            try { photos = List.copyOf(chercher().keySet()); }
            catch (RuntimeException e) { System.err.println("Album : " + e.getMessage()); photos = List.of(); }
            PRETES.values().removeIf(i -> i == ILLISIBLE);
        }, "album").start();
    }
    /** Les photos, la plus récente d'abord ; null tant qu'on cherche. */
    public static List<Path> photos() { return photos; }

    /** Leur nom et leur adresse dans la galerie, la plus récente d'abord. */
    private static Map<Path, Uri> chercher() {
        Map<Path, Uri> l = new LinkedHashMap<>();
        Uri images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        try (Cursor c = galerie.query(images, new String[] { MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME },
                MediaStore.Images.Media.RELATIVE_PATH + " = ? AND " + MediaStore.Images.Media.MIME_TYPE + " = ?", new String[] { Photos.DOSSIER, "image/png" }, MediaStore.Images.Media.DISPLAY_NAME + " DESC")) {
            while (c != null && c.moveToNext()) l.put(Paths.get(c.getString(1)), ContentUris.withAppendedId(images, c.getLong(0)));
        }
        return l;
    }
    /** L'adresse de cette photo (null si elle n'est plus là). */
    public static Uri adresse(String nom) { return chercher().get(Paths.get(nom)); }

    /** Cette photo, réduite à peu près à cette largeur ; null si elle n'est pas encore lue. */
    public static BufferedImage image(String nom, int largeur) {
        String cle = largeur + " " + nom;
        BufferedImage i = PRETES.get(cle);
        if (i != null || EN_COURS.size() >= EN_MEME_TEMPS || !EN_COURS.add(cle)) return i;
        new Thread(() -> {
            BufferedImage lue = ILLISIBLE;
            try { lue = lire(adresse(nom), largeur); }
            catch (IOException | RuntimeException | OutOfMemoryError e) { System.err.println("Album : " + e.getMessage()); }   // effacée, abîmée, ou bien trop grande
            PRETES.put(cle, lue);
            EN_COURS.remove(cle);
        }, "album").start();
        return null;
    }
    private static BufferedImage lire(Uri u, int largeur) throws IOException {
        if (u == null) throw new IOException("photo effacée");
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream e = galerie.openInputStream(u)) { BitmapFactory.decodeStream(e, null, o); }
        o.inJustDecodeBounds = false;
        o.inSampleSize = Math.max(1, o.outWidth / largeur);
        try (InputStream e = galerie.openInputStream(u)) {
            Bitmap b = BitmapFactory.decodeStream(e, null, o);
            if (b == null) throw new IOException("ce n'est pas une image");
            return new BufferedImage(b);
        }
    }

    private Album() { }
}
