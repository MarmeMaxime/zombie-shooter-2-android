package awt.geom;

import android.graphics.Path;
import awt.Shape;

public class QuadCurve2D implements Shape {
    private final Path p = new Path();
    QuadCurve2D(double x0, double y0, double cx, double cy, double x1, double y1) { p.moveTo((float) x0, (float) y0); p.quadTo((float) cx, (float) cy, (float) x1, (float) y1); }
    @Override public Path chemin() { return p; }
    public static final class Double extends QuadCurve2D { public Double(double x0, double y0, double cx, double cy, double x1, double y1) { super(x0, y0, cx, cy, x1, y1); } }
}
