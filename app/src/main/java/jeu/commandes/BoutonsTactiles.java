package jeu.commandes;

import static jeu.base.Dessin.*;
import static jeu.commandes.Tactile.*;
import awt.Color;
import awt.Graphics2D;
import awt.Modele;
import awt.geom.AffineTransform;
import awt.geom.Arc2D;
import java.util.Set;
import jeu.base.Monde;
import jeu.boxe.Combat;
import jeu.commandes.Tactile.Doigt;
import jeu.commandes.Tactile.Role;
import jeu.ecrans.EcranJeu;
import jeu.ecrans.Ui;
import jeu.partie.Partie;

/** Le dessin des commandes au doigt : le repère du pouce, le tir, le pouvoir et la vie, ou les cinq boutons du ring.
 *  Où ils sont et ce qui les presse, c'est Tactile qui le dit. */
final class BoutonsTactiles {
    private static final Color JAUNE = new Color(255, 210, 60, 235);
    private final Tactile doigts;
    private Ui ui;
    BoutonsTactiles(Tactile doigts) { this.doigts = doigts; }

    void dessiner(EcranJeu j, Ui ui) {
        this.ui = ui;
        Graphics2D g = ui.g;
        Partie p = j.partie();
        if (j.surLeRing()) { conseiller(g, j.conseilles()); ring(g, j.boxeur()); return; }
        boolean boxe = p.regle().toutSeule();
        pouce(g, p, boxe);

        // Tirer : un viseur
        if (doigts.encercle) { viseur(g, doigts.tirGaucheX(), doigts.doigt(Role.TIRER_A_GAUCHE) != null, -1); viseur(g, doigts.tirDroiteX(), doigts.doigt(Role.TIRER) != null, 1); }
        else viseur(g, doigts.tirX(), doigts.doigt(Role.TIRER) != null, 0);

        // Le pouvoir : l'anneau se remplit, puis l'étoile s'allume
        double x = doigts.pouvoirX(), y = doigts.pouvoirY();
        boolean pret = p.pouvoir.pret() && !boxe, bloque = p.pouvoir.bloque();   // (un contrat des Vagues)
        double part = Monde.borner((double) p.pouvoir.charge / p.pouvoir.requis(), 0, 1), pouls = pret ? 1 + 0.05 * Math.sin(doigts.t * 7) : 1;
        charge(g, x, y, POUVOIR * pouls, boxe ? 0 : pret ? 1 : part, pret, boxe ? 150 : 70, bloque ? new Color(150, 150, 150, 150) : JAUNE);
        if (bloque) ui.emoji("u1f512", x, y - 5, 18);
        else { g.setColor(pret || boxe ? new Color(255, 225, 110, 255) : new Color(255, 255, 255, 120)); etoile(g, x, pret || boxe ? y : y - 5, pret ? 21 * pouls : 17); }
        if (!pret && !boxe) ui.texte((int) (100 * part) + "%", x, y + 21, 10.5, true, "#dddddd");

        // Une vie à acheter : le bouton n'est là que si on a de quoi
        if (vieAVendre(j)) {
            x = doigts.vieX(); y = doigts.vieY();
            rond(g, x, y, VIE, new Color(0, 90, 20, 170), new Color(80, 255, 110, 230));
            ui.emoji("vie", x, y - 5, 16);
            ui.texte("-" + p.prixVie, x, y + 16, 10, true, "#7dff9a");
        }
    }
    /** sens : le côté où l'on tire, quand il y en a deux (0 : un seul bouton). */
    private void viseur(Graphics2D g, double x, boolean tire, int sens) {
        double y = doigts.tirY();
        rond(g, x, y, tire ? TIR - 2 : TIR, tire ? new Color(255, 51, 51, 130) : new Color(0, 0, 0, 90), new Color(255, 255, 255, tire ? 230 : 150));
        if (sens != 0) { fleche(g, x + sens * 31, y, sens < 0 ? Math.PI : 0, tire); x -= sens * 6; }
        g.setColor(new Color(255, 255, 255, tire ? 255 : 200));
        contour(g, x, y, 13, 13, 2.5);
        for (int k = 0; k < 4; k++) { double c = Math.cos(k * Math.PI / 2), s = Math.sin(k * Math.PI / 2); ligne(g, x + c * 8, y + s * 8, x + c * 20, y + s * 20); }
        ovale(g, x, y, 2, 2);
    }
    /** Les cinq boutons de la boxe (b nul : le combat n'a pas commencé, ou il est fini). */
    private void ring(Graphics2D g, Combat.Boxeur b) {
        alpha(g, b == null ? 0.5 : 1);
        boolean garde = doigts.doigt(Role.GARDE) != null;
        gant(g, "u1f6e1", "GARDE", doigts.gardeX(), doigts.gardeY(), GARDE, 30, garde, new Color(60, 140, 255, 130));
        if (b != null && b.souffle < 0.995) {                                 // ce qui reste avant que la garde casse, autour du pouce
            g.setColor(b.souffle < 0.35 ? new Color(255, 80, 60) : new Color(120, 200, 255));
            anneau(g, doigts.gardeX(), doigts.gardeY(), GARDE + 5, Math.max(0, b.souffle));
        }
        gant(g, "", "ESQUIVE", doigts.gardeX(), doigts.esquiveY(), ESQUIVE, 0, doigts.doigt(Role.ESQUIVE) != null, new Color(255, 210, 60, 130));
        fleche(g, doigts.gardeX(), doigts.esquiveY() - 6, -Math.PI / 2, doigts.doigt(Role.ESQUIVE) != null);
        gant(g, "u1f94a", "RAPIDE", doigts.tirX(), doigts.tirY(), TIR, 32, doigts.donne(Commande.TIR), new Color(255, 51, 51, 130));
        gant(g, "u1f94a", "LOURD", doigts.lourdX(), doigts.lourdY(), LOURD, 22, doigts.donne(Commande.VIE), new Color(255, 120, 30, 150));

        double x = doigts.pouvoirX(), y = doigts.pouvoirY(), part = b == null ? 0 : Monde.borner(b.jauge / Combat.JAUGE, 0, 1);
        boolean pret = part >= 1;
        double r = POUVOIR * (pret ? 1 + 0.05 * Math.sin(doigts.t * 7) : 1);
        charge(g, x, y, r, part, pret, 70, JAUNE);
        g.setColor(pret ? new Color(255, 225, 110, 255) : new Color(255, 255, 255, 120));
        etoile(g, x, y - 5, pret ? 18 : 16);
        ui.texte("UPPERCUT", x, y + 20, 8.5, true, pret ? "#ffe16e" : "#dddddd");
        alpha(g, 1);
    }
    /** L'entraînement montre quoi presser : un halo autour des boutons de la leçon. */
    private void conseiller(Graphics2D g, Set<Commande> gestes) {
        for (Commande c : gestes) {
            double x = switch (c) { case HAUT, BAS -> doigts.gardeX(); case TIR -> doigts.tirX(); case VIE -> doigts.lourdX(); default -> doigts.pouvoirX(); },
                y = switch (c) { case HAUT -> doigts.esquiveY(); case BAS -> doigts.gardeY(); case TIR -> doigts.tirY(); case VIE -> doigts.lourdY(); default -> doigts.pouvoirY(); },
                r = switch (c) { case HAUT -> ESQUIVE; case BAS -> GARDE; case TIR -> TIR; case VIE -> LOURD; default -> POUVOIR; } + 3 * Math.sin(doigts.t * 6);
            for (int k = 4; k > 0; k--) { g.setColor(new Color(255, 210, 60, 45)); ovale(g, x, y, r + k * 3, r + k * 3); }
        }
    }
    private void gant(Graphics2D g, String icone, String nom, double x, double y, double r, double taille, boolean appuye, Color allume) {
        rond(g, x, y, appuye ? r - 2 : r, appuye ? allume : new Color(0, 0, 0, 90), new Color(255, 255, 255, appuye ? 230 : 150));
        if (!icone.isEmpty()) ui.emoji(icone, x, y - r * 0.18, taille);
        ui.texte(nom, x, y + r * 0.68, r > 40 ? 10.5 : 9.5, true, Ui.BLANC);
    }
    /** Un bouton qui se charge : l'anneau se remplit ; prêt, il brille. bord : l'opacité de son contour. */
    private static void charge(Graphics2D g, double x, double y, double r, double part, boolean pret, int bord, Color anneau) {
        if (pret) for (int k = 4; k > 0; k--) { g.setColor(new Color(255, 210, 60, 26)); ovale(g, x, y, r + k * 3, r + k * 3); }
        rond(g, x, y, r, pret ? new Color(150, 105, 0, 190) : new Color(0, 0, 0, 90), new Color(255, 255, 255, bord));
        if (part > 0) { g.setColor(anneau); anneau(g, x, y, r - 1, part); }
    }
    private static void anneau(Graphics2D g, double x, double y, double r, double part) {
        trait(g, 4);
        g.draw(new Arc2D.Double(x - r, y - r, 2 * r, 2 * r, 90, -359.9 * part, Arc2D.OPEN));
    }
    /** Là où glisse le pouce : sous lui s'il est posé, sinon un repère, qui s'efface quand on a compris. */
    private void pouce(Graphics2D g, Partie p, boolean boxe) {
        Doigt d = doigts.doigt(Role.BOUGER);
        boolean route = route(p);
        double x = d != null ? d.departX : doigts.cote(ui.marge() + 158), y = d != null ? (joystick ? d.departY : d.y) : ui.h - 96;
        double force = d != null ? 0.55 : boxe || route || doigts.appris < 4 ? 0.75 : 0.28;
        alpha(g, force);
        g.setColor(new Color(0, 0, 0, 90));
        arrondi(g, x - 25, y - 48, 50, 96, 25, "#101010");
        g.setColor(Color.WHITE);
        double monte = boxe ? 0 : doigts.dernierAxe;
        fleche(g, x, y - 29, -Math.PI / 2, d != null && monte < 0);
        fleche(g, x, y + 29, Math.PI / 2, d != null && monte > 0);
        if (route) fleche(g, x + 42, y, 0, d != null && d.x - d.departX > AVANCE);
        g.setColor(new Color(255, 255, 255, 170));
        double bille = d != null && joystick ? Monde.borner(d.y - d.departY, -TRAINE, TRAINE) : 0;
        ovale(g, x, y + bille, 11, 11);
        if (boxe) ui.texte("ESQUIVE", x, y - 56, 11, true, Ui.BLANC);
        alpha(g, 1);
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
