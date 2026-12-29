package jeu.commandes;

import static jeu.base.Dessin.*;
import awt.Color;
import awt.Graphics2D;
import awt.Modele;
import awt.geom.AffineTransform;
import awt.geom.Arc2D;
import java.util.HashMap;
import java.util.Map;
import jeu.base.Monde;
import jeu.boxe.Combat;
import jeu.campagne.regles.Centrale;
import jeu.campagne.regles.Desert;
import jeu.campagne.regles.Encerclement;
import jeu.ecrans.EcranJeu;
import jeu.ecrans.Ui;
import jeu.modes.Bizarrerie;
import jeu.partie.Partie;
import jeu.partie.Triche;
import jeu.partie.Vertige;
import jeu.progression.Sauvegarde;

/** Les commandes au doigt pendant une partie. D'un côté le pouce qui déplace : il se pose où il veut et le perso suit son mouvement.
 *  De l'autre, tout l'écran tire tant qu'on appuie, sauf les boutons du pouvoir et de la vie.
 *  Encerclé, il y a deux boutons de tir : à gauche, il se retourne et tire à gauche ; à droite, de l'autre côté.
 *  Sur le ring contre le bot, cinq boutons : la garde et l'esquive d'un côté, les trois coups de l'autre. */
public final class Tactile {
    private enum Role { BOUGER, TIRER, TIRER_A_GAUCHE, POUVOIR, VIE, GARDE, ESQUIVE, COUP }
    private static final class Doigt { Role role; double x, y, departX, departY, vuY; boolean neuf = true; Commande coup; }
    private static final double REPOS = 4, TRAINE = 18, RETARD = 30, AVANCE = 18;   // les gestes du pouce, en unités de l'interface (RETARD : du monde)
    private static final double PART = 0.42, TIR = 43, POUVOIR = 31, VIE = 25, GARDE = 44, ESQUIVE = 32, LOURD = 33;   // la part de l'écran pour bouger, et les rayons des boutons

    public static boolean joystick = true, gaucher;
    public static double sensibilite = 1.4;
    private final Map<Integer, Doigt> doigts = new HashMap<>();
    private Ui ui;                                // les mesures de la dernière image
    private double cible, contraire, appris, t, dernierAxe, dernierVoulu;
    private boolean encercle;                     // on tire des deux côtés
    private boolean tenait, miroir;               // miroir : le perso est de l'autre côté, ses commandes aussi

    public void relire() {
        joystick = Boolean.parseBoolean(Sauvegarde.lire("tactile.joystick", "true"));
        gaucher = Boolean.parseBoolean(Sauvegarde.lire("tactile.gaucher", "false"));
        sensibilite = Monde.borner(Sauvegarde.nombre("tactile.sensibilite", 140) / 100.0, 0.7, 2.7);
        appris = Sauvegarde.nombre("tactile.appris", 0);
    }

    /* ---------- Où sont les boutons (en unités de l'interface) ---------- */
    private double cote(double x) { return gaucher != miroir ? ui.l - x : x; }
    private double tirX() { return cote(ui.bord() - 74); }
    private double tirY() { return ui.h - 76; }
    private double autreTirX() { return cote(ui.bord() - 186); }                  // … le second, quand on est encerclé
    private double tirDroiteX() { return Math.max(tirX(), autreTirX()); }
    private double tirGaucheX() { return Math.min(tirX(), autreTirX()); }
    private double pouvoirX() { return cote(ui.bord() - (encercle ? 130 : 164)); }
    private double pouvoirY() { return ui.h - (encercle ? 152 : 50); }
    private double vieX() { return cote(ui.bord() - 52); }
    private double vieY() { return ui.h - 172; }
    private double gardeX() { return cote(ui.marge() + 84); }
    private double gardeY() { return ui.h - 72; }
    private double esquiveY() { return ui.h - 158; }              // juste au-dessus de la garde : on glisse de l'une à l'autre
    private double lourdX() { return cote(ui.bord() - 58); }
    private double lourdY() { return ui.h - 162; }
    private static boolean vieAVendre(EcranJeu j) { return !j.vagues() && !j.partie().regle().toutSeule() && j.partie().viePossible(); }
    private static boolean dans(double x, double y, double cx, double cy, double r) { return Math.hypot(x - cx, y - cy) <= r + 9; }   // (un peu plus large que le dessin)

    /* ---------- Les doigts ---------- */
    public void poser(EcranJeu j, int id, float px, float py) {
        if (ui == null) return;
        Doigt d = new Doigt();
        d.x = d.departX = ui.x(px); d.y = d.departY = d.vuY = ui.y(py);
        if (j.regarde()) { j.commander(0, true, false, false); return; }                                      // en Bébé, le Sergent gronde qui touche aux commandes
        if (j.spectateur()) { j.geste(Commande.TIR, true); j.geste(Commande.TIR, false); return; }   // pour passer ce que dit quelqu'un
        if (j.surLeRing()) { frapper(j, d); if (d.role != null) doigts.put(id, d); return; }
        if (dans(d.x, d.y, pouvoirX(), pouvoirY(), POUVOIR)) { d.role = Role.POUVOIR; if (j.enJeu()) j.manette(Manette.Bouton.X); }
        else if (vieAVendre(j) && dans(d.x, d.y, vieX(), vieY(), VIE)) { d.role = Role.VIE; if (j.enJeu()) j.manette(Manette.Bouton.Y); }
        else {
            d.role = cote(d.x) < ui.l * PART ? Role.BOUGER : tir(d);
            if (d.role == Role.BOUGER) doigts.values().removeIf(q -> q.role == Role.BOUGER);   // le dernier posé commande
        }
        doigts.put(id, d);
    }
    /** Encerclé, chaque moitié de la zone de tir a son côté ; ailleurs, elle ne fait qu'une. */
    private Role tir(Doigt d) { return encercle && d.x < (tirGaucheX() + tirDroiteX()) / 2 ? Role.TIRER_A_GAUCHE : Role.TIRER; }
    /** Sur le ring : tout part dès que le doigt se pose, et un doigt un peu à côté va au bouton le plus proche. */
    private void frapper(EcranJeu j, Doigt d) {
        if (cote(d.x) < ui.l * PART) {
            if (d.y < ui.h * 0.4) return;
            d.role = Role.GARDE;
            if (d.y < (gardeY() - GARDE + esquiveY() + ESQUIVE) / 2) esquiver(j, d);
            return;
        }
        double rapide = Math.hypot(d.x - tirX(), d.y - tirY()) - TIR, lourd = Math.hypot(d.x - lourdX(), d.y - lourdY()) - LOURD, uppercut = Math.hypot(d.x - pouvoirX(), d.y - pouvoirY()) - POUVOIR;
        double proche = Math.min(rapide, Math.min(lourd, uppercut));
        if (proche > 40) return;
        d.role = Role.COUP;
        d.coup = proche == rapide ? Commande.TIR : proche == lourd ? Commande.VIE : Commande.POUVOIR;
        j.geste(d.coup, true);
    }
    private static void esquiver(EcranJeu j, Doigt d) { d.role = Role.ESQUIVE; j.geste(Commande.HAUT, true); }
    /** Le pouce de la défense glisse de la garde à l'esquive, et revient. */
    private void defendre(EcranJeu j) {
        for (Doigt d : doigts.values()) {
            if (d.role == Role.GARDE && Math.hypot(d.x - gardeX(), d.y - esquiveY()) < ESQUIVE) esquiver(j, d);
            else if (d.role == Role.ESQUIVE && Math.hypot(d.x - gardeX(), d.y - gardeY()) < GARDE) d.role = Role.GARDE;
        }
        boolean tient = doigt(Role.GARDE) != null;
        if (tient || tenait) j.geste(Commande.BAS, tient);
        tenait = tient;
    }
    public boolean bouger(int id, float px, float py) {
        Doigt d = doigts.get(id);
        if (d == null) return false;
        d.x = ui.x(px); d.y = ui.y(py);
        if (d.role == Role.TIRER || d.role == Role.TIRER_A_GAUCHE) d.role = tir(d);   // on passe d'un côté à l'autre sans lever le doigt
        return true;
    }
    public boolean lever(int id) { return doigts.remove(id) != null; }
    public void oublier() { doigts.clear(); }
    private Doigt doigt(Role r) { for (Doigt d : doigts.values()) if (d.role == r) return d; return null; }

    /** À chaque image : ce que veulent les pouces devient ce que ferait une manette. */
    public void maj(EcranJeu j, double echelle, double dt) {
        t += dt;
        if (ui == null) return;
        Partie p = j.partie();
        Doigt d = doigt(Role.BOUGER);
        if (!j.enJeu()) { if (d != null) d.neuf = true; tenait = false; return; }   // un pouce déjà posé servira dès la reprise
        if (j.surLeRing()) { defendre(j); return; }
        boolean avance = false;
        double avant = dernierAxe;
        dernierAxe = 0;
        if (d != null) {
            if (d.neuf) { d.neuf = false; d.departX = d.x; d.departY = d.vuY = d.y; cible = p.joueur.y; contraire = 0; }
            if (p.regle().toutSeule()) dernierAxe = 1;                           // à la boxe, poser le pouce suffit pour esquiver
            else if (joystick) {
                double e = d.y - d.departY;                                       // au centre, une petite marge ; dès qu'on en sort, à fond, et tant qu'on n'y est pas revenu
                boolean bougeait = avant * e > 0;
                dernierAxe = Math.abs(e) < (bougeait ? REPOS / 2 : REPOS) ? 0 : Math.signum(e);
                if (Math.abs(e) > TRAINE) d.departY = d.y - TRAINE * Math.signum(e);   // le centre suit le pouce : le demi-tour reste tout près
            } else dernierAxe = suivre(d, p, echelle);
            avance = route(p) && d.x - d.departX > AVANCE;                       // (toujours vers la droite : c'est là qu'on va)
            d.departX = Math.max(d.departX, d.x - AVANCE - TRAINE);              // pour s'arrêter, le pouce n'a jamais loin à revenir
            appris += Math.abs(dernierAxe) * dt;
        }
        boolean tient = !doigts.isEmpty();
        boolean droite = doigt(Role.TIRER) != null, gauche = doigt(Role.TIRER_A_GAUCHE) != null;
        if (encercle && gauche != droite) p.joueur.gauche = gauche;              // retourné avant que la balle parte
        if (tient || tenait) j.commander(dernierAxe, droite || gauche, avance || encercle && droite, encercle && gauche);
        tenait = tient;
    }
    /** Une mission où l'on marche vers la droite. */
    private static boolean route(Partie p) { return p.regle() instanceof Centrale || p.regle() instanceof Desert; }
    /** Le perso va où le pouce l'emmène, à sa vitesse ; dès que le pouce repart dans l'autre sens, il fait demi-tour. */
    private double suivre(Doigt d, Partie p, double echelle) {
        double pas = (d.y - d.vuY) * ui.echelle() / echelle * sensibilite * (p.a(Bizarrerie.INVERSE) ? -1 : 1), y = p.joueur.y;
        d.vuY = d.y;
        double reste = cible - y;
        if (pas * reste < 0) { if (Math.abs(contraire += pas) > 5) { cible = y; contraire = 0; } } else if (pas != 0) contraire = 0;
        cible = Monde.borner(cible + pas, Math.max(Monde.Y_MIN, y - RETARD), Math.min(Monde.Y_MAX, y + RETARD));   // le pouce va plus vite que lui : il s'arrête quand même juste après
        reste = cible - y;
        if (Math.abs(reste) < (dernierVoulu == 0 ? 4 : 0.8)) return dernierVoulu = 0;   // arrêté, il ne repart pas pour un frémissement
        boolean inverse = Triche.inverse || p.a(Bizarrerie.INVERSE), glisse = Triche.inverse || p.a(Bizarrerie.SAVONNETTE) || Vertige.ivresse(p) > 0;               // (ivre, il réagit en retard : on freine avant)
        double axe = Monde.borner(reste / (p.joueur.vitesse * (glisse ? 0.25 : 0.06 * Triche.vitesse)), -1, 1);
        dernierVoulu = reste;
        return inverse ? -axe : axe;
    }

    /* ---------- Le dessin ---------- */
    public void dessiner(EcranJeu j, Ui ui) {
        this.ui = ui;
        miroir = j.partie().a(Bizarrerie.MIROIR);
        encercle = j.partie().regle() instanceof Encerclement;
        if (!j.jouable() || Manette.branchee() && doigts.isEmpty()) return;      // avec une vraie manette, l'écran reste libre
        Graphics2D g = ui.g;
        Partie p = j.partie();
        if (j.spectateur() || j.regarde()) return;
        if (j.surLeRing()) { conseiller(g, j.conseilles()); ring(g, j.boxeur()); return; }
        boolean boxe = p.regle().toutSeule();
        pouce(g, p, boxe);

        // Tirer : un viseur
        if (encercle) { viseur(g, tirGaucheX(), doigt(Role.TIRER_A_GAUCHE) != null, -1); viseur(g, tirDroiteX(), doigt(Role.TIRER) != null, 1); }
        else viseur(g, tirX(), doigt(Role.TIRER) != null, 0);

        // Le pouvoir : l'anneau se remplit, puis l'étoile s'allume
        double x = pouvoirX(), y = pouvoirY();
        boolean pret = p.pouvoir.pret() && !boxe, bloque = p.pouvoir.bloque();   // (un contrat des Vagues)
        double part = Monde.borner((double) p.pouvoir.charge / p.pouvoir.requis(), 0, 1), pouls = pret ? 1 + 0.05 * Math.sin(t * 7) : 1;
        if (pret) for (int k = 4; k > 0; k--) { g.setColor(new Color(255, 210, 60, 26)); ovale(g, x, y, POUVOIR * pouls + k * 3, POUVOIR * pouls + k * 3); }
        rond(g, x, y, POUVOIR * pouls, pret ? new Color(150, 105, 0, 190) : new Color(0, 0, 0, 90), new Color(255, 255, 255, boxe ? 150 : 70));
        if (!boxe && (part > 0 || pret)) { g.setColor(bloque ? new Color(150, 150, 150, 150) : new Color(255, 210, 60, 235)); trait(g, 4); double r = POUVOIR * pouls - 1; g.draw(new Arc2D.Double(x - r, y - r, 2 * r, 2 * r, 90, -359.9 * (pret ? 1 : part), Arc2D.OPEN)); }
        if (bloque) ui.emoji("u1f512", x, y - 5, 18);
        else { g.setColor(pret || boxe ? new Color(255, 225, 110, 255) : new Color(255, 255, 255, 120)); etoile(g, x, pret || boxe ? y : y - 5, pret ? 21 * pouls : 17); }
        if (!pret && !boxe) ui.texte((int) (100 * part) + "%", x, y + 21, 10.5, true, "#dddddd");

        // Une vie à acheter : le bouton n'est là que si on a de quoi
        if (vieAVendre(j)) {
            x = vieX(); y = vieY();
            rond(g, x, y, VIE, new Color(0, 90, 20, 170), new Color(80, 255, 110, 230));
            ui.emoji("vie", x, y - 5, 16);
            ui.texte("-" + p.prixVie, x, y + 16, 10, true, "#7dff9a");
        }
    }
    /** sens : le côté où l'on tire, quand il y en a deux (0 : un seul bouton). */
    private void viseur(Graphics2D g, double x, boolean tire, int sens) {
        double y = tirY();
        rond(g, x, y, tire ? TIR - 2 : TIR, tire ? new Color(255, 51, 51, 130) : new Color(0, 0, 0, 90), new Color(255, 255, 255, tire ? 230 : 150));
        if (sens != 0) { fleche(g, x + sens * 31, y, sens < 0 ? Math.PI : 0, tire); x -= sens * 6; }
        g.setColor(new Color(255, 255, 255, tire ? 255 : 200));
        contour(g, x, y, 13, 13, 2.5);
        for (int k = 0; k < 4; k++) { double c = Math.cos(k * Math.PI / 2), s = Math.sin(k * Math.PI / 2); ligne(g, x + c * 8, y + s * 8, x + c * 20, y + s * 20); }
        ovale(g, x, y, 2, 2);
    }
    private boolean donne(Commande c) { for (Doigt d : doigts.values()) if (d.role == Role.COUP && d.coup == c) return true; return false; }
    /** Les cinq boutons de la boxe (b nul : le combat n'a pas commencé, ou il est fini). */
    private void ring(Graphics2D g, Combat.Boxeur b) {
        alpha(g, b == null ? 0.5 : 1);
        boolean garde = doigt(Role.GARDE) != null;
        gant(g, "u1f6e1", "GARDE", gardeX(), gardeY(), GARDE, 30, garde, new Color(60, 140, 255, 130));
        if (b != null && b.souffle < 0.995) {                                 // ce qui reste avant que la garde casse, autour du pouce
            g.setColor(b.souffle < 0.35 ? new Color(255, 80, 60) : new Color(120, 200, 255));
            anneau(g, gardeX(), gardeY(), GARDE + 5, Math.max(0, b.souffle));
        }
        gant(g, "", "ESQUIVE", gardeX(), esquiveY(), ESQUIVE, 0, doigt(Role.ESQUIVE) != null, new Color(255, 210, 60, 130));
        fleche(g, gardeX(), esquiveY() - 6, -Math.PI / 2, doigt(Role.ESQUIVE) != null);
        gant(g, "u1f94a", "RAPIDE", tirX(), tirY(), TIR, 32, donne(Commande.TIR), new Color(255, 51, 51, 130));
        gant(g, "u1f94a", "LOURD", lourdX(), lourdY(), LOURD, 22, donne(Commande.VIE), new Color(255, 120, 30, 150));

        double x = pouvoirX(), y = pouvoirY(), part = b == null ? 0 : Monde.borner(b.jauge / Combat.JAUGE, 0, 1);
        boolean pret = part >= 1;
        double r = POUVOIR * (pret ? 1 + 0.05 * Math.sin(t * 7) : 1);
        if (pret) for (int k = 4; k > 0; k--) { g.setColor(new Color(255, 210, 60, 26)); ovale(g, x, y, r + k * 3, r + k * 3); }
        rond(g, x, y, r, pret ? new Color(150, 105, 0, 190) : new Color(0, 0, 0, 90), new Color(255, 255, 255, 70));
        if (part > 0) { g.setColor(new Color(255, 210, 60, 235)); anneau(g, x, y, r - 1, part); }
        g.setColor(pret ? new Color(255, 225, 110, 255) : new Color(255, 255, 255, 120));
        etoile(g, x, y - 5, pret ? 18 : 16);
        ui.texte("UPPERCUT", x, y + 20, 8.5, true, pret ? "#ffe16e" : "#dddddd");
        alpha(g, 1);
    }
    /** L'entraînement montre quoi presser : un halo autour des boutons de la leçon. */
    private void conseiller(Graphics2D g, java.util.Set<Commande> gestes) {
        for (Commande c : gestes) {
            double x = switch (c) { case HAUT, BAS -> gardeX(); case TIR -> tirX(); case VIE -> lourdX(); default -> pouvoirX(); },
                y = switch (c) { case HAUT -> esquiveY(); case BAS -> gardeY(); case TIR -> tirY(); case VIE -> lourdY(); default -> pouvoirY(); },
                r = switch (c) { case HAUT -> ESQUIVE; case BAS -> GARDE; case TIR -> TIR; case VIE -> LOURD; default -> POUVOIR; } + 3 * Math.sin(t * 6);
            for (int k = 4; k > 0; k--) { g.setColor(new Color(255, 210, 60, 45)); ovale(g, x, y, r + k * 3, r + k * 3); }
        }
    }
    private void gant(Graphics2D g, String icone, String nom, double x, double y, double r, double taille, boolean appuye, Color allume) {
        rond(g, x, y, appuye ? r - 2 : r, appuye ? allume : new Color(0, 0, 0, 90), new Color(255, 255, 255, appuye ? 230 : 150));
        if (!icone.isEmpty()) ui.emoji(icone, x, y - r * 0.18, taille);
        ui.texte(nom, x, y + r * 0.68, r > 40 ? 10.5 : 9.5, true, Ui.BLANC);
    }
    private static void anneau(Graphics2D g, double x, double y, double r, double part) {
        trait(g, 4);
        g.draw(new Arc2D.Double(x - r, y - r, 2 * r, 2 * r, 90, -359.9 * part, Arc2D.OPEN));
    }
    /** Là où glisse le pouce : sous lui s'il est posé, sinon un repère, qui s'efface quand on a compris. */
    private void pouce(Graphics2D g, Partie p, boolean boxe) {
        Doigt d = doigt(Role.BOUGER);
        boolean route = route(p);
        double x = d != null ? d.departX : cote(ui.marge() + 158), y = d != null ? (joystick ? d.departY : d.y) : ui.h - 96;
        double force = d != null ? 0.55 : boxe || route || appris < 4 ? 0.75 : 0.28;
        alpha(g, force);
        g.setColor(new Color(0, 0, 0, 90));
        arrondi(g, x - 25, y - 48, 50, 96, 25, "#101010");
        g.setColor(Color.WHITE);
        double monte = boxe ? 0 : dernierAxe;
        fleche(g, x, y - 29, -Math.PI / 2, d != null && monte < 0);
        fleche(g, x, y + 29, Math.PI / 2, d != null && monte > 0);
        if (route) fleche(g, x + 42, y, 0, d != null && d.x - d.departX > AVANCE);
        g.setColor(new Color(255, 255, 255, 170));
        double bille = d != null && joystick ? Monde.borner(d.y - d.departY, -TRAINE, TRAINE) : 0;
        ovale(g, x, y + bille, 11, 11);
        if (boxe) ui.texte("ESQUIVE", x, y - 56, 11, true, Ui.BLANC);
        alpha(g, 1);
        if (appris >= 4 && Sauvegarde.nombre("tactile.appris", 0) == 0) Sauvegarde.poser("tactile.appris", 4);
    }
    private static final Modele CHEVRON = new Modele(14, g -> { trait(g, 4); ligne(g, -4, -8, 5, 0, -4, 8); });
    private static void fleche(Graphics2D g, double x, double y, double angle, boolean allumee) {
        AffineTransform avant = g.getTransform();
        g.translate(x, y); g.rotate(angle);
        g.setColor(allumee ? new Color(255, 210, 60) : Color.WHITE);
        g.poser(CHEVRON, 0, 0, 1);
        g.setTransform(avant);
    }
    private static void rond(Graphics2D g, double x, double y, double r, Color fond, Color bord) {
        g.setColor(fond); ovale(g, x, y, r, r);
        g.setColor(bord); contour(g, x, y, r, r, 2);
    }
}
