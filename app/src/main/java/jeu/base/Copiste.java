package jeu.base;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.HardwareRenderer;
import android.graphics.PixelFormat;
import android.graphics.RenderNode;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import awt.Graphics2D;
import awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.function.Consumer;

/** Dessine la partie dans de petites images pendant qu'on joue, pour la revoir après.
 *  La partie dit seulement quoi dessiner ; c'est la carte graphique qui peint, et un fil à part qui l'attend et qui range :
 *  au processeur, ça prendrait trop de temps sur un petit téléphone. */
public final class Copiste {
    private static final int SCENES = 3;
    private static final int RATE = HardwareRenderer.SYNC_LOST_SURFACE_REWARD_IF_FOUND | HardwareRenderer.SYNC_CONTEXT_IS_STOPPED | HardwareRenderer.SYNC_FRAME_DROPPED;
    private final int l, h;
    private final Queue<RenderNode> libres = new ArrayDeque<>();
    private final Queue<BufferedImage> voulues = new ArrayDeque<>();      // dans l'ordre où la carte graphique les peint (seulement sur le fil)
    private final HandlerThread fil = new HandlerThread("revoir", Process.THREAD_PRIORITY_BACKGROUND);
    private final Handler aPart;
    private HardwareRenderer peintre;
    private ImageReader lecteur;
    private Bitmap grande;

    public Copiste(int l, int h) {
        this.l = l; this.h = h;
        for (int i = 0; i < SCENES; i++) { RenderNode n = new RenderNode("revoir" + i); n.setPosition(0, 0, l, h); libres.add(n); }
        fil.start();
        aPart = new Handler(fil.getLooper());
        aPart.post(() -> {
            lecteur = ImageReader.newInstance(l, h, PixelFormat.RGBA_8888, SCENES + 1);
            lecteur.setOnImageAvailableListener(this::ranger, aPart);
            peintre = new HardwareRenderer();
            peintre.setSurface(lecteur.getSurface());
        });
    }
    public boolean taille(int l, int h) { return this.l == l && this.h == h; }
    /** Peint dans cette image, un peu plus tard ; rend false s'il a pris trop de retard : on se passera de celle-ci. */
    public boolean peindre(BufferedImage vers, Consumer<Graphics2D> dessin) {
        RenderNode n;
        synchronized (libres) { n = libres.poll(); }
        if (n == null) return false;
        try { dessin.accept(new Graphics2D(n.beginRecording())); }
        finally { n.endRecording(); aPart.post(() -> envoyer(n, vers)); }
        return true;
    }
    private void envoyer(RenderNode n, BufferedImage vers) {
        peintre.setContentRoot(n);
        if ((peintre.createRenderRequest().syncAndDraw() & RATE) == 0) voulues.add(vers);
        synchronized (libres) { libres.add(n); }
    }
    private void ranger(ImageReader r) {
        try (Image i = r.acquireNextImage()) {
            BufferedImage vers = voulues.poll();
            if (i == null || vers == null) return;
            Image.Plane p = i.getPlanes()[0];
            int large = p.getRowStride() / p.getPixelStride();             // (les lignes sont parfois plus longues que l'image)
            if (grande == null || grande.getWidth() != large) grande = Bitmap.createBitmap(large, h, Bitmap.Config.ARGB_8888);
            grande.copyPixelsFromBuffer(p.getBuffer());
            new Canvas(vers.bitmap()).drawBitmap(grande, 0, 0, null);
        } catch (IllegalStateException e) { System.err.println("Revoir : " + e.getMessage()); }
    }
    public void fermer() {
        aPart.post(() -> {
            peintre.setContentRoot(null);
            peintre.destroy();
            lecteur.close();
            fil.quit();
        });
    }
}
