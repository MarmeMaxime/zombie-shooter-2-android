package awt.geom;

import android.graphics.Path;
import awt.Shape;

public class Rectangle2D implements Shape {
    public final double x, y, l, h;
    Rectangle2D(double x, double y, double l, double h) { this.x = x; this.y = y; this.l = l; this.h = h; }
    public double getWidth() { return l; }
    @Override public Path chemin() { Path p = new Path(); if (l > 0 && h > 0) p.addRect((float) x, (float) y, (float) (x + l), (float) (y + h), Path.Direction.CW); return p; }
    public static class Double extends Rectangle2D { public Double(double x, double y, double l, double h) { super(x, y, l, h); } }
}
