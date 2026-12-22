package awt.image;

public final class Kernel {
    final int l, h;
    final float[] poids;
    public Kernel(int l, int h, float[] poids) { this.l = l; this.h = h; this.poids = poids; }
}
