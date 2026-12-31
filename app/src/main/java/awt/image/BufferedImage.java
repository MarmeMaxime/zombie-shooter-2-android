package awt.image;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import awt.Graphics2D;
import awt.Image;
import java.nio.ShortBuffer;

/** Une image en mémoire : un Bitmap, et ses pixels sous forme de tableau quand on veut les lire ou les changer un par un. */
public final class BufferedImage extends Image {
    public static final int TYPE_INT_RGB = 1, TYPE_INT_ARGB = 2, TYPE_INT_ARGB_PRE = 3, TYPE_USHORT_565_RGB = 8;
    private final Bitmap bitmap;
    private final int largeur, hauteur;                  // (les redemander au Bitmap pour chaque pixel coûte cher)
    private final boolean opaque;
    private int[] pixels;
    private boolean tableauNeuf, bitmapNeuf = true;      // lequel des deux a été changé en dernier

    public BufferedImage(int l, int h, int type) {
        boolean petite = type == TYPE_USHORT_565_RGB;    // deux octets par pixel au lieu de quatre
        bitmap = Bitmap.createBitmap(l, h, petite ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888); largeur = l; hauteur = h;
        opaque = petite || type == TYPE_INT_RGB;
        if (opaque) { bitmap.eraseColor(0xff000000); bitmap.setHasAlpha(false); }
    }
    public BufferedImage(Bitmap b) { bitmap = b; largeur = b.getWidth(); hauteur = b.getHeight(); opaque = false; }
    public int getWidth() { return largeur; }
    public int getHeight() { return hauteur; }

    /** Le Bitmap, à jour. */
    public Bitmap bitmap() {
        if (tableauNeuf) {
            tableauNeuf = false;
            if (opaque) for (int i = 0; i < pixels.length; i++) pixels[i] |= 0xff000000;
            bitmap.setPixels(pixels, 0, getWidth(), 0, 0, getWidth(), getHeight());
        }
        return bitmap;
    }
    /** On vient de dessiner dedans : le tableau est périmé. */
    public void dessinee() { bitmapNeuf = true; }
    /** Sans transparence. */
    public boolean opaque() { return opaque; }
    /** Reprend tous les pixels d'une image de la même taille. */
    public void copier(BufferedImage b) {
        int[] source = b.lire();
        if (pixels == null) pixels = new int[source.length];
        System.arraycopy(source, 0, pixels, 0, source.length);
        bitmapNeuf = false;
        tableauNeuf = true;
    }
    int[] lire() {
        if (pixels == null) pixels = new int[getWidth() * getHeight()];
        if (bitmapNeuf) { bitmapNeuf = false; bitmap.getPixels(pixels, 0, getWidth(), 0, 0, getWidth(), getHeight()); }
        return pixels;
    }
    public int getRGB(int x, int y) { return lire()[y * largeur + x]; }
    public void setRGB(int x, int y, int c) { lire()[y * largeur + x] = c; tableauNeuf = true; }
    /** Un rectangle de pixels d'un coup ; « pas » : d'une ligne à l'autre dans le tableau (null : un neuf). */
    public int[] getRGB(int x, int y, int l, int h, int[] vers, int depart, int pas) {
        int[] r = vers != null ? vers : new int[depart + h * pas], p = lire();
        for (int j = 0; j < h; j++) System.arraycopy(p, (y + j) * largeur + x, r, depart + j * pas, l);
        return r;
    }
    public void setRGB(int x, int y, int l, int h, int[] de, int depart, int pas) {
        int[] p = pixels();
        for (int j = 0; j < h; j++) System.arraycopy(de, depart + j * pas, p, (y + j) * largeur + x, l);
    }
    /** Les pixels eux-mêmes, à changer directement. */
    public int[] pixels() { lire(); tableauNeuf = true; return pixels; }
    /** Les pixels d'une image à deux octets, tels quels, ligne après ligne. */
    public short[] courts() {
        int pas = bitmap().getRowBytes() / 2;
        short[] tout = new short[pas * hauteur], r = pas == largeur ? tout : new short[largeur * hauteur];
        bitmap.copyPixelsToBuffer(ShortBuffer.wrap(tout));
        if (r != tout) for (int y = 0; y < hauteur; y++) System.arraycopy(tout, y * pas, r, y * largeur, largeur);
        return r;
    }
    public Graphics2D createGraphics() { return new Graphics2D(new Canvas(bitmap()), this); }

    public BufferedImage getSubimage(int x, int y, int l, int h) { return new BufferedImage(Bitmap.createBitmap(bitmap(), x, y, l, h)); }

    /** Réduite en faisant la moyenne des pixels, comme sous Windows. */
    @Override public Image getScaledInstance(int l, int h, int methode) {
        int l0 = getWidth(), h0 = getHeight();
        int[] src = lire();
        BufferedImage r = new BufferedImage(l, h, TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < l; x++) {
            double x0 = (double) x * l0 / l, x1 = (x + 1.0) * l0 / l, y0 = (double) y * h0 / h, y1 = (y + 1.0) * h0 / h, a = 0, rouge = 0, vert = 0, bleu = 0, total = 0;
            for (int j = (int) y0; j < y1 && j < h0; j++) for (int i = (int) x0; i < x1 && i < l0; i++) {
                double part = (Math.min(x1, i + 1) - Math.max(x0, i)) * (Math.min(y1, j + 1) - Math.max(y0, j));
                int c = src[j * l0 + i];
                double o = (c >>> 24) * part;
                total += part; a += o; rouge += (c >> 16 & 255) * o; vert += (c >> 8 & 255) * o; bleu += (c & 255) * o;
            }
            if (a > 0) r.setRGB(x, y, (int) Math.round(a / total) << 24 | (int) Math.round(rouge / a) << 16 | (int) Math.round(vert / a) << 8 | (int) Math.round(bleu / a));
        }
        return r;
    }
}
