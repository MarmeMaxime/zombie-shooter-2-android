package awt.image;

/** Un flou uniforme dans un seul sens (noyau d'une ligne ou d'une colonne, tous les poids égaux : le jeu n'en a pas d'autres).
 *  La somme glisse d'un pixel à l'autre au lieu d'être refaite : un bandeau qui arrive ne doit pas figer la partie. */
public final class ConvolveOp {
    private final Kernel k;
    public ConvolveOp(Kernel k) {
        for (float p : k.poids) if (p != k.poids[0]) throw new IllegalArgumentException("noyau non uniforme");
        this.k = k;
    }
    public BufferedImage filter(BufferedImage src, BufferedImage rien) {
        int l = src.getWidth(), h = src.getHeight(), n = k.poids.length, demi = n / 2;
        boolean couche = k.l > 1;
        int rangs = couche ? h : l, long_ = couche ? l : h, pas = couche ? 1 : l, saut = couche ? l : 1;
        float poids = k.poids[0];
        BufferedImage r = new BufferedImage(l, h, BufferedImage.TYPE_INT_ARGB);
        int[] de = src.lire(), vers = r.pixels();
        for (int rang = 0; rang < rangs; rang++) {
            int debut = rang * saut, sa = 0, sr = 0, sv = 0, sb = 0;
            for (int i = -demi; i < long_; i++) {
                int entre = i + n - 1 - demi, sort = i - demi - 1;       // la fenêtre va de i - demi à i + n - 1 - demi
                if (entre >= 0 && entre < long_) { int c = de[debut + entre * pas], a = c >>> 24; if (a != 0) { sa += a; sr += (c >> 16 & 255) * a; sv += (c >> 8 & 255) * a; sb += (c & 255) * a; } }
                if (sort >= 0) { int c = de[debut + sort * pas], a = c >>> 24; if (a != 0) { sa -= a; sr -= (c >> 16 & 255) * a; sv -= (c >> 8 & 255) * a; sb -= (c & 255) * a; } }
                if (i < 0 || sa * poids < 0.5f) continue;
                int o = Math.min(255, Math.round(sa * poids)), m = sa / 2;
                vers[debut + i * pas] = o << 24 | (sr + m) / sa << 16 | (sv + m) / sa << 8 | (sb + m) / sa;
            }
        }
        return r;
    }
}
