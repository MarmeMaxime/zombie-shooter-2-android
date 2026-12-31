package jeu;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.view.Choreographer;
import android.view.Surface;
import awt.*;
import awt.event.KeyEvent;
import awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import jeu.base.Confort;
import jeu.base.Langue;
import jeu.base.Monde;
import jeu.base.Photos;
import jeu.base.Playlist;
import jeu.base.Son;
import jeu.boutique.EcranCaisses;
import jeu.boutique.EcranPremium;
import jeu.boxe.Parfait;
import jeu.camp.Tente;
import jeu.campagne.Bebe;
import jeu.campagne.Campagne;
import jeu.campagne.EcranScene;
import jeu.commandes.Manette;
import jeu.commandes.ManetteAndroid;
import jeu.commandes.Tactile;
import jeu.ecrans.Console;
import jeu.ecrans.Ecran;
import jeu.ecrans.EcranBoxe;
import jeu.ecrans.EcranJeu;
import jeu.ecrans.EcranTitre;
import jeu.ecrans.EcranVestiaire;
import jeu.ecrans.FondMenu;
import jeu.ecrans.Menu;
import jeu.ecrans.MenuPrincipal;
import jeu.ecrans.QuoiDeNeuf;
import jeu.ecrans.SurCamp;
import jeu.ecrans.Ui;
import jeu.miseajour.MiseAJour;
import jeu.miseajour.PanneauMiseAJour;
import jeu.modes.Cauchemar;
import jeu.modes.Entrainement;
import jeu.partie.Conseils;
import jeu.partie.Lumieres;
import jeu.partie.Partie;
import jeu.partie.Vertige;
import jeu.persos.Joueur;
import jeu.persos.Perso;
import jeu.poker.Bourses;
import jeu.progression.Progres;
import jeu.progression.Sauvegarde;

/** La boucle de jeu du téléphone : lire les doigts, avancer, dessiner, recommencer. Elle a son propre fil d'exécution ;
 *  tout ce qui touche au jeu passe par faire(). */
public final class Fenetre {
    public final Ui ui = new Ui();
    public final Tactile tactile = new Tactile();
    public final ManetteAndroid source;
    public FondMenu fond;
    public Perso perso;
    public boolean hardcore;
    public volatile Appli appli;
    private final Vertige vertige = new Vertige();
    private final Lumieres lumieres = new Lumieres();
    private final Manette manette;
    private Ecran ecran;
    private final Handler fil;
    private Choreographer rythme;                  // appelle image() à chaque rafraîchissement de l'écran
    private final Object verrou = new Object();     // on ne dessine pas dans une surface qu'Android est en train de reprendre
    private Surface surface;
    private int largeur, hauteur, clavier;
    private volatile boolean visible;
    private boolean prevu;
    private long dernier, finJeu;                  // finJeu : la dernière image où l'on jouait
    private int rates;
    private long geste;                            // la dernière fois qu'un doigt ou une touche a servi
    public int images;

    public Fenetre(ManetteAndroid source) {
        this.source = source;
        manette = new Manette(source);
        HandlerThread t = new HandlerThread("jeu", Process.THREAD_PRIORITY_DISPLAY);
        t.start();
        fil = new Handler(t.getLooper());
        fil.post(() -> {
            rythme = Choreographer.getInstance();
            Sauvegarde.charger();
            Sauvegarde.point("Lancement du jeu");
            Son.demarrer();
            relire();
            fond = new FondMenu();
            ecran = new EcranTitre(this);
            QuoiDeNeuf.noter();
            Son.ambiance("menu");
            prevoir();
        });
    }

    public Ecran ecran() { return ecran; }
    /** Les règles de la prochaine partie : normal, hardcore ou cafe. */
    public String regles() { return Vertige.sousCafe() ? "cafe" : hardcore ? "hardcore" : "normal"; }
    /** Reprend les réglages de la sauvegarde (au lancement, et après un import). */
    public void relire() {
        Campagne.migrer();
        Tente.migrer();
        Bourses.rendre();                                // on avait fermé le jeu assis à la table
        Langue.debloque = id -> Arrays.stream(Perso.values()).anyMatch(q -> q.id.equals(id) && Campagne.debloque(q));
        Langue.choisir(Sauvegarde.lire("langue", "fr"));
        String nom = Sauvegarde.lire("perso", "SOLDAT");
        perso = Perso.SOLDAT;
        for (Perso q : Perso.values()) if (q.name().equals(nom) && Campagne.debloque(q)) perso = q;
        hardcore = Boolean.parseBoolean(Sauvegarde.lire("hardcore", "false"));
        Son.actif = Boolean.parseBoolean(Sauvegarde.lire("son", "true"));
        Son.volumeMusique = Sauvegarde.nombre("volume.musique", 80) / 100.0;
        Son.volumeEffets = Sauvegarde.nombre("volume.effets", 80) / 100.0;
        Playlist.eurobeat(Sauvegarde.lire("musique.hardcore", "").equals("eurobeat"));
        Playlist.lire(Sauvegarde.lire("musique.jukebox", ""));
        Son.choixChange();
        Joueur.tirAuto = Boolean.parseBoolean(Sauvegarde.lire("tirAuto", "true"));   // (au doigt, rester appuyé suffit, sauf si on préfère l'autre façon)
        Manette.vibrations = Boolean.parseBoolean(Sauvegarde.lire("vibrations", "true"));
        MiseAJour.actives = Boolean.parseBoolean(Sauvegarde.lire("maj", "true"));
        Conseils.actifs = Boolean.parseBoolean(Sauvegarde.lire("conseils", "true"));
        Confort.reduit = Boolean.parseBoolean(Sauvegarde.lire("confort", "false"));
        tactile.relire();
    }
    public void choisirFichier(boolean ouvrir, String nom, Consumer<Path> suite) { Appli a = appli; if (a != null) a.choisirFichier(ouvrir, nom, suite); }

    /* ---------- Navigation ---------- */
    public void montrer(Ecran e) {
        if (e instanceof Console != ecran instanceof Console && appli != null) appli.clavier(e instanceof Console);
        ecran = e;
        geste = System.nanoTime();
        ui.changerEcran();
        if (e instanceof MenuPrincipal) { Son.ambiance("menu"); if (Cauchemar.ouvrir()) Progres.annoncer("🌙 Nouveau mode de jeu : CAUCHEMAR"); }
        if (!(e instanceof EcranJeu || e instanceof EcranScene) && e.dessous() == null) EcranJeu.oublier();
    }
    public void jouer(boolean vagues) { montrer(new EcranJeu(this, vagues)); }
    public void entrainer() { montrer(new EcranJeu(this, new Entrainement())); }
    public void choisir(Perso p) { perso = p; Sauvegarde.ecrire("perso", p.name()); }
    /** Normal ou hardcore : l'un comme l'autre retire la difficulté Bébé. */
    public void difficulte(boolean h) { Bebe.choisir(false); hardcore = h; Sauvegarde.ecrire("hardcore", h); }
    /** Ouvre cette page dans le navigateur du téléphone. */
    public void ouvrirPage(String adresse) { Appli a = appli; if (a != null) a.ouvrirPage(adresse); }
    /** Montre cette photo dans la galerie ; « rate » si aucune appli ne sait le faire. */
    public void ouvrirPhoto(String nom, Runnable rate) { Appli a = appli; if (a != null) a.ouvrirPhoto(nom, () -> faire(rate)); }
    public void partagerErreurs() { Appli a = appli; if (a != null) a.partagerErreurs(); }
    /** Rend la main au téléphone ; le jeu reste prêt derrière. */
    public void quitter() { Sauvegarde.sauver(); Appli a = appli; if (a != null) a.runOnUiThread(() -> a.moveTaskToBack(true)); }
    /** Le geste ou le bouton « retour » du téléphone. */
    public void reculer() { faire(() -> { if (ecran instanceof EcranTitre) quitter(); else ecran.retour(); }); }

    /* ---------- Ce que dit le téléphone ---------- */
    /** Fait ceci sur le fil du jeu, entre deux images. */
    public void faire(Runnable r) { fil.post(() -> { if (ecran != null) try { r.run(); } catch (RuntimeException | StackOverflowError e) { panne(e); } }); }
    public void marges(int bord, int clavier) { fil.post(() -> { ui.marge(bord); this.clavier = clavier; }); }
    public void surface(Surface s, int l, int h) {
        synchronized (verrou) { surface = s; largeur = l; hauteur = h; }
        fil.post(this::prevoir);
    }
    /** L'appli passe devant ou derrière : derrière, la partie se met en pause et tout est écrit avant qu'Android ne puisse la fermer. */
    public void visible(boolean oui) {
        visible = oui;
        if (oui) { faire(() -> { EcranJeu j = partie(); if (j != null) j.rouvrir(); }); fil.post(this::prevoir); return; }
        CountDownLatch fini = new CountDownLatch(1);
        faire(() -> {
            tactile.oublier();
            ui.annuler();
            ecran.perdreFocus();
            EcranJeu j = partie();
            if (j != null) j.fermer();
            Sauvegarde.sauver();
        });
        fil.post(fini::countDown);
        try { fini.await(800, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** La partie en cours, même sous les options (null : il n'y en a pas). */
    private EcranJeu partie() {
        Ecran e = ecran;
        while (e.dessous() != null) e = e.dessous();
        return e instanceof EcranJeu j ? j : null;
    }

    public void poser(int id, float x, float y, long t) {
        geste = System.nanoTime();
        Manette.sert = false;
        if (ecran instanceof EcranTitre e) { e.touche(0, true); return; }
        if (ecran instanceof EcranJeu j && j.jouable() && !ui.vise(x, y)) { tactile.poser(j, id, x, y); return; }
        if (System.nanoTime() - finJeu < 1e9 * (ecran instanceof EcranJeu j ? j.attente() : 0.6) && !(ecran instanceof EcranJeu j && j.jouable())) return;   // il tirait encore : ce doigt n'était pas pour le menu qui vient de s'ouvrir
        ui.poser(id, x, y, t);
    }
    public void bouger(int id, float x, float y, long t) { geste = System.nanoTime(); if (!tactile.bouger(id, x, y)) ui.bouger(id, x, y, t); }
    public void lever(int id, float x, float y, long t) {
        geste = System.nanoTime();
        int fleche = ecran instanceof EcranBoxe ? ui.fleche(id, x, y) : 0;
        if (fleche != 0) { ui.annuler(); Parfait.geste(fleche); return; }      // (glisser sur un bouton ne le presse pas)
        if (!tactile.lever(id) && !ui.lever(id, x, y, t)) ecran.clic(ui.x(x), ui.y(y));
    }
    public void annuler() { tactile.oublier(); ui.annuler(); }

    /** Un clavier branché, ou la touche Entrée de celui de l'écran. */
    public void touche(int code, boolean appui) {
        geste = System.nanoTime();
        if (appui) Manette.sert = false;
        if (appui && Parfait.code(code)) return;
        if (ecran.touche(code, appui) || !appui) return;
        switch (code) {
            case KeyEvent.VK_ESCAPE -> ecran.retour();
            case KeyEvent.VK_UP -> ui.deplacer(0, -1);
            case KeyEvent.VK_DOWN -> ui.deplacer(0, 1);
            case KeyEvent.VK_LEFT -> ui.deplacer(-1, 0);
            case KeyEvent.VK_RIGHT -> ui.deplacer(1, 0);
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> ui.valider();
            default -> { }
        }
    }

    /* ---------- La boucle ---------- */
    private void prevoir() {
        if (prevu || !visible || surface == null || ecran == null) return;
        prevu = true;
        rythme.postFrameCallback(this::image);
    }
    private void image(long maintenant) {
        prevu = false;
        if (!visible) return;
        prevoir();
        if (photo) return;                          // l'image sans l'interface reste là, le temps d'être copiée
        if (maintenant - dernier < PAUSE && auRepos(maintenant)) return;
        double dt = Monde.borner((maintenant - dernier) / 1e9, 0, Partie.DT_MAX);
        dernier = maintenant;
        try {
            manette.maj(this, true);
            synchronized (verrou) {
                if (surface == null || !surface.isValid() || largeur < 10) return;
                android.graphics.Canvas c = surface.lockHardwareCanvas();
                Graphics2D g = new Graphics2D(c);
                try { peindre(g, largeur, hauteur, dt); } finally { g.dispose(); surface.unlockCanvasAndPost(c); }
                if (nue) copier();
            }
            rates = 0;
            if (++images == 3) fond.preparer();      // le titre est affiché : rien ne bouge encore sous le doigt
            if (images == 120) MiseAJour.demarrer(this::faire);
        } catch (RuntimeException | StackOverflowError e) { panne(e); }
    }
    /** Une photo de l'écran tel qu'il est, sans rien de l'interface. */
    public void photographier() { nue = true; }
    private boolean nue, photo;                    // la prochaine image se dessine sans l'interface ; elle est en train d'être copiée
    private void copier() {
        nue = false;
        photo = true;
        Appli a = appli;
        Photos.prendre(surface, largeur, hauteur, a == null ? null : a.getContentResolver(), fil, () -> photo = false, Progres::annoncerVite);
    }
    /** Une scène animée, dans la galerie elle aussi. */
    public void garder(List<BufferedImage> scene, List<Integer> durees) {
        Appli a = appli;
        Photos.garder(a == null ? null : a.getContentResolver(), scene, durees, fil, Progres::annoncerVite);
    }
    private static final long PAUSE = 28_000_000L;
    /** Rien ne presse : une page qu'on lit se redessine 30 fois par seconde, et la batterie dit merci. Au moindre doigt, on repart au rythme de l'écran. */
    private boolean auRepos(long maintenant) {
        double calme = (maintenant - geste) / 1e9;
        if (ecran instanceof EcranJeu j) return !j.jouable() && calme > 2;
        if (ecran instanceof SurCamp) return calme > 20;      // le camp vit : on attend d'être sûr que personne ne regarde
        return calme > 2 && !(ecran instanceof EcranScene || ecran instanceof EcranCaisses || ecran instanceof EcranPremium);
    }
    /** Plutôt que de fermer l'appli : on note l'erreur, et on revient au menu. */
    private void panne(Throwable e) {
        Sauvegarde.noter(e);
        if (++rates > 5) throw new IllegalStateException(e);
        Son.pause(false);
        tactile.oublier();
        Progres.annoncer("Oups, une erreur : retour au menu.");
        montrer(new MenuPrincipal(this));
    }

    public void peindre(Graphics2D g, int l, int h, double dt) {
        // Le monde fait 400 de haut et au moins 600 de large : sur un écran trop carré (ou trop long), des bandes noires
        int terrain = nue ? l : l - (int) Math.round(ecran.reserve() * Ui.echelle(l, h));   // (au mode Cauchemar, une barre prend la droite)
        double echelle = Math.min(h / Monde.HAUTEUR, terrain / 600.0), large = Math.min(terrain, Monde.HAUTEUR * echelle * 2.55), cote = (terrain - large) / 2;
        Monde.regler(large / echelle);
        if (ecran instanceof EcranJeu j) { tactile.maj(j, echelle, dt); if (j.jouable()) finJeu = System.nanoTime(); }
        double bande = (h - Monde.HAUTEUR * echelle) / 2;
        var origine = g.getTransform();
        double tx = 0, ty = 0;
        if (ecran instanceof EcranJeu j) { tx = j.tremblementX(); ty = j.tremblementY(); }
        if (cote > 0 || bande > 0 || terrain < l || tx != 0 || ty != 0 || !(ecran instanceof EcranJeu)) {   // (sinon, le décor couvre déjà tout)
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, l, h);
        }
        g.clip(new Rectangle((int) cote, (int) bande, (int) Math.ceil(large), (int) Math.ceil(h - 2 * bande)));
        g.translate(cote + tx * echelle, bande + ty * echelle);
        fond(g, echelle, large, dt);
        g.setTransform(origine);
        g.setClip(null);
        g.setComposite(AlphaComposite.SrcOver);
        if (nue) return;
        // La console monte juste au-dessus du clavier de l'écran
        ui.commencer(g, l, h, dt, ecran instanceof Console && clavier > 0 ? Math.max(0, clavier - 0.14 * h) : 0, ecran instanceof EcranVestiaire);
        ecran.dessiner(ui);
        if (ecran instanceof MenuPrincipal) PanneauMiseAJour.dessiner(ui, this);
        if (ecran instanceof EcranJeu j) tactile.dessiner(j, ui);
        ui.annonce(dt, ecran instanceof EcranJeu j ? j.sousLaBarre() : 0);
        g.setTransform(origine);
    }
    /** Le décor et ce qui y vit ; sous café ou ivre, les couleurs tournent et l'image tangue. */
    private void fond(Graphics2D g, double echelle, double large, double dt) {
        Partie p = ecran instanceof EcranJeu j ? j.partie() : null;
        int disco = p != null ? Vertige.disco(p) : ecran instanceof Menu && Vertige.sousCafe() ? 1 : 0, ivresse = p != null ? Vertige.ivresse(p) : 0;
        if (ivresse == 0) {
            g.scale(echelle, echelle);
            ecran.dessinerFond(g, dt);
            if (disco > 0) Lumieres.disco(g.toile(), disco);
        } else if (Lumieres.IVRESSE) {
            int lp = (int) Math.ceil(large), hp = (int) Math.ceil(Monde.HAUTEUR * echelle);
            Graphics2D t = new Graphics2D(lumieres.toile(lp, hp));
            t.scale(echelle, echelle);
            ecran.dessinerFond(t, dt);
            if (disco > 0) Lumieres.disco(t.toile(), disco);
            t.dispose();
            lumieres.tanguer(g.toile(), lp, hp, echelle, ivresse);
        }
        else {   // les vieux Android : on dessine à part (400 pixels de haut : la taille du monde), puis on fait tanguer l'image
            double k = Math.min(1, 1 / echelle), e = echelle * k;
            var toile = vertige.toile((int) Math.ceil(large * k), (int) Math.ceil(Monde.HAUTEUR * e));
            Graphics2D t = toile.createGraphics();
            t.scale(e, e);
            ecran.dessinerFond(t, dt);
            t.dispose();
            g.scale(1 / k, 1 / k);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(vertige.appliquer(e, disco, ivresse), 0, 0, null);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        }
    }
}
