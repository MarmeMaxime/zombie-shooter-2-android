package awt;

import android.graphics.RadialGradient;
import android.graphics.Shader;
import awt.geom.AffineTransform;
import awt.geom.Point2D;

public final class RadialGradientPaint implements Paint {
    private final Shader shader;
    public RadialGradientPaint(float x, float y, float r, float[] parts, Color[] couleurs) {
        shader = new RadialGradient(x, y, r, LinearGradientPaint.entiers(couleurs), parts, Shader.TileMode.CLAMP);
    }
    public RadialGradientPaint(Point2D c, float r, float[] parts, Color[] couleurs) { this((float) c.getX(), (float) c.getY(), r, parts, couleurs); }
    /** Un dégradé déformé (en ellipse, par exemple). */
    public RadialGradientPaint(float r, float[] parts, Color[] couleurs, AffineTransform forme) {
        this(0, 0, r, parts, couleurs);
        shader.setLocalMatrix(forme.matrice());
    }
    @Override public Shader shader() { return shader; }
}
