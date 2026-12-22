package awt.geom;

import android.graphics.Path;
import awt.Shape;

public class RoundRectangle2D implements Shape {
    public final double x, y, l, h, rx, ry;
    RoundRectangle2D(double x, double y, double l, double h, double dx, double dy) { this.x = x; this.y = y; this.l = l; this.h = h; rx = dx / 2; ry = dy / 2; }
    @Override public Path chemin() { Path p = new Path(); p.addRoundRect((float) x, (float) y, (float) (x + l), (float) (y + h), (float) rx, (float) ry, Path.Direction.CW); return p; }
    public static final class Double extends RoundRectangle2D { public Double(double x, double y, double l, double h, double dx, double dy) { super(x, y, l, h, dx, dy); } }
}
