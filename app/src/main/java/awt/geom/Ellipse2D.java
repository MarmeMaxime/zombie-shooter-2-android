package awt.geom;

import android.graphics.Path;
import awt.Shape;

public class Ellipse2D implements Shape {
    public final double x, y, l, h;
    Ellipse2D(double x, double y, double l, double h) { this.x = x; this.y = y; this.l = l; this.h = h; }
    @Override public Path chemin() { Path p = new Path(); p.addOval((float) x, (float) y, (float) (x + l), (float) (y + h), Path.Direction.CW); return p; }
    public static final class Double extends Ellipse2D { public Double(double x, double y, double l, double h) { super(x, y, l, h); } }
}
