package awt.geom;

import android.graphics.Path;
import awt.Shape;

public class Path2D implements Shape {
    private final Path p = new Path();
    Path2D() { }
    public void moveTo(double x, double y) { p.moveTo((float) x, (float) y); }
    public void lineTo(double x, double y) { p.lineTo((float) x, (float) y); }
    public void quadTo(double x1, double y1, double x, double y) { p.quadTo((float) x1, (float) y1, (float) x, (float) y); }
    public void curveTo(double x1, double y1, double x2, double y2, double x, double y) { p.cubicTo((float) x1, (float) y1, (float) x2, (float) y2, (float) x, (float) y); }
    public void closePath() { p.close(); }
    public void append(Shape s, boolean relier) { p.addPath(s.chemin()); }
    @Override public Path chemin() { return p; }
    public static final class Double extends Path2D { public Double() { } }
}
