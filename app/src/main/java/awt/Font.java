package awt;

import android.content.res.AssetManager;
import android.graphics.Paint;
import android.graphics.Typeface;
import awt.font.TextAttribute;
import awt.geom.Rectangle2D;
import java.util.Map;
import java.util.Objects;

/** Une police : sa famille, sa taille, son style et l'écart entre ses lettres. */
public final class Font {
    public static final int PLAIN = 0, BOLD = 1, ITALIC = 2;
    public static final String SANS_SERIF = "SansSerif";
    /** Sous Windows, « Monospaced » est du Courier New : chaque lettre avance de 0,6 fois la taille. On garde exactement cette mesure. */
    private static final double AVANCE = 0.6001;
    private static Typeface machine = Typeface.MONOSPACE;
    private static float largeurMachine = 1;

    /** Charge la police « machine à écrire » de l'appli (Cutive Mono). */
    public static void charger(AssetManager assets) {
        machine = Typeface.createFromAsset(assets, "CutiveMono.ttf");
        Paint p = new Paint();
        p.setTypeface(machine);
        p.setTextSize(1000);
        largeurMachine = (float) (AVANCE * 1000 / p.measureText("0"));
    }

    private final String famille;
    private final int style;
    private final float taille, ecart;       // écart : en parts de la taille
    private final float bord, manque;        // ce qu'Android met avant la première lettre, et ce qu'il oublie après la dernière
    private final int hache;
    private final Paint pinceau = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);

    public Font(String famille, int style, int taille) { this(famille, style, taille, 0); }
    private Font(String famille, int style, float taille, float ecart) {
        this.famille = famille; this.style = style; this.taille = taille; this.ecart = ecart;
        boolean gras = (style & BOLD) != 0;
        if (famille.equals("Monospaced")) {
            pinceau.setTypeface(machine);
            pinceau.setTextScaleX(largeurMachine);
            pinceau.setFakeBoldText(gras);
        } else pinceau.setTypeface(Typeface.create(famille.equals(SANS_SERIF) ? Typeface.SANS_SERIF : Typeface.MONOSPACE, gras ? Typeface.BOLD : Typeface.NORMAL));
        if ((style & ITALIC) != 0) pinceau.setTextSkewX(-0.21f);
        pinceau.setTextSize(taille);
        hache = Objects.hash(famille, style, taille, ecart);
        if (ecart == 0) { bord = manque = 0; return; }
        // Java met l'écart après chaque lettre ; Android, moitié avant et moitié après, et les plus récents rien aux deux bouts
        float seul = avance("0"), e = ecart * taille;
        pinceau.setLetterSpacing(ecart / pinceau.getTextScaleX());
        manque = 2 * (seul + e) - avance("00");
        bord = (e - manque) / 2;
    }
    public Font deriveFont(Map<TextAttribute, ?> a) {
        Object t = a.get(TextAttribute.SIZE), e = a.get(TextAttribute.TRACKING);
        return new Font(famille, style, t == null ? taille : (Float) t, e == null ? ecart : (Float) e);
    }
    public Font deriveFont(int style) { return new Font(famille, style, taille, ecart); }
    public float getSize2D() { return taille; }
    public boolean isBold() { return (style & BOLD) != 0; }

    /** Android colorie certains symboles comme des émojis : on lui demande leur version en texte. */
    static String enTexte(String t) {
        StringBuilder s = null;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if ("▶◀★☆✓✔✗➜↑↓←→".indexOf(c) >= 0) { if (s == null) s = new StringBuilder(t.substring(0, i)); s.append(c).append('\uFE0E'); }
            else if (s != null) s.append(c);
        }
        return s == null ? t : s.toString();
    }
    /** (measureText, lui, arrondit au-dessus.) */
    private float avance(String t) { return pinceau.getRunAdvance(t, 0, t.length(), 0, t.length(), false, t.length()); }
    public Rectangle2D getStringBounds(String t, Object contexte) { return new Rectangle2D.Double(0, -taille, avance(enTexte(t)) + manque, taille * 1.2); }
    void ecrire(android.graphics.Canvas c, String t, float x, float y, Paint couleur) {
        pinceau.setColor(couleur.getColor());
        pinceau.setShader(couleur.getShader());
        pinceau.setXfermode(couleur.getXfermode());
        c.drawText(enTexte(t), x - bord, y, pinceau);
    }
    @Override public boolean equals(Object o) { return o instanceof Font f && f.famille.equals(famille) && f.style == style && f.taille == taille && f.ecart == ecart; }
    @Override public int hashCode() { return hache; }
}
