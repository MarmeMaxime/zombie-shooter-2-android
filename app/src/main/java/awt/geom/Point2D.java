package awt.geom;

public class Point2D {
    private final double x, y;
    Point2D(double x, double y) { this.x = x; this.y = y; }
    public double getX() { return x; }
    public double getY() { return y; }
    public static final class Double extends Point2D { public Double(double x, double y) { super(x, y); } }
}
