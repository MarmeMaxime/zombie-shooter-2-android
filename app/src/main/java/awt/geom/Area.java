package awt.geom;

import android.graphics.Path;
import awt.Shape;

/** Plusieurs formes réunies en une. */
public final class Area implements Shape {
    private final Path p;
    public Area() { p = new Path(); }
    public Area(Shape s) { p = new Path(s.chemin()); }
    public void add(Area a) { p.op(a.p, Path.Op.UNION); }
    @Override public Path chemin() { return p; }
}
