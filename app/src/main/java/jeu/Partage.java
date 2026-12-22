package jeu;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Prête erreurs.txt, et rien d'autre, à l'appli que le joueur a choisie dans le menu de partage. En lecture seule. */
public final class Partage extends ContentProvider {
    static final Uri ERREURS = Uri.parse("content://fr.marme.zombieshooter2.partage/erreurs.txt");

    private File fichier(Uri u) throws FileNotFoundException {
        if (!ERREURS.equals(u)) throw new FileNotFoundException(String.valueOf(u));
        return new File(getContext().getFilesDir(), "erreurs.txt");
    }
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException { return ParcelFileDescriptor.open(fichier(u), ParcelFileDescriptor.MODE_READ_ONLY); }
    /** Le nom et la taille, que les applis demandent avant de joindre le fichier. */
    @Override public Cursor query(Uri u, String[] colonnes, String s, String[] a, String tri) {
        String[] voulues = colonnes != null ? colonnes : new String[] { OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE };
        MatrixCursor c = new MatrixCursor(voulues, 1);
        try {
            File f = fichier(u);
            MatrixCursor.RowBuilder ligne = c.newRow();
            for (String v : voulues) ligne.add(v.equals(OpenableColumns.DISPLAY_NAME) ? f.getName() : v.equals(OpenableColumns.SIZE) ? f.length() : null);
        } catch (FileNotFoundException e) { System.err.println("Partage : " + e.getMessage()); }
        return c;
    }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return "text/plain"; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
