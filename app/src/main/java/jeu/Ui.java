package jeu;

import static jeu.Dessin.*;
import awt.*;
import awt.event.KeyEvent;
import awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;

/** L'interface, aux mesures de la feuille de style de la version web (pensée pour 800×400, puis agrandie).
 *  Version téléphone de la classe du même nom : un bouton s'enfonce sous le doigt et agit quand on le lâche, une liste se fait glisser,
 *  et un doigt posé un peu à côté compte quand même. Une manette ou un clavier marchent aussi. */
final class Ui {
    /** CONTOUR : transparent bordé de blanc ; CHOISI : l'option active, rouge ; PLEIN : l'action principale, rouge et en gras ;
     *  DISCRET : gris, à côté d'un autre ; DORE : ce que propose le Sergent. */
    enum Style { CONTOUR, CHOISI, PLEIN, DISCRET, DORE }
    private record Bouton(Boite zone, Runnable action, DoubleConsumer reglage, double valeur, boolean actif, Boite masque) { }

    static final String ROUGE = "#ff3333", OR = "#ffd23c", BLANC = "#ffffff", GRIS = "#bbbbbb";
    /** Un doigt vise moins bien qu'une souris : à cette distance d'un bouton, on l'a touché. */
    private static final double TOLERANCE = 14, BOUGE = 9;
    Graphics2D g;
    private AffineTransform origine;
    double l = 800, h = 400;
    private double dt, marge, montee;             // marge : ce que cache la caméra, de chaque côté ; montee : de combien l'interface monte (pour le clavier)
    private int margePixels;
    private double echelle = 1, reduction = 1, sourisX = -1, sourisY = -1;
    private List<Bouton> boutons = new ArrayList<>();
    private int focus = -1, parDefaut, glisse = -1;
    // Le doigt : lequel, le bouton qu'il tient, d'où il est parti
    private int doigt = -1, presse = -1, dernierPresse = -1;
    private double departX, departY;
    private boolean pret;             // le bouton tenu marchait déjà quand le doigt s'est posé
    private boolean defilant, collant;            // collant : le dernier bouton touché reste survolé (le vestiaire)
    private double aDefiler, vitesse;             // la liste : ce que le doigt vient de tirer, et son élan
    private long quand;
    private boolean clavier;          // le focus ne se voit que si on navigue au clavier
    private Boite masque;             // la partie visible de la liste en cours (null hors des listes)
    private int debutListe;
    private Boite zoneListe;          // celle de l'image affichée (null : rien à faire défiler)
    private boolean suivre;           // on vient de bouger au clavier : la liste doit montrer le bouton choisi

    void marge(int pixels) { margePixels = pixels; }
    double marge() { return marge; }
    /** Le bord droit, sans ce que cache la caméra. */
    double bord() { return l - marge; }
    double echelle() { return echelle; }
    /** Le doigt, aux mesures de la carte affichée (même rétrécie). */
    double doigtX() { return cx() + (sourisX - cx()) / reduction; }
    double doigtY() { return cy() + (sourisY - cy()) / reduction; }
    /** On joue aux flèches, pas au doigt. */
    boolean auClavier() { return clavier; }
    double x(float pixels) { return pixels / echelle; }
    double y(float pixels) { return (pixels + montee) / echelle; }

    void commencer(Graphics2D g, int largeurEcran, int hauteurEcran, double dt, double montee, boolean collant) {
        this.g = g; this.dt = dt; this.montee = montee; this.collant = collant;
        echelle = Math.max(0.5, Math.min(hauteurEcran / 400.0, largeurEcran / 800.0));
        l = largeurEcran / echelle;
        h = hauteurEcran / echelle;
        marge = margePixels / echelle;
        reduction = 1;
        masque = zoneListe = null;
        g.translate(0, -montee);
        g.scale(echelle, echelle);
        origine = g.getTransform();
        boutons = new ArrayList<>();
    }
    void changerEcran() { focus = -1; parDefaut = 0; annuler(); dernierPresse = -1; zoneListe = null; suivre = false; boutons = new ArrayList<>(); }
    double cx() { return l / 2; }
    double cy() { return h / 2; }

    /* ---------- Le doigt ---------- */
    void annuler() { doigt = presse = glisse = -1; defilant = false; aDefiler = vitesse = 0; }
    /** Y a-t-il un bouton sous ce doigt ? */
    boolean vise(float px, float py) { sourisX = x(px); sourisY = y(py); return vise() >= 0; }
    void poser(int id, float px, float py, long t) {
        if (doigt >= 0) return;                    // un seul doigt à la fois dans les menus
        doigt = id;
        clavier = defilant = false;
        sourisX = departX = x(px); sourisY = departY = y(py);
        quand = t;
        vitesse = aDefiler = 0;
        presse = dernierPresse = vise();
        pret = presse >= 0 && boutons.get(presse).actif;
        if (presse >= 0 && boutons.get(presse).reglage != null && boutons.get(presse).masque == null) { glisse = presse; glisser(); }
    }
    void bouger(int id, float px, float py, long t) {
        if (id != doigt) return;
        double avant = sourisY;
        sourisX = x(px); sourisY = y(py);
        double dx = Math.abs(sourisX - departX), dy = Math.abs(sourisY - departY);
        if (glisse >= 0) { glisser(); return; }
        if (!defilant && presse >= 0 && presse < boutons.size() && boutons.get(presse).reglage != null && dx > BOUGE && dx > dy) { glisse = presse; glisser(); return; }
        if (!defilant && dy > BOUGE && zoneListe != null && departX >= zoneListe.x() - 20 && departX < zoneListe.x() + zoneListe.l() + 20 && departY >= zoneListe.y() && departY < zoneListe.y() + zoneListe.h()) {
            defilant = true;
            presse = dernierPresse = -1;
            avant = departY + BOUGE * Math.signum(sourisY - departY);
        }
        if (!defilant) return;
        aDefiler += avant - sourisY;
        if (t > quand) { vitesse = 0.6 * vitesse + 0.4 * (avant - sourisY) * 1000 / (t - quand); quand = t; }
    }
    /** Rend false si le doigt a juste touché l'écran, à côté de tous les boutons. */
    boolean lever(int id, float px, float py, long t) {
        if (id != doigt) return true;
        bouger(id, px, py, t);
        int i = presse;
        boolean tape = !defilant && glisse < 0, court = Math.hypot(sourisX - departX, sourisY - departY) < 14;
        doigt = presse = glisse = -1;
        if (defilant && t - quand > 80) vitesse = 0;   // il s'était arrêté avant de se lever
        defilant = false;
        if (!tape) return true;
        if (i < 0 || i >= boutons.size()) return !court;
        Bouton b = boutons.get(i);
        if (!pret || distance(b) > TOLERANCE) return true;      // il a glissé ailleurs : on a changé d'avis
        focus = i;
        if (b.reglage != null) regler(b, (sourisX - b.zone.x()) / b.zone.l()); else presser(b);
        return true;
    }
    /** La flèche que ce doigt vient de tracer d'un grand geste, ou 0. */
    int fleche(int id, float px, float py) {
        double dx = x(px) - departX, dy = y(py) - departY;
        if (id != doigt || Math.hypot(dx, dy) < 30) return 0;
        return Math.abs(dx) > Math.abs(dy) ? dx < 0 ? KeyEvent.VK_LEFT : KeyEvent.VK_RIGHT : dy < 0 ? KeyEvent.VK_UP : KeyEvent.VK_DOWN;
    }
    private void glisser() { if (glisse < boutons.size()) { Bouton b = boutons.get(glisse); regler(b, (sourisX - b.zone.x()) / b.zone.l()); } }
    /** Le bouton touché : celui sous le doigt (le dernier dessiné est dessus), sinon le plus proche. */
    private int vise() {
        int fond = -1, proche = -1;
        double mieux = TOLERANCE;
        for (int i = boutons.size() - 1; i >= 0; i--) {
            Bouton b = boutons.get(i);
            if (b.masque != null && !sous(b.masque)) continue;
            boolean utile = b.action != null || b.reglage != null;
            double d = distance(b);
            if (d == 0) { if (utile) return i; if (fond < 0) fond = i; }
            else if (utile && b.actif && d < mieux) { mieux = d; proche = i; }
        }
        return proche >= 0 ? proche : fond;
    }
    /** Du doigt au bord du bouton (0 : dessus). */
    private double distance(Bouton b) {
        double x = Math.max(0, Math.max(b.zone.x() - sourisX, sourisX - b.zone.x() - b.zone.l())), y = Math.max(0, Math.max(b.zone.y() - sourisY, sourisY - b.zone.y() - b.zone.h()));
        return Math.hypot(x, y);
    }

    /* ---------- Clavier et manette ---------- */
    private static void regler(Bouton b, double v) { b.reglage.accept(Math.round(Monde.borner(v, 0, 1) * 20) / 20.0); }
    private boolean sous(Boite b) { return sourisX >= b.x() && sourisX < b.x() + b.l() && sourisY >= b.y() && sourisY < b.y() + b.h(); }
    private int choisi() { return focus >= 0 && focus < boutons.size() ? focus : parDefaut; }
    void valider() { if (choisi() < boutons.size()) presser(boutons.get(choisi())); }
    private void presser(Bouton b) {
        if (!b.actif || b.action == null) return;
        Son.effet("bouton");
        b.action.run();
    }
    /** Va au bouton le plus proche dans cette direction (la première flèche montre juste où on est). */
    void deplacer(int dx, int dy) {
        boolean montrer = !clavier;
        clavier = suivre = true;
        focus = choisi();
        if (montrer || focus >= boutons.size()) return;
        Bouton actuel = boutons.get(focus);
        if (dx != 0 && actuel.reglage != null) { regler(actuel, actuel.valeur + dx * 0.05); return; }
        Boite de = actuel.zone;
        double meilleur = Double.MAX_VALUE;
        for (int i = 0, depart = focus; i < boutons.size(); i++) {
            Boite b = boutons.get(i).zone;
            if (i == depart) continue;
            double ex = b.x() + b.l() / 2 - de.x() - de.l() / 2, ey = b.y() + b.h() / 2 - de.y() - de.h() / 2;
            // Distances de bord à bord, dans la direction demandée puis sur le côté (nulle s'ils sont en face)
            double bordX = Math.abs(ex) - (b.l() + de.l()) / 2, bordY = Math.abs(ey) - (b.h() + de.h()) / 2;
            double devant = dx != 0 ? bordX : bordY, cote = Math.max(0, dx != 0 ? bordY : bordX);
            if (ex * dx + ey * dy > 0 && devant >= -0.01 && devant + cote * 2 < meilleur) { meilleur = devant + cote * 2; focus = i; }
        }
    }

    /* ---------- Textes et émojis ---------- */
    void texte(String t, double x, double y, double taille, boolean gras, String c) { Dessin.texte(g, t, x, y, police(taille, gras, 0), c, 0, null); }
    void gauche(String t, double x, double y, double taille, boolean gras, String c) { Dessin.texte(g, t, x, y, police(taille, gras, 0), c, -1, null); }
    void droite(String t, double x, double y, double taille, boolean gras, String c) { Dessin.texte(g, t, x, y, police(taille, gras, 0), c, 1, null); }
    /** Une ligne centrée faite de plusieurs couleurs : texte, couleur, texte, couleur… */
    void morceaux(double x, double y, double taille, boolean gras, String... m) {
        double total = 0;
        for (int i = 0; i < m.length; i += 2) total += largeur(g, m[i], police(taille, gras, 0));
        x -= total / 2;
        for (int i = 0; i < m.length; i += 2) { gauche(m[i], x, y, taille, gras, m[i + 1]); x += largeur(g, m[i], police(taille, gras, 0)); }
    }
    /** Un émoji centré, de la taille d'un texte. Java ne les dessine pas en couleur : ce sont des images. */
    void emoji(String nom, double x, double y, double taille) {
        Dessin.emoji(g, nom, x, y, taille);
    }

    /* ---------- Fonds et cartes ---------- */
    void voile(int r, int v, int b, double opacite) { g.setColor(new Color(r, v, b, (int) (opacite * 255))); rect(g, 0, 0, l, h); }
    /** Un voile plus sombre sur les bords qu'au centre. */
    void vignette(Color centre, Color bord, double fin) {
        double r2 = Math.sqrt(2);
        AffineTransform ellipse = AffineTransform.getTranslateInstance(cx(), cy());
        ellipse.scale(cx() * r2, cy() * r2);
        g.setPaint(new RadialGradientPaint(1, new float[] { 0, (float) fin }, new Color[] { centre, bord }, ellipse));   // (la carte graphique la calcule)
        rect(g, 0, 0, l, h);
    }

    double carte(double largeur, double hauteur, String titre, double yTitre) { return carte(largeur, hauteur, titre, yTitre, 24, ROUGE, ROUGE, "#333333"); }
    /** La carte sombre, centrée, avec son titre souligné ; trop haute pour l'écran, elle rétrécit. Rend son y. */
    double carte(double largeur, double hauteur, String titre, double yTitre, double taille, String bord, String couleurTitre, String souligne) {
        double x = cx() - largeur / 2, y = cy() - hauteur / 2;
        if (hauteur > h * 0.96) {
            reduction = h * 0.96 / hauteur;
            g.translate(cx(), cy()); g.scale(reduction, reduction); g.translate(-cx(), -cy());
        }
        for (int i = 10; i > 0; i--) { alpha(g, 0.07); arrondi(g, x - i * 2, y + 10 - i * 2, largeur + i * 4, hauteur + i * 4, i * 2, "#000000"); }
        alpha(g, 1);
        rect(g, x, y, largeur, hauteur, "#444444");
        rect(g, x + 2, y + 4, largeur - 4, hauteur - 6, "#1a1a1a");
        rect(g, x, y, largeur, 4, bord);
        Dessin.texte(g, titre, cx(), y + yTitre, police(taille, true, 2), couleurTitre, 0, null);
        double marge = largeur == 640 ? 20 : largeur >= 720 ? 22 : 32;
        rect(g, x + marge, y + yTitre + taille * 0.65, largeur - 2 * marge, 1, souligne);
        return y;
    }

    /* ---------- Boutons ---------- */
    /** Une zone cliquable, à dessiner par l'appelant ; rend true si elle est survolée (ou choisie au clavier). */
    boolean zone(double x, double y, double largeur, double hauteur, boolean actif, Runnable action) { return ajouter(x, y, largeur, hauteur, action, null, 0, actif); }
    private boolean ajouter(double x, double y, double largeur, double hauteur, Runnable action, DoubleConsumer reglage, double valeur, boolean actif) {
        Boite b = new Boite(cx() + (x - cx()) * reduction, cy() + (y - cy()) * reduction, largeur * reduction, hauteur * reduction);
        boutons.add(new Bouton(b, action, reglage, valeur, actif, masque));
        int i = boutons.size() - 1;
        if (clavier) return choisi() == i;
        return actif && (doigt >= 0 ? i == presse && distance(boutons.get(i)) <= TOLERANCE : collant && i == dernierPresse);
    }
    /** Le prochain bouton est celui qu'Entrée actionne d'office. */
    void parDefaut() { parDefaut = boutons.size(); }

    /* ---------- Listes qui défilent ---------- */
    private Shape decoupe;
    void debutListe(double x, double y, double largeur, double hauteur) {
        masque = zoneListe = new Boite(cx() + (x - cx()) * reduction, cy() + (y - cy()) * reduction, largeur * reduction, hauteur * reduction);
        debutListe = boutons.size();
        decoupe = g.getClip();
        g.clip(new awt.geom.Rectangle2D.Double(x, y, largeur, hauteur));
    }
    /** Ferme la liste, dessine sa barre et rend le défilement corrigé (dans les bornes, bouton choisi visible). */
    double finListe(double droite, double y, double hauteur, double contenu, double defile) {
        if (suivre && choisi() >= debutListe && choisi() < boutons.size()) {
            Boite b = boutons.get(choisi()).zone;
            if (b.y() < masque.y()) defile -= (masque.y() - b.y()) / reduction;
            else if (b.y() + b.h() > masque.y() + masque.h()) defile += (b.y() + b.h() - masque.y() - masque.h()) / reduction;
        }
        suivre = false;
        double h = Math.max(20, hauteur * hauteur / contenu), trop = contenu - hauteur;
        defile += aDefiler / reduction;
        aDefiler = 0;
        if (doigt < 0 && vitesse != 0) {               // l'élan : elle continue, puis ralentit
            defile += vitesse * dt / reduction;
            vitesse *= Math.exp(-3 * dt);
            if (Math.abs(vitesse) < 12) vitesse = 0;
        }
        defile = Monde.borner(defile, 0, Math.max(0, trop));
        g.setClip(decoupe);
        if (trop > 0) {
            double haut = (hauteur - h) * defile / trop;
            rect(g, droite - 6, y, 6, hauteur, "#2a2a2a");
            arrondi(g, droite - 6, y + haut, 6, h, 3, defilant ? "#ffffff" : "#999999");
        }
        masque = null;
        return defile;
    }
    /** Le point rouge des nouveautés, sur le coin d'un bouton. */
    void pastille(double x, double y, double t) {
        double r = 5 + Math.sin(t * 5.2) * 0.8;
        couleur(g, "#1a1a1a"); ovale(g, x, y, r + 2, r + 2);
        couleur(g, ROUGE); ovale(g, x, y, r, r);
    }
    /** Une ligne encadrée d'une liste ; sans action, elle sert juste d'étape au clavier. Rend true si elle est survolée. */
    boolean ligne(double x, double y, double largeur, double hauteur, String fond, String bord, Runnable action) {
        boolean survol = zone(x, y, largeur, hauteur, action != null, action);
        rect(g, x, y, largeur, hauteur, clavier && survol ? BLANC : bord);
        rect(g, x + 1, y + 1, largeur - 2, hauteur - 2, fond);
        return survol;
    }

    void cadre(double x, double y, double largeur, double hauteur, double epaisseur, String c) {
        couleur(g, c);
        rect(g, x, y, largeur, epaisseur); rect(g, x, y + hauteur - epaisseur, largeur, epaisseur);
        rect(g, x, y + epaisseur, epaisseur, hauteur - 2 * epaisseur); rect(g, x + largeur - epaisseur, y + epaisseur, epaisseur, hauteur - 2 * epaisseur);
    }
    /** Le petit agrandissement au survol ; à annuler avec g.setTransform. */
    void grossir(double x, double y, double largeur, double hauteur, double k) {
        double mx = x + largeur / 2, my = y + hauteur / 2;
        g.translate(mx, my); g.scale(k, k); g.translate(-mx, -my);
    }

    void bouton(String t, double x, double y, double largeur, double hauteur, double taille, Style style, Runnable action) { bouton(t, "", x, y, largeur, hauteur, taille, style, action); }
    /** raccourci : la touche du clavier, qui ne s'écrit pas sur un téléphone. */
    void bouton(String t, String raccourci, double x, double y, double largeur, double hauteur, double taille, Style style, Runnable action) {
        boolean survol = zone(x, y, largeur, hauteur, true, action), plein = style == Style.PLEIN;
        AffineTransform avant = g.getTransform();
        if (survol) grossir(x, y, largeur, hauteur, 1.05);
        if (plein) arrondi(g, x, y, largeur, hauteur, 4, ROUGE);
        else if (style == Style.CHOISI) rect(g, x, y, largeur, hauteur, ROUGE);
        else if (survol) rect(g, x, y, largeur, hauteur, BLANC);
        else cadre(x, y, largeur, hauteur, style == Style.DISCRET ? 1 : 2, style == Style.DISCRET ? "#777777" : style == Style.DORE ? "#b0985c" : BLANC);
        String c = survol && !plein ? "#000000" : style == Style.DISCRET ? "#cccccc" : style == Style.DORE ? "#e8c24a" : BLANC;
        Font f = police(taille, plein, 0);
        Dessin.texte(g, t, x + (largeur - largeur(g, t, f)) / 2, y + hauteur / 2 + taille * 0.29, f, c, -1, null);
        g.setTransform(avant);
    }
    /** Un bouton à ses propres couleurs ; survolé, il prend celle de son bord. */
    void colore(String t, double x, double y, double largeur, double hauteur, double taille, String fond, String bord, String couleur, Runnable action) {
        boolean survol = zone(x, y, largeur, hauteur, true, action);
        AffineTransform avant = g.getTransform();
        if (survol) grossir(x, y, largeur, hauteur, 1.05);
        rect(g, x, y, largeur, hauteur, fond);
        cadre(x, y, largeur, hauteur, 2, bord);
        texte(t, x + largeur / 2, y + hauteur / 2 + taille * 0.29, taille, true, couleur);
        g.setTransform(avant);
    }
    /** Un bouton rond à icône (pause, options). */
    void rond(String icone, double x, double y, double cote, double taille, Color fond, Color bord, Runnable action) {
        if (x < 120 && y < 30) x += marge;             // dans un coin : à côté de la caméra, pas dessous
        else if (x + cote > l - 70 && y < 30) x -= marge;
        boolean survol = zone(x, y, cote, cote, true, action);
        AffineTransform avant = g.getTransform();
        if (survol) grossir(x, y, cote, cote, 1.1);
        g.setColor(survol ? Color.LIGHT_GRAY : fond);
        ovale(g, x + cote / 2, y + cote / 2, cote / 2 - 1, cote / 2 - 1);
        g.setColor(survol ? Color.WHITE : bord);
        contour(g, x + cote / 2, y + cote / 2, cote / 2 - 1, cote / 2 - 1, 2);
        if (icone.equals("?")) texte("?", x + cote / 2, y + cote / 2 + 6, 19.2, true, survol ? "#000000" : BLANC);
        else emoji(icone, x + cote / 2, y + cote / 2, taille);
        g.setTransform(avant);
    }
    void engrenage(Runnable action) { rond("options", l - 60, 20, 40, 24, new Color(255, 255, 255, 26), new Color(255, 255, 255, 128), action); }

    /** Un curseur de réglage, de 0 à 1. */
    void curseur(double x, double y, double largeur, double valeur, DoubleConsumer reglage) {
        boolean survol = ajouter(x, y - 14, largeur, 28, null, reglage, valeur, true);
        double r = survol ? 8.5 : 7.5, bouton = x + 7.5 + (largeur - 15) * valeur;
        arrondi(g, x, y - 4, largeur, 8, 4, "#efefef");
        arrondi(g, x, y - 4, bouton - x, 8, 4, ROUGE);
        ovale(g, bouton, y, r, r);
        if (clavier && survol) { couleur(g, BLANC); contour(g, bouton, y, r, r, 2); }
    }

    /* ---------- Le bandeau doré des succès et des défis ---------- */
    private String annonce = "";
    private double ageAnnonce;
    /** plus : de combien la descendre. */
    void annonce(double dt, double plus) {
        ageAnnonce += dt;
        if (Parfait.actif) {               // on doit toujours savoir s'il est allumé
            g.setTransform(origine);
            String t = "🥊 BOT PARFAIT";
            double lt = largeur(g, t, police(10, true, 0));
            alpha(g, 0.8); arrondi(g, marge + 6, Monde.HAUTEUR - 24, lt + 16, 18, 4, "#1a1a1a"); alpha(g, 1);
            texte(t, marge + 14 + lt / 2, Monde.HAUTEUR - 11.5, 10, true, "#ffd700");
        }
        if (annonce.isEmpty() || ageAnnonce > 3.5 || Progres.presse) {
            if (Progres.presse && !annonce.isEmpty() && ageAnnonce < 1.5) { String apres = Progres.ANNONCES.poll(); Progres.ANNONCES.addFirst(annonce); Progres.ANNONCES.addFirst(apres); }   // à peine vue : elle repassera
            Progres.presse = false;
            annonce = Progres.ANNONCES.isEmpty() ? "" : Progres.ANNONCES.poll();
            if (annonce.isEmpty()) return;
            ageAnnonce = 0;
            Son.effet("succes");
        }
        if (ageAnnonce > 3.2) return;
        g.setTransform(origine);   // (une carte trop haute a pu réduire le dessin)
        double taille = 12.8, lt = largeur(g, annonce, police(taille, true, 0)), max = l * 0.92 - 36;
        if (lt > max) { taille *= max / lt; lt = max; }
        double q = Math.min(1, ageAnnonce / 0.4), y = 12 + plus - (60 + plus) * (1 - q) * (1 - q), x = cx() - lt / 2 - 18;
        for (int i = 9; i > 0; i--) { alpha(g, 0.06); arrondi(g, x - i * 2, y - i * 2, lt + 36 + i * 4, 34 + i * 4, 6 + i * 2, "#ffd700"); }
        alpha(g, 1);
        arrondi(g, x, y, lt + 36, 34, 6, "#ffd700");
        arrondi(g, x + 2, y + 2, lt + 32, 30, 4, "#1a1a1a");
        texte(annonce, cx(), y + 21.5, taille, true, "#ffd700");
    }
}
