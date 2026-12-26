package awt;

import android.graphics.LinearGradient;
import android.graphics.Shader;

public class LinearGradientPaint implements Paint {
    private final Shader shader;
    public LinearGradientPaint(float x0, float y0, float x1, float y1, float[] parts, Color[] couleurs) { this(x0, y0, x1, y1, parts, couleurs, false); }
    /** allerRetour : le dégradé repart dans l'autre sens au lieu de s'arrêter. */
    LinearGradientPaint(float x0, float y0, float x1, float y1, float[] parts, Color[] couleurs, boolean allerRetour) {
        shader = new LinearGradient(x0, y0, x1, y1, entiers(couleurs), parts, allerRetour ? Shader.TileMode.MIRROR : Shader.TileMode.CLAMP);
    }
    static int[] entiers(Color[] c) { int[] n = new int[c.length]; for (int i = 0; i < n.length; i++) n[i] = c[i].argb; return n; }
    @Override public Shader shader() { return shader; }
}
