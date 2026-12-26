package jeu.partie;

import android.graphics.*;
import android.os.Build;
import jeu.base.Monde;

/** Le disco et l'ivresse de Vertige, calculés par la carte graphique du téléphone (le processeur n'y arriverait pas) : mêmes formules, même image. */
public final class Lumieres {
    /** L'ivresse demande un programme de carte graphique, qui existe depuis Android 13 ; avant, Vertige s'en charge. */
    public static final boolean IVRESSE = Build.VERSION.SDK_INT >= 33;
    private static final Paint PEINTURE = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Object scene, vagues;                 // un RenderNode et un RuntimeShader (Android 13)

    /** Les lumières, par-dessus la partie ; la toile est à l'échelle du monde. */
    public static void disco(Canvas c, int niveau) {
        Vertige.Disco n = Vertige.DISCO[niveau];
        float l = (float) Monde.largeur, h = (float) Monde.HAUTEUR;
        double t = System.nanoTime() / 1e9 % 100000;
        // La salle : deux couleurs en travers
        PEINTURE.setColor(teinte(null, n.teinte()));
        PEINTURE.setShader(new LinearGradient(0, 0, l, h, teinte(Vertige.couleur(t * 40, 0.5), 1), teinte(Vertige.couleur(t * 40 + 150, 0.5), 1), Shader.TileMode.CLAMP));
        PEINTURE.setBlendMode(BlendMode.OVERLAY);
        c.drawRect(0, 0, l, h, PEINTURE);
        // Les faisceaux, moins forts en bas
        PEINTURE.setBlendMode(BlendMode.SCREEN);
        PEINTURE.setColor(Color.BLACK);
        Path p = new Path();
        float haut = 10 / (h + 10);
        for (int i = 0; i < n.faisceaux(); i++) {
            float[] couleur = Vertige.couleur(t * 60 + i * 60, 0.55);
            float x = l * (i + 0.5f) / n.faisceaux(), penche = (float) (Math.tan(Math.sin(t * 0.9 + i * 1.3) * 0.7) * h);
            p.rewind();
            p.moveTo(x + (penche - 45) * haut, 0); p.lineTo(x + (penche + 45) * haut, 0); p.lineTo(x + penche + 45, h); p.lineTo(x + penche - 45, h);
            p.close();
            PEINTURE.setShader(new LinearGradient(0, 0, 0, h, teinte(couleur, n.eclat()), teinte(couleur, n.eclat() * 0.2), Shader.TileMode.CLAMP));
            c.drawPath(p, PEINTURE);
        }
        PEINTURE.setShader(null);
        // Les taches de la boule tournent autour du milieu, plus larges loin d'elle
        for (int i = 0; i < n.taches(); i++) {
            double angle = i * 2.4 + t * 0.25, loin = Math.sqrt((i + 1.0) / n.taches());
            float r = (float) (3 + 6 * loin);
            PEINTURE.setColor(teinte(Vertige.couleur(i * 47, 0.65), 0.5));
            c.save();
            c.translate((float) (l / 2 + Math.cos(angle) * loin * l * 0.6), (float) (h / 2 + Math.sin(angle) * loin * h * 0.7));
            c.rotate((float) Math.toDegrees(angle));
            c.drawOval(-1.4f * r, -r, 1.4f * r, r, PEINTURE);
            c.restore();
        }
        if (n.sature() > 0) {
            PEINTURE.setBlendMode(BlendMode.SATURATION);
            PEINTURE.setColor(teinte(new float[] { 1, 0, 0 }, n.sature()));
            c.drawRect(0, 0, l, h, PEINTURE);
        }
        PEINTURE.setBlendMode(BlendMode.SRC_OVER);
    }
    private static int teinte(float[] c, double force) {
        int a = (int) Math.round(255 * force) << 24;
        return c == null ? a : a | Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
    }

    private static final String VAGUES = """
        uniform shader image;
        uniform float2 taille;
        uniform float2 tourne;       // cosinus et sinus
        uniform float2 ampleur;      // des vagues, en pixels : de côté, de haut en bas
        uniform float serre;
        uniform float4 ta;           // les avances des vagues, de haut en bas puis de côté
        uniform float4 tb;
        float onde(float x, float4 t) {
            return (sin(x - t.x) + sin(x * 0.55 + t.y) + 0.6 * sin(x * 1.63 - t.z)) * (0.75 + 0.25 * sin(x * 0.31 - t.w)) / 1.7;
        }
        half4 main(float2 p) {
            float2 o = taille * float2(0.3, 0.5), q = p - o;      // on tourne près du perso
            float2 s = o + float2(tourne.x * q.x + tourne.y * q.y, tourne.x * q.y - tourne.y * q.x);
            if (s.x < 0 || s.y < 0 || s.x >= taille.x || s.y >= taille.y) return image.eval(p);
            s.x = clamp(s.x - ampleur.x * onde(s.y / taille.y * serre * 0.7, tb), 0.5, taille.x - 0.5);
            s.y = clamp(s.y - ampleur.y * onde(s.x / taille.x * serre, ta), 0.5, taille.y - 0.5);
            return image.eval(s);
        }""";
    /** La toile où dessiner la partie (l × h pixels), avant de la faire tanguer. */
    @android.annotation.TargetApi(33) public Canvas toile(int l, int h) {
        if (scene == null) scene = new RenderNode("partie");
        RenderNode r = (RenderNode) scene;
        r.setPosition(0, 0, l, h);
        return r.beginRecording(l, h);
    }
    /** La pose sur l'écran, penchée et ondulée ; echelle : pixels par unité du monde. */
    @android.annotation.TargetApi(33) public void tanguer(Canvas ecran, int l, int h, double echelle, int niveau) {
        RenderNode r = (RenderNode) scene;
        r.endRecording();
        if (vagues == null) vagues = new RuntimeShader(VAGUES);
        RuntimeShader v = (RuntimeShader) vagues;
        Vertige.Ivresse n = Vertige.IVRESSE[niveau];
        double t = System.nanoTime() / 1e9 % 100000, u = t * 0.9 + 50, angle = Math.toRadians(n.angle()) * (Math.sin(t * 0.7) + Math.sin(t * 1.13 + 2)) / 2;
        v.setFloatUniform("taille", l, h);
        v.setFloatUniform("tourne", (float) Math.cos(angle), (float) Math.sin(angle));
        v.setFloatUniform("ampleur", (float) (n.cote() * echelle), (float) (n.vague() * echelle));
        v.setFloatUniform("serre", (float) n.serre());
        v.setFloatUniform("ta", avances(t));
        v.setFloatUniform("tb", avances(u));
        r.setRenderEffect(RenderEffect.createRuntimeShaderEffect(v, "image"));
        ecran.drawRenderNode(r);
    }
    private static float[] avances(double t) { return new float[] { tour(t * 0.8), tour(t * 0.47 + 2), tour(t * 1.23 - 4), tour(t * 0.29) }; }
    private static float tour(double a) { return (float) (a % (2 * Math.PI)); }
}
