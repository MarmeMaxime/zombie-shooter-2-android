package awt.geom;

import android.graphics.Path;
import android.graphics.RectF;
import awt.Shape;

/** Un morceau d'ellipse. Java compte les angles dans le sens inverse des aiguilles d'une montre, Android dans l'autre. */
public class Arc2D implements Shape {
    public static final int OPEN = 0, CHORD = 1;
    private final Path p = new Path();
    Arc2D(double x, double y, double l, double h, double debut, double ouverture, int type) {
        p.addArc(new RectF((float) x, (float) y, (float) (x + l), (float) (y + h)), (float) -debut, (float) -ouverture);
        if (type == CHORD) p.close();
    }
    @Override public Path chemin() { return p; }
    public static final class Double extends Arc2D { public Double(double x, double y, double l, double h, double debut, double ouverture, int type) { super(x, y, l, h, debut, ouverture, type); } }
}
