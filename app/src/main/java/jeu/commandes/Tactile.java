package jeu.commandes;

import java.util.HashMap;
import java.util.Map;
import jeu.base.Monde;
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
 *  Au mode Cauchemar, on vise une ligne en glissant, et le groupe part quand on lève le doigt.
 *  Sur le ring contre le bot, cinq boutons : la garde et l'esquive d'un côté, les trois coups de l'autre. */
public final class Tactile {
    enum Role { BOUGER, TIRER, TIRER_A_GAUCHE, POUVOIR, VIE, GARDE, ESQUIVE, COUP, VISER }
    static final class Doigt { Role role; double x, y, departX, departY, vuY; boolean neuf = true; Commande coup; }
    static final double REPOS = 4, TRAINE = 18, RETARD = 30, AVANCE = 18;   // les gestes du pouce, en unités de l'interface (RETARD : du monde)
    static final double PART = 0.42, TIR = 43, POUVOIR = 31, VIE = 25, GARDE = 44, ESQUIVE = 32, LOURD = 33;   // la part de l'écran pour bouger, et les rayons des boutons

    public static boolean joystick = true, gaucher;
    public static double sensibilite = 1.4;
    private final Map<Integer, Doigt> doigts = new HashMap<>();
    private final BoutonsTactiles boutons = new BoutonsTactiles(this);
    private Ui ui;                                // les mesures de la dernière image
    private double cible, contraire, dernierVoulu;
    double appris, t, dernierAxe;                 // (les boutons les montrent)
    boolean encercle;                             // on tire des deux côtés
    private EcranJeu partie;                      // celle où l'on vise une ligne
    private boolean tenait, miroir;               // miroir : le perso est de l'autre côté, ses commandes aussi

    public void relire() {
        joystick = Boolean.parseBoolean(Sauvegarde.lire("tactile.joystick", "true"));
        gaucher = Boolean.parseBoolean(Sauvegarde.lire("tactile.gaucher", "false"));
        sensibilite = Monde.borner(Sauvegarde.nombre("tactile.sensibilite", 140) / 100.0, 0.7, 2.7);
        appris = Sauvegarde.nombre("tactile.appris", 0);
    }

    /* ---------- Où sont les boutons (en unités de l'interface) ---------- */
    double cote(double x) { return gaucher != miroir ? ui.l - x : x; }
    double tirX() { return cote(ui.bord() - 74); }
    double tirY() { return ui.h - 76; }
    private double autreTirX() { return cote(ui.bord() - 186); }                  // … le second, quand on est encerclé
    double tirDroiteX() { return Math.max(tirX(), autreTirX()); }
    double tirGaucheX() { return Math.min(tirX(), autreTirX()); }
    double pouvoirX() { return cote(ui.bord() - (encercle ? 130 : 164)); }
    double pouvoirY() { return ui.h - (encercle ? 152 : 50); }
    double vieX() { return cote(ui.bord() - 52); }
    double vieY() { return ui.h - 172; }
    double gardeX() { return cote(ui.marge() + 84); }
    double gardeY() { return ui.h - 72; }
    double esquiveY() { return ui.h - 158; }              // juste au-dessus de la garde : on glisse de l'une à l'autre
    double lourdX() { return cote(ui.bord() - 58); }
    double lourdY() { return ui.h - 162; }
    static boolean vieAVendre(EcranJeu j) { return !j.vagues() && !j.partie().regle().toutSeule() && j.partie().viePossible(); }
    private static boolean dans(double x, double y, double cx, double cy, double r) { return Math.hypot(x - cx, y - cy) <= r + 9; }   // (un peu plus large que le dessin)

    /* ---------- Les doigts ---------- */
    public void poser(EcranJeu j, int id, float px, float py) {
        if (ui == null) return;
        Doigt d = new Doigt();
        d.x = d.departX = ui.x(px); d.y = d.departY = d.vuY = ui.y(py);
        if (j.regarde()) { j.commander(0, true, false, false); return; }                                      // en Bébé, le Sergent gronde qui touche aux commandes
        if (j.spectateur()) { j.geste(Commande.TIR, true); j.geste(Commande.TIR, false); return; }   // pour passer ce que dit quelqu'un
        if (j.cauchemar()) {
            partie = j;
            if (surTerrain(d)) { d.role = Role.VISER; doigts.put(id, d); j.viser(d.y); }
            return;
        }
        if (j.surLeRing()) { frapper(j, d); if (d.role != null) doigts.put(id, d); return; }
        if (dans(d.x, d.y, pouvoirX(), pouvoirY(), POUVOIR)) { d.role = Role.POUVOIR; if (j.enJeu()) j.manette(Manette.Bouton.X); }
        else if (vieAVendre(j) && dans(d.x, d.y, vieX(), vieY(), VIE)) { d.role = Role.VIE; if (j.enJeu()) j.manette(Manette.Bouton.Y); }
        else {
            d.role = cote(d.x) < ui.l * PART ? Role.BOUGER : tir(d);
            if (d.role != Role.BOUGER) j.partie().joueur.appuyerManette();       // sans le tir automatique, chaque doigt posé compte
            if (d.role == Role.BOUGER) doigts.values().removeIf(q -> q.role == Role.BOUGER);   // le dernier posé commande
        }
        doigts.put(id, d);
    }
    private boolean surTerrain(Doigt d) { return d.x < ui.l - partie.reserve(); }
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
        if (d.role == Role.VISER && surTerrain(d)) partie.viser(d.y);
        if (d.role == Role.TIRER || d.role == Role.TIRER_A_GAUCHE) d.role = tir(d);   // on passe d'un côté à l'autre sans lever le doigt
        return true;
    }
    public boolean lever(int id) {
        Doigt d = doigts.remove(id);
        if (d != null && d.role == Role.VISER && surTerrain(d)) partie.envoyer();   // (glissé jusqu'à la barre : on a changé d'avis)
        return d != null;
    }
    public void oublier() { doigts.clear(); }
    boolean donne(Commande c) { for (Doigt d : doigts.values()) if (d.role == Role.COUP && d.coup == c) return true; return false; }
    Doigt doigt(Role r) { for (Doigt d : doigts.values()) if (d.role == r) return d; return null; }

    /** À chaque image : ce que veulent les pouces devient ce que ferait une manette. */
    public void maj(EcranJeu j, double echelle, double dt) {
        t += dt;
        if (ui == null || j.cauchemar()) return;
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
    static boolean route(Partie p) { return p.regle() instanceof Centrale || p.regle() instanceof Desert; }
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

    /** Garde les mesures de cette image, puis montre les boutons s'ils servent. */
    public void dessiner(EcranJeu j, Ui ui) {
        this.ui = ui;
        miroir = j.partie().a(Bizarrerie.MIROIR);
        encercle = j.partie().regle() instanceof Encerclement;
        if (!j.jouable() || Manette.branchee() && doigts.isEmpty()) return;      // avec une vraie manette, l'écran reste libre
        if (j.spectateur() || j.regarde() || j.cauchemar()) return;
        boutons.dessiner(j, ui);
        if (!j.surLeRing() && appris >= 4 && Sauvegarde.nombre("tactile.appris", 0) == 0) Sauvegarde.poser("tactile.appris", 4);
    }
}
