package jeu.base;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Où vont les photos prises en jeu : dans la galerie du téléphone, sans rien avoir à autoriser. */
public final class Photos {
    private static final String NOM = "Zombie Shooter 2";
    public static final String LIEU = "Galerie, album " + NOM;
    static final String DOSSIER = Environment.DIRECTORY_PICTURES + "/" + NOM + "/";

    public static void ecrire(ContentResolver galerie, Bitmap image) throws IOException {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss")) + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, DOSSIER);
        v.put(MediaStore.Images.Media.IS_PENDING, 1);           // cachée tant qu'elle n'est pas entière
        Uri u = galerie.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (u == null) throw new IOException("galerie fermée");
        try {
            try (OutputStream o = galerie.openOutputStream(u)) { if (o == null || !image.compress(Bitmap.CompressFormat.PNG, 100, o)) throw new IOException("png impossible"); }
            v.clear();
            v.put(MediaStore.Images.Media.IS_PENDING, 0);
            galerie.update(u, v, null, null);
        } catch (IOException | RuntimeException e) { galerie.delete(u, null, null); throw e; }
    }

    private Photos() { }
}
