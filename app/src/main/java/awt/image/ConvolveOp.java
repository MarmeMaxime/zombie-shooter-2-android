package awt.image;

/** Un flou dans un seul sens (noyau d'une ligne ou d'une colonne). */
public final class ConvolveOp {
    private final Kernel k;
    public ConvolveOp(Kernel k) { this.k = k; }
    public BufferedImage filter(BufferedImage src, BufferedImage rien) {
        int l = src.getWidth(), h = src.getHeight(), n = k.poids.length, demi = n / 2, dx = k.l > 1 ? 1 : 0, dy = 1 - dx;
        BufferedImage r = new BufferedImage(l, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < l; x++) {
            float a = 0, rouge = 0, vert = 0, bleu = 0;
            for (int i = 0; i < n; i++) {
                int px = x + (i - demi) * dx, py = y + (i - demi) * dy;
                if (px < 0 || py < 0 || px >= l || py >= h) continue;
                int c = src.getRGB(px, py);
                float o = (c >>> 24) * k.poids[i];
                a += o; rouge += (c >> 16 & 255) * o; vert += (c >> 8 & 255) * o; bleu += (c & 255) * o;
            }
            if (a >= 0.5f) r.setRGB(x, y, Math.min(255, Math.round(a)) << 24 | Math.min(255, Math.round(rouge / a)) << 16 | Math.min(255, Math.round(vert / a)) << 8 | Math.min(255, Math.round(bleu / a)));
        }
        return r;
    }
}
