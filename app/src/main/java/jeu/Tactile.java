package jeu;

import static jeu.Dessin.*;
import awt.Color;
import awt.Graphics2D;
import awt.geom.AffineTransform;
import awt.geom.Arc2D;
import java.util.HashMap;
import java.util.Map;

/** Les commandes au doigt pendant une partie. D'un côté le pouce qui déplace : il se pose où il veut et le perso suit son mouvement.
 *  De l'autre, tout l'écran tire tant qu'on appuie, sauf les boutons du pouvoir et de la vie. */
final class Tactile {
    private enum Role { BOUGER, TIRER, POUVOIR, VIE }
    private static final class Doigt { Role role; double x, y, departX, departY, vuY; boolean neuf = true; }
    private static final double REPOS = 4, TRAINE = 18, RETARD = 30;   // les gestes du pouce, en unités de l'interface (RETARD : du monde)
    private static final double PART = 0.42, TIR = 43, POUVOIR = 31, VIE = 25;   // la part de l'écran pour bouger, et les rayons des boutons

    static boolean joystick = true, gaucher;
    static double sensibilite = 1.4;
    private final Map<Integer, Doigt> doigts = new HashMap<>();
    private Ui ui;                                // les mesures de la dernière image
    private double cible, contraire, appris, t, dernierAxe, dernierVoulu;
    private boolean tenait;

    void relire() {
        joystick = Boolean.parseBoolean(Sauvegarde.lire("tactile.joystick", "true"));
        gaucher = Boolean.parseBoolean(Sauvegarde.lire("tactile.gaucher", "false"));
        sensibilite = Monde.borner(Sauvegarde.nombre("tactile.sensibilite", 140) / 100.0, 0.7, 2.7);
        appris = Sauvegarde.nombre("tactile.appris", 0);
    }

    /* ---------- Où sont les boutons (en unités de l'interface) ---------- */
    private double cote(double x) { return gaucher ? ui.l - x : x; }
    private double tirX() { return cote(ui.bord() - 74); }
    private double tirY() { return ui.h - 76; }
    private double pouvoirX() { return cote(ui.bord() - 164); }
    private double pouvoirY() { return ui.h - 50; }
    private double vieX() { return cote(ui.bord() - 52); }
    private double vieY() { return ui.h - 172; }
    private static boolean vieAVendre(EcranJeu j) { return !j.vagues() && !j.partie().regle().toutSeule() && j.partie().viePossible(); }
    private static boolean dans(double x, double y, double cx, double cy, double r) { return Math.hypot(x - cx, y - cy) <= r + 9; }   // (un peu plus large que le dessin)

    /* ---------- Les doigts ---------- */
    void poser(EcranJeu j, int id, float px, float py) {
        if (ui == null) return;
        Doigt d = new Doigt();
        d.x = d.departX = ui.x(px); d.y = d.departY = d.vuY = ui.y(py);
        if (dans(d.x, d.y, pouvoirX(), pouvoirY(), POUVOIR)) { d.role = Role.POUVOIR; if (j.enJeu()) j.manette(Manette.Bouton.X); }
        else if (vieAVendre(j) && dans(d.x, d.y, vieX(), vieY(), VIE)) { d.role = Role.VIE; if (j.enJeu()) j.manette(Manette.Bouton.Y); }
        else {
            d.role = cote(d.x) < ui.l * PART ? Role.BOUGER : Role.TIRER;
            if (d.role == Role.BOUGER) doigts.values().removeIf(q -> q.role == Role.BOUGER);   // le dernier posé commande
        }
        doigts.put(id, d);
    }
    boolean bouger(int id, float px, float py) {
        Doigt d = doigts.get(id);
        if (d == null) return false;
        d.x = ui.x(px); d.y = ui.y(py);
        return true;
    }
    boolean lever(int id) { return doigts.remove(id) != null; }
    void oublier() { doigts.clear(); }
    private Doigt doigt(Role r) { for (Doigt d : doigts.values()) if (d.role == r) return d; return null; }

    /** À chaque image : ce que veulent les pouces devient ce que ferait une manette. */
    void maj(EcranJeu j, double echelle, double dt) {
        t += dt;
        if (ui == null) return;
        Partie p = j.partie();
        Doigt d = doigt(Role.BOUGER);
        if (!j.enJeu()) { if (d != null) d.neuf = true; tenait = false; return; }   // un pouce déjà posé servira dès la reprise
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
            avance = p.regle() instanceof Centrale && (d.x - d.departX) > 18;    // (toujours vers la droite : c'est là qu'est la centrale)
            appris += Math.abs(dernierAxe) * dt;
        }
        boolean tient = !doigts.isEmpty();
        if (tient || tenait) j.commander(dernierAxe, doigt(Role.TIRER) != null, avance);
        tenait = tient;
    }
    /** Le perso va où le pouce l'emmène, à sa vitesse ; dès que le pouce repart dans l'autre sens, il fait demi-tour. */
    private double suivre(Doigt d, Partie p, double echelle) {
        double pas = (d.y - d.vuY) * ui.echelle() / echelle * sensibilite, y = p.joueur.y;
        d.vuY = d.y;
        double reste = cible - y;
        if (pas * reste < 0) { if (Math.abs(contraire += pas) > 5) { cible = y; contraire = 0; } } else if (pas != 0) contraire = 0;
        cible = Monde.borner(cible + pas, Math.max(Monde.Y_MIN, y - RETARD), Math.min(Monde.Y_MAX, y + RETARD));   // le pouce va plus vite que lui : il s'arrête quand même juste après
        reste = cible - y;
        if (Math.abs(reste) < (dernierVoulu == 0 ? 4 : 0.8)) return dernierVoulu = 0;   // arrêté, il ne repart pas pour un frémissement
        boolean glisse = Triche.inverse || Vertige.ivresse(p) > 0;               // (ivre, il réagit en retard : on freine avant)
        double axe = Monde.borner(reste / (p.joueur.vitesse * (glisse ? 0.25 : 0.06 * Triche.vitesse)), -1, 1);
        dernierVoulu = reste;
        return Triche.inverse ? -axe : axe;
    }

    /* ---------- Le dessin ---------- */
    void dessiner(EcranJeu j, Ui ui) {
        this.ui = ui;
        if (!j.jouable() || Manette.branchee() && doigts.isEmpty()) return;      // avec une vraie manette, l'écran reste libre
        Graphics2D g = ui.g;
        Partie p = j.partie();
        boolean boxe = p.regle().toutSeule();
        pouce(g, p, boxe);

        // Tirer : un viseur
        double x = tirX(), y = tirY();
        boolean tire = doigt(Role.TIRER) != null;
        rond(g, x, y, tire ? TIR - 2 : TIR, tire ? new Color(255, 51, 51, 130) : new Color(0, 0, 0, 90), new Color(255, 255, 255, tire ? 230 : 150));
        g.setColor(new Color(255, 255, 255, tire ? 255 : 200));
        contour(g, x, y, 13, 13, 2.5);
        for (int k = 0; k < 4; k++) { double c = Math.cos(k * Math.PI / 2), s = Math.sin(k * Math.PI / 2); ligne(g, x + c * 8, y + s * 8, x + c * 20, y + s * 20); }
        ovale(g, x, y, 2, 2);

        // Le pouvoir : l'anneau se remplit, puis l'étoile s'allume
        x = pouvoirX(); y = pouvoirY();
        boolean pret = p.pouvoir.pret() && !boxe;
        double part = Monde.borner((double) p.pouvoir.charge / p.pouvoir.requis(), 0, 1), pouls = pret ? 1 + 0.05 * Math.sin(t * 7) : 1;
        if (pret) for (int k = 4; k > 0; k--) { g.setColor(new Color(255, 210, 60, 26)); ovale(g, x, y, POUVOIR * pouls + k * 3, POUVOIR * pouls + k * 3); }
        rond(g, x, y, POUVOIR * pouls, pret ? new Color(150, 105, 0, 190) : new Color(0, 0, 0, 90), new Color(255, 255, 255, boxe ? 150 : 70));
        if (!boxe && (part > 0 || pret)) { g.setColor(new Color(255, 210, 60, 235)); trait(g, 4); double r = POUVOIR * pouls - 1; g.draw(new Arc2D.Double(x - r, y - r, 2 * r, 2 * r, 90, -359.9 * (pret ? 1 : part), Arc2D.OPEN)); }
        g.setColor(pret || boxe ? new Color(255, 225, 110, 255) : new Color(255, 255, 255, 120));
        etoile(g, x, pret || boxe ? y : y - 5, pret ? 21 * pouls : 17);
        if (!pret && !boxe) ui.texte((int) (100 * part) + "%", x, y + 21, 10.5, true, "#dddddd");

        // Une vie à acheter : le bouton n'est là que si on a de quoi
        if (vieAVendre(j)) {
            x = vieX(); y = vieY();
            rond(g, x, y, VIE, new Color(0, 90, 20, 170), new Color(80, 255, 110, 230));
            ui.emoji("vie", x, y - 5, 16);
            ui.texte("-" + p.prixVie, x, y + 16, 10, true, "#7dff9a");
        }
    }
    /** Là où glisse le pouce : sous lui s'il est posé, sinon un repère, qui s'efface quand on a compris. */
    private void pouce(Graphics2D g, Partie p, boolean boxe) {
        Doigt d = doigt(Role.BOUGER);
        boolean route = p.regle() instanceof Centrale;
        double x = d != null ? d.departX : cote(ui.marge() + 158), y = d != null ? (joystick ? d.departY : d.y) : ui.h - 96;
        double force = d != null ? 0.55 : boxe || route || appris < 4 ? 0.75 : 0.28;
        alpha(g, force);
        g.setColor(new Color(0, 0, 0, 90));
        arrondi(g, x - 25, y - 48, 50, 96, 25, "#101010");
        g.setColor(Color.WHITE);
        double monte = boxe ? 0 : dernierAxe;
        fleche(g, x, y - 29, -Math.PI / 2, d != null && monte < 0);
        fleche(g, x, y + 29, Math.PI / 2, d != null && monte > 0);
        if (route) fleche(g, x + 42, y, 0, d != null && d.x - d.departX > 18);
        g.setColor(new Color(255, 255, 255, 170));
        double bille = d != null && joystick ? Monde.borner(d.y - d.departY, -TRAINE, TRAINE) : 0;
        ovale(g, x, y + bille, 11, 11);
        if (boxe) ui.texte("ESQUIVE", x, y - 56, 11, true, Ui.BLANC);
        alpha(g, 1);
        if (appris >= 4 && Sauvegarde.nombre("tactile.appris", 0) == 0) Sauvegarde.poser("tactile.appris", 4);
    }
    private static void fleche(Graphics2D g, double x, double y, double angle, boolean allumee) {
        AffineTransform avant = g.getTransform();
        g.translate(x, y); g.rotate(angle);
        g.setColor(allumee ? new Color(255, 210, 60) : Color.WHITE);
        trait(g, 4);
        ligne(g, -4, -8, 5, 0, -4, 8);
        g.setTransform(avant);
    }
    private static void rond(Graphics2D g, double x, double y, double r, Color fond, Color bord) {
        g.setColor(fond); ovale(g, x, y, r, r);
        g.setColor(bord); contour(g, x, y, r, r, 2);
    }
}
