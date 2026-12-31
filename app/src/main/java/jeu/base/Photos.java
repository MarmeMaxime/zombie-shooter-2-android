package jeu.base;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.provider.MediaStore;
import android.view.PixelCopy;
import android.view.Surface;
import awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/** Où vont les photos prises en jeu : dans la galerie du téléphone, sans rien avoir à autoriser. */
public final class Photos {
    private static final String NOM = "Zombie Shooter 2";
    private static final String LIEU = "Galerie, album " + NOM, RATEE = "Photo impossible";
    static final String DOSSIER = Environment.DIRECTORY_PICTURES + "/" + NOM + "/";

    /** Copie ce que montre l'écran, puis l'écrit à part. copiee : l'écran peut changer ; dire : ce qu'il faut annoncer. Les deux arrivent sur ce fil. */
    public static void prendre(Surface ecran, int l, int h, ContentResolver galerie, Handler fil, Runnable copiee, Consumer<String> dire) {
        Bitmap image = Bitmap.createBitmap(l, h, Bitmap.Config.ARGB_8888);
        try {
            PixelCopy.request(ecran, image, resultat -> {
                copiee.run();
                if (resultat != PixelCopy.SUCCESS || galerie == null) { dire.accept(RATEE); return; }
                new Thread(() -> {
                    String mot;
                    try {
                        ecrire(galerie, "png", o -> { if (!image.compress(Bitmap.CompressFormat.PNG, 100, o)) throw new IOException("png impossible"); });
                        mot = "Photo enregistrée : " + LIEU;
                    } catch (IOException | RuntimeException e) { System.err.println("Photo : " + e.getMessage()); mot = RATEE; }
                    String dit = mot;
                    fil.post(() -> dire.accept(dit));
                }, "photo").start();
            }, fil);
        } catch (IllegalArgumentException e) { copiee.run(); dire.accept(RATEE); }   // la surface vient de partir
    }
    /** Une scène animée, au même endroit ; durees : en centièmes de seconde. */
    public static void garder(ContentResolver galerie, List<BufferedImage> images, List<Integer> durees, Handler fil, Consumer<String> dire) {
        new Thread(() -> {
            String mot = "Scène impossible à enregistrer";
            try {
                if (galerie == null) throw new IOException("galerie fermée");
                ecrire(galerie, "gif", o -> Gif.ecrire(images, durees, o));
                mot = "Scène enregistrée : " + LIEU;
            } catch (IOException | RuntimeException | OutOfMemoryError e) { System.err.println("Scène : " + e.getMessage()); }
            String dit = mot;
            fil.post(() -> dire.accept(dit));
        }, "scene").start();
    }
    private interface Ecriture { void vers(OutputStream o) throws IOException; }
    private static void ecrire(ContentResolver galerie, String genre, Ecriture e) throws IOException {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss")) + "." + genre);
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/" + genre);
        v.put(MediaStore.Images.Media.RELATIVE_PATH, DOSSIER);
        v.put(MediaStore.Images.Media.IS_PENDING, 1);           // cachée tant qu'elle n'est pas entière
        Uri u = galerie.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (u == null) throw new IOException("galerie fermée");
        try {
            try (OutputStream o = galerie.openOutputStream(u)) { if (o == null) throw new IOException("galerie fermée"); e.vers(o); }
            v.clear();
            v.put(MediaStore.Images.Media.IS_PENDING, 0);
            galerie.update(u, v, null, null);
        } catch (IOException | RuntimeException | OutOfMemoryError x) { galerie.delete(u, null, null); throw x; }
    }

    private Photos() { }
}
