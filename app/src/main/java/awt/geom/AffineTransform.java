package awt.geom;

import android.graphics.Matrix;

/** x' = a·x + c·y + e et y' = b·x + d·y + f : déplacer, agrandir, tourner. */
public final class AffineTransform {
    private double a = 1, b, c, d = 1, e, f;
    public AffineTransform() { }
    public AffineTransform(double a, double b, double c, double d, double e, double f) { this.a = a; this.b = b; this.c = c; this.d = d; this.e = e; this.f = f; }
    public AffineTransform(AffineTransform t) { this(t.a, t.b, t.c, t.d, t.e, t.f); }
    public static AffineTransform getTranslateInstance(double x, double y) { return new AffineTransform(1, 0, 0, 1, x, y); }
    public void translate(double x, double y) { e += a * x + c * y; f += b * x + d * y; }
    public void scale(double x, double y) { a *= x; b *= x; c *= y; d *= y; }
    public void rotate(double angle) { double k = Math.cos(angle), s = Math.sin(angle); concatenate(new AffineTransform(k, s, -s, k, 0, 0)); }
    public void concatenate(AffineTransform t) {
        double na = a * t.a + c * t.b, nb = b * t.a + d * t.b, nc = a * t.c + c * t.d, nd = b * t.c + d * t.d;
        translate(t.e, t.f);
        a = na; b = nb; c = nc; d = nd;
    }
    public boolean identite() { return a == 1 && b == 0 && c == 0 && d == 1 && e == 0 && f == 0; }
    public double getScaleX() { return a; }
    public double getScaleY() { return d; }
    public double getShearX() { return c; }
    public double getShearY() { return b; }
    public double getTranslateX() { return e; }
    public double getTranslateY() { return f; }
    private final float[] nombres = { 0, 0, 0, 0, 0, 0, 0, 0, 1 };
    public void vers(Matrix m) {
        nombres[0] = (float) a; nombres[1] = (float) c; nombres[2] = (float) e; nombres[3] = (float) b; nombres[4] = (float) d; nombres[5] = (float) f;
        m.setValues(nombres);
    }
    public Matrix matrice() { Matrix m = new Matrix(); vers(m); return m; }
}
