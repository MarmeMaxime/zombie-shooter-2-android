package jeu.base;

import awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** Une petite scène animée. Android ne sait pas en écrire : tout le fichier est fait ici.
 *  Une seule palette pour toutes les images, et seulement ce qui change de l'une à l'autre : il reste léger. */
final class Gif {
    private static final int RIEN = 255;            // la case transparente de la palette

    /** images : toutes de la même taille, à deux octets par pixel ; durees : en centièmes de seconde. */
    static void ecrire(List<BufferedImage> images, List<Integer> durees, OutputStream vers) throws IOException {
        int l = images.get(0).getWidth(), h = images.get(0).getHeight();
        int[] combien = new int[65536];
        for (BufferedImage i : images) for (short c : i.courts()) combien[c & 0xffff]++;
        int[] couleurs = IntStream.range(0, 65536).filter(c -> combien[c] > 0).boxed().sorted(Comparator.comparingInt(c -> -combien[c])).limit(RIEN).mapToInt(Integer::intValue).toArray();
        byte[] proche = new byte[65536];
        for (int c = 0; c < 65536; c++) if (combien[c] > 0) proche[c] = (byte) proche(c, couleurs);

        OutputStream o = new BufferedOutputStream(vers, 1 << 16);
        texte(o, "GIF89a");
        court(o, l); court(o, h);
        o.write(0xf7); o.write(0); o.write(0);      // une palette de 256 couleurs pour tout le fichier
        for (int i = 0; i < 256; i++) for (int k = 0; k < 3; k++) o.write(i < couleurs.length ? canal(couleurs[i], k) : 0);
        o.write(0x21); o.write(0xff); o.write(11); texte(o, "NETSCAPE2.0"); o.write(3); o.write(1); court(o, 0); o.write(0);   // elle recommence sans fin
        byte[] avant = null;
        for (int n = 0; n < images.size(); n++) {
            short[] s = images.get(n).courts();
            byte[] ici = new byte[s.length];
            for (int i = 0; i < s.length; i++) ici[i] = proche[s[i] & 0xffff];
            Cadre r = avant == null ? new Cadre(0, 0, l, h) : difference(avant, ici, l, h);
            byte[] bout = new byte[r.l * r.h];
            for (int y = 0; y < r.h; y++) for (int x = 0; x < r.l; x++) {
                int i = (y + r.y) * l + x + r.x;
                bout[y * r.l + x] = avant != null && avant[i] == ici[i] ? (byte) RIEN : ici[i];
            }
            o.write(0x21); o.write(0xf9); o.write(4); o.write(1 << 2 | 1); court(o, durees.get(n)); o.write(RIEN); o.write(0);   // elle se pose sur la précédente
            o.write(0x2c); court(o, r.x); court(o, r.y); court(o, r.l); court(o, r.h); o.write(0);
            new Tasseur(o).tasser(bout);
            avant = ici;
        }
        o.write(0x3b);
        o.flush();
    }
    private static void texte(OutputStream o, String t) throws IOException { for (char c : t.toCharArray()) o.write(c); }
    private static void court(OutputStream o, int n) throws IOException { o.write(n & 255); o.write(n >> 8 & 255); }
    private static int canal(int c, int k) { return k == 0 ? (c >> 11 & 31) * 255 / 31 : k == 1 ? (c >> 5 & 63) * 255 / 63 : (c & 31) * 255 / 31; }
    private static int proche(int c, int[] couleurs) {
        int mieux = 0, ecart = Integer.MAX_VALUE, r = canal(c, 0), v = canal(c, 1), b = canal(c, 2);
        for (int i = 0; i < couleurs.length; i++) {
            int dr = r - canal(couleurs[i], 0), dv = v - canal(couleurs[i], 1), db = b - canal(couleurs[i], 2), e = 3 * dr * dr + 4 * dv * dv + 2 * db * db;
            if (e < ecart) { ecart = e; mieux = i; }
        }
        return mieux;
    }
    private record Cadre(int x, int y, int l, int h) { }
    /** Le rectangle où deux images diffèrent (un pixel si elles sont pareilles). */
    private static Cadre difference(byte[] a, byte[] b, int l, int h) {
        int x0 = l, y0 = h, x1 = -1, y1 = -1;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) { int x = i % l, y = i / l; x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = y; }
        return x1 < 0 ? new Cadre(0, 0, 1, 1) : new Cadre(x0, y0, x1 - x0 + 1, y1 - y0 + 1);
    }

    /** La compression des GIF (LZW) : les suites déjà vues deviennent un seul code, de 9 à 12 bits. */
    private static final class Tasseur {
        private static final int VIDER = 256, FIN = 257, MAX = 4096, CASES = 8192;
        private final OutputStream o;
        private final byte[] bloc = new byte[255];
        private final int[] cles = new int[CASES], codes = new int[CASES];
        private int plein, bits, nombre, taille, suivant;

        Tasseur(OutputStream o) { this.o = o; }
        void tasser(byte[] pixels) throws IOException {
            o.write(8);
            taille = 9;
            vider();
            int code = pixels[0] & 255;
            for (int i = 1; i < pixels.length; i++) {
                int c = pixels[i] & 255, cle = code << 8 | c, k = (cle * 0x9e3779b1) >>> 19;
                while (cles[k] != -1 && cles[k] != cle) k = k + 1 & CASES - 1;
                if (cles[k] == cle) { code = codes[k]; continue; }
                ecrire(code);
                if (suivant < MAX) {
                    if (suivant == 1 << taille) taille++;
                    cles[k] = cle;
                    codes[k] = suivant++;
                } else vider();
                code = c;
            }
            ecrire(code);
            if (suivant == 1 << taille && taille < 12) taille++;
            ecrire(FIN);
            if (nombre > 0) octet(bits);
            if (plein > 0) { o.write(plein); o.write(bloc, 0, plein); }
            o.write(0);
        }
        private void vider() throws IOException { ecrire(VIDER); Arrays.fill(cles, -1); taille = 9; suivant = FIN + 1; }
        private void ecrire(int code) throws IOException {
            bits |= code << nombre;
            for (nombre += taille; nombre >= 8; nombre -= 8) { octet(bits); bits >>>= 8; }
        }
        private void octet(int b) throws IOException {
            bloc[plein++] = (byte) b;
            if (plein == 255) { o.write(255); o.write(bloc); plein = 0; }
        }
    }

    private Gif() { }
}
