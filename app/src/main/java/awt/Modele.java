package awt;

import android.graphics.Bitmap;
import android.graphics.Canvas;

/** Un symbole tout blanc, dessiné une seule fois : la puce graphique n'a plus qu'à le poser et à le teinter.
 *  Une courbe, elle, serait recalculée à chaque image, dans un passage à part. */
public final class Modele {
    private static final int COTE = 128;
    final Bitmap image = Bitmap.createBitmap(COTE, COTE, Bitmap.Config.ALPHA_8);
    final float demi;      // de son milieu à son bord, dans les unités du dessin

    /** dessin : autour de (0, 0), sans dépasser « demi ». */
    public Modele(double demi, java.util.function.Consumer<Graphics2D> dessin) {
        this.demi = (float) demi;
        Graphics2D g = new Graphics2D(new Canvas(image));
        g.translate(COTE / 2.0, COTE / 2.0);
        g.scale(COTE / 2 / demi, COTE / 2 / demi);
        g.setColor(Color.WHITE);
        dessin.accept(g);
        g.dispose();
        image.setHasMipMap(true);
    }
}
