package awt;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import awt.geom.*;
import awt.image.BufferedImage;

/** Le pinceau de Java, tenu par la toile d'Android. Dans une image, c'est le processeur qui dessine ; à l'écran, la carte graphique. */
public final class Graphics2D {
    private static final Matrix DROITE = new Matrix();
    private final Canvas c;
    private final BufferedImage image;          // celle où l'on dessine (null : l'écran)
    private final android.graphics.Paint fond = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG), trait = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG), photo = new android.graphics.Paint(0),
        modele = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);   // (sans lissage des bords : il laissait une ligne claire entre le buste et les jambes)
    private final Matrix matrice = new Matrix();
    private AffineTransform t = new AffineTransform();
    private final RectF place = new RectF();
    private final android.graphics.Rect morceau = new android.graphics.Rect();
    private boolean bouge = true;               // la transformation a changé : à redire à la toile
    private boolean aPeindre;                   // la couleur ou l'opacité aussi : seulement au prochain dessin, car ça coûte cher
    private int depart;
    private Decoupe decoupe;
    private Color couleur = Color.BLACK;
    private Paint peinture = Color.BLACK;
    private AlphaComposite melange = AlphaComposite.SrcOver;
    private Font police;
    private Object interpolation = RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR;

    /** Ce qu'on a le droit de peindre, en pixels de la toile : une forme, dans celle d'avant. */
    private static final class Decoupe implements Shape {
        final Decoupe avant;
        final Path chemin;
        final boolean droite;
        final RectF bords = new RectF();
        Decoupe(Decoupe avant, Path chemin, boolean droite) { this.avant = avant; this.chemin = chemin; this.droite = droite; chemin.computeBounds(bords, true); }
        @Override public Path chemin() { return chemin; }
    }

    public Graphics2D(Canvas c) { this(c, null); }
    public Graphics2D(Canvas c, BufferedImage image) {
        this.c = c;
        this.image = image;
        trait.setStyle(android.graphics.Paint.Style.STROKE);
        depart = c.save();
        peindre();
    }
    /** La toile d'Android, à l'échelle du moment : pour ce que Java ne sait pas dire (Lumieres). */
    public Canvas toile() { preparer(); return c; }
    /** Avant chaque dessin. */
    private void preparer() {
        if (aPeindre) { aPeindre = false; peindre(); }
        if (image != null) { image.bitmap(); image.dessinee(); }
        if (bouge) { t.vers(matrice); c.setMatrix(matrice); bouge = false; }
    }
    private void peindre() {
        android.graphics.Shader s = peinture.shader();
        int alpha = Math.round((s == null ? ((Color) peinture).getAlpha() : 255) * melange.alpha), teinte = alpha << 24 | (s == null ? ((Color) peinture).argb & 0xffffff : 0);
        PorterDuffXfermode mode = melange.mode == null ? null : new PorterDuffXfermode(melange.mode);
        for (android.graphics.Paint p : new android.graphics.Paint[] { fond, trait }) { p.setShader(s); p.setColor(teinte); p.setXfermode(mode); }
        photo.setAlpha(Math.round(255 * melange.alpha));
        photo.setXfermode(mode);
    }

    /* ---------- Réglages ---------- */
    public void setColor(Color x) { if (x == null) return; couleur = x; peinture = x; aPeindre = true; }
    public void setPaint(Paint x) { if (x instanceof Color k) couleur = k; peinture = x; aPeindre = true; }
    public Composite getComposite() { return melange; }
    public void setComposite(Composite x) { melange = (AlphaComposite) x; aPeindre = true; }
    public void setFont(Font f) { police = f; }
    public void setStroke(BasicStroke s) {
        trait.setStrokeWidth(s.epaisseur);
        trait.setStrokeJoin(s.jointure == BasicStroke.JOIN_ROUND ? android.graphics.Paint.Join.ROUND : android.graphics.Paint.Join.MITER);
        trait.setPathEffect(s.pointilles == null ? null : new DashPathEffect(s.pointilles, s.phase));
    }
    public void setRenderingHint(Object cle, Object valeur) {
        if (cle != RenderingHints.KEY_INTERPOLATION) return;
        interpolation = valeur;
        photo.setFilterBitmap(valeur == RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }
    public Object getRenderingHint(Object cle) { return cle == RenderingHints.KEY_INTERPOLATION ? interpolation : null; }
    public Object getFontRenderContext() { return null; }

    /* ---------- Transformations ---------- */
    public AffineTransform getTransform() { return new AffineTransform(t); }
    public void setTransform(AffineTransform x) { t = new AffineTransform(x); bouge = true; }
    public void translate(double x, double y) { t.translate(x, y); bouge = true; }
    public void scale(double x, double y) { t.scale(x, y); bouge = true; }
    public void rotate(double a) { t.rotate(a); bouge = true; }

    public void rotate(double a, double x, double y) { t.translate(x, y); t.rotate(a); t.translate(-x, -y); bouge = true; }

    /* ---------- Découpe ---------- */
    public Shape getClip() { return decoupe; }
    public void setClip(Shape s) {
        c.restoreToCount(depart);
        depart = c.save();
        bouge = true;
        decoupe = null;
        if (s != null) remettre((Decoupe) s);
    }
    private void remettre(Decoupe d) { if (d.avant != null) remettre(d.avant); couper(d); }
    private void couper(Decoupe d) {
        c.setMatrix(DROITE);
        if (d.droite) c.clipRect(d.bords); else c.clipPath(d.chemin);
        bouge = true;
        decoupe = d;
    }
    public void clipRect(int x, int y, int l, int h) { clip(new Rectangle(x, y, l, h)); }
    public void clip(Shape s) {
        Path p = new Path(s.chemin());
        t.vers(matrice);
        p.transform(matrice);
        couper(new Decoupe(decoupe, p, s instanceof Rectangle2D && t.getShearX() == 0 && t.getShearY() == 0));
        bouge = true;
    }
    public boolean hitClip(int x, int y, int l, int h) {
        RectF r = new RectF(x, y, x + l, y + h);
        t.vers(matrice);
        matrice.mapRect(r);
        for (Decoupe d = decoupe; d != null; d = d.avant) if (!RectF.intersects(r, d.bords)) return false;
        return true;
    }

    /* ---------- Formes, textes et images ---------- */
    public void fill(Shape s) { tracer(s, fond); }
    public void draw(Shape s) { tracer(s, trait); }
    private void tracer(Shape s, android.graphics.Paint p) {
        preparer();
        if (s instanceof Rectangle2D r) { if (r.l > 0 && r.h > 0) c.drawRect((float) r.x, (float) r.y, (float) (r.x + r.l), (float) (r.y + r.h), p); }
        else if (s instanceof RoundRectangle2D r) c.drawRoundRect((float) r.x, (float) r.y, (float) (r.x + r.l), (float) (r.y + r.h), (float) r.rx, (float) r.ry, p);
        else if (s instanceof Ellipse2D e) c.drawOval((float) e.x, (float) e.y, (float) (e.x + e.l), (float) (e.y + e.h), p);
        else c.drawPath(s.chemin(), p);
    }
    /** Dans une image sans transparence, sans découpe ni agrandissement : on écrit dans ses pixels sans déranger la toile (les scènes peintes point par point). */
    private boolean direct() { return image != null && image.opaque() && decoupe == null && melange.mode == null && t.identite(); }
    private void remplir(int x, int y, int l, int h, int c, int a) {
        int large = image.getWidth(), x0 = Math.max(0, x), x1 = Math.min(large, x + l), y1 = Math.min(image.getHeight(), y + h);
        if (a == 0 || x0 >= x1) return;
        int[] q = image.pixels();
        int r = (c >> 16 & 255) * a, v = (c >> 8 & 255) * a, b = (c & 255) * a, reste = 255 - a;
        for (int j = Math.max(0, y); j < y1; j++) {
            if (a == 255) { java.util.Arrays.fill(q, j * large + x0, j * large + x1, c | 0xff000000); continue; }
            for (int i = j * large + x0, fin = j * large + x1; i < fin; i++) {
                int d = q[i];
                q[i] = 0xff000000 | (r + (d >> 16 & 255) * reste + 127) / 255 << 16 | (v + (d >> 8 & 255) * reste + 127) / 255 << 8 | (b + (d & 255) * reste + 127) / 255;
            }
        }
    }
    /** Un symbole de la couleur du moment, agrandi « taille » fois. */
    public void poser(Modele m, double x, double y, double taille) {
        preparer();
        float d = (float) (m.demi * taille);
        modele.setColor(fond.getColor());
        modele.setShader(fond.getShader());
        modele.setXfermode(fond.getXfermode());
        place.set((float) x - d, (float) y - d, (float) x + d, (float) y + d);
        c.drawBitmap(m.image, null, place, modele);
    }
    public void segment(double x, double y, double x2, double y2) { preparer(); c.drawLine((float) x, (float) y, (float) x2, (float) y2, trait); }
    /** Une ligne d'un pixel, comme en Java. */
    public void drawLine(int x, int y, int x2, int y2) { segment(x + 0.5, y + 0.5, x2 + 0.5, y2 + 0.5); }
    public void fillRect(int x, int y, int l, int h) {
        if (l <= 0 || h <= 0) return;
        if (peinture instanceof Color k && direct()) { remplir(x, y, l, h, k.argb, Math.round(k.getAlpha() * melange.alpha)); return; }
        preparer(); c.drawRect(x, y, x + l, y + h, fond);
    }
    public void drawString(String s, float x, float y) { preparer(); police.ecrire(c, s, x, y, fond); }
    public void drawImage(Image i, int x, int y, Object rien) {
        if (x == 0 && y == 0 && melange.alpha == 1 && i instanceof BufferedImage b && b.opaque() && b.getWidth() == largeurImage() && direct() && b.getHeight() == image.getHeight()) { image.copier(b); return; }
        drawImage(i, AffineTransform.getTranslateInstance(x, y), rien);
    }
    private int largeurImage() { return image == null ? 0 : image.getWidth(); }
    public void drawImage(Image i, int x, int y, int l, int h, Object rien) { BufferedImage b = (BufferedImage) i; drawImage(i, new AffineTransform((double) l / b.getWidth(), 0, 0, (double) h / b.getHeight(), x, y), rien); }
    public void drawImage(Image i, AffineTransform ou, Object rien) {
        preparer();
        AffineTransform m = new AffineTransform(t);
        m.concatenate(ou);
        m.vers(matrice);
        c.setMatrix(matrice);
        c.drawBitmap(((BufferedImage) i).bitmap(), 0, 0, photo);
        bouge = true;
    }
    /** Le morceau (sx1, sy1)-(sx2, sy2) de l'image, dans le rectangle (x1, y1)-(x2, y2). */
    public void drawImage(Image i, int x1, int y1, int x2, int y2, int sx1, int sy1, int sx2, int sy2, Object rien) {
        preparer();
        place.set(x1, y1, x2, y2);
        morceau.set(sx1, sy1, sx2, sy2);
        c.drawBitmap(((BufferedImage) i).bitmap(), morceau, place, photo);
    }
    public void dispose() { c.restoreToCount(depart); }
}
