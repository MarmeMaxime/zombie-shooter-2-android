package awt.geom;

import android.graphics.Path;
import awt.Shape;

public abstract class Line2D implements Shape {
    public static class Double extends Line2D {
        private final Path chemin = new Path();
        public Double(double x1, double y1, double x2, double y2) { chemin.moveTo((float) x1, (float) y1); chemin.lineTo((float) x2, (float) y2); }
        @Override public Path chemin() { return chemin; }
    }
}
