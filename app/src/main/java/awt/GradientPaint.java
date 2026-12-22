package awt;

public final class GradientPaint extends LinearGradientPaint {
    public GradientPaint(float x0, float y0, Color a, float x1, float y1, Color b) { super(x0, y0, x1, y1, new float[] { 0, 1 }, new Color[] { a, b }); }
}
