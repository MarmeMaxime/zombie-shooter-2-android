package jeu;

import static jeu.Dessin.*;
import awt.Graphics2D;
import java.util.function.DoubleConsumer;

/** Le son, les commandes au doigt et la langue. Ouvert depuis le menu ou depuis la partie : il revient d'où il vient. */
class Options extends EcranListe {
    private static final double SENSIBLE_MIN = 0.7, SENSIBLE_MAX = 2.7;
    final Ecran avant;
    private int tapes;
    private long dernier;

    Options(Fenetre f, Ecran avant) { super(f); this.avant = avant; }
    @Override public void dessinerFond(Graphics2D g, double dt) { avant.dessinerFond(g, avant instanceof Menu ? dt : 0); }
    @Override public void retour() { Sauvegarde.sauver(); f.montrer(avant); }

    /** Trois touches de suite sur le titre : la console. */
    @Override public void clic(double x, double y) {
        boolean titre = Math.abs(x - f.ui.cx()) < 100 && y < f.ui.h * 0.02 + 48;
        long t = System.nanoTime();
        tapes = !titre ? 0 : t - dernier < 1_000_000_000L ? tapes + 1 : 1;
        dernier = t;
        if (tapes == 3) { tapes = 0; f.montrer(new Console(f, this)); }
    }

    @Override public void dessiner(Ui ui) {
        ui.voile(0, 0, 0, 0.85);
        double y = ui.carte(640, 384, "OPTIONS", 32.5), x = ui.cx() - 300;
        liste(ui, x, y + 54, 600, 268);
        ui.parDefaut();
        ui.bouton("FERMER", x, y + 330, 600, 42, 19.2, Ui.Style.CONTOUR, this::retour);
    }
    @Override double contenu(Ui ui, double x, double y, double l) {
        double haut = y;
        sousTitre(ui, "SON", y + 14);
        y = bascule(ui, "Son : ", Son.actif, "activé", "coupé", x, y + 24, l, () -> { Son.actif = !Son.actif; Sauvegarde.ecrire("son", Son.actif); });
        y = reglage(ui, x, y, l, "musique", "Musique", Son.volumeMusique, v -> { Son.volumeMusique = v; Sauvegarde.poser("volume.musique", Math.round(v * 100)); });
        y = reglage(ui, x, y, l, "effets", "Effets", Son.volumeEffets, v -> { Son.volumeEffets = v; Sauvegarde.poser("volume.effets", Math.round(v * 100)); });

        sousTitre(ui, "COMMANDES", y + 20);
        y = bascule(ui, "Déplacement : ", Tactile.joystick, "joystick", "le perso suit le pouce", x, y + 30, l, () -> { Tactile.joystick = !Tactile.joystick; Sauvegarde.ecrire("tactile.joystick", Tactile.joystick); });
        if (!Tactile.joystick) y = reglage(ui, x, y, l, "", "Sensibilité du pouce", (Tactile.sensibilite - SENSIBLE_MIN) / (SENSIBLE_MAX - SENSIBLE_MIN),
            v -> { Tactile.sensibilite = SENSIBLE_MIN + v * (SENSIBLE_MAX - SENSIBLE_MIN); Sauvegarde.poser("tactile.sensibilite", Math.round(Tactile.sensibilite * 100)); });
        y = bascule(ui, "Bouton de tir : ", Tactile.gaucher, "à gauche", "à droite", x, y, l, () -> { Tactile.gaucher = !Tactile.gaucher; Sauvegarde.ecrire("tactile.gaucher", Tactile.gaucher); });
        y = bascule(ui, "Vibrations : ", Manette.vibrations, "activées", "coupées", x, y, l,
            () -> { Manette.vibrations = !Manette.vibrations; Sauvegarde.ecrire("vibrations", Manette.vibrations); Manette.vibrer(0.5, 120); });

        sousTitre(ui, "AIDE", y + 20);
        y = bascule(ui, "Conseils du sergent : ", Conseils.actifs, "activés", "coupés", x, y + 30, l, () -> { Conseils.actifs = !Conseils.actifs; Sauvegarde.ecrire("conseils", Conseils.actifs); });

        y = bascule(ui, "Prévenir des nouvelles versions : ", MiseAJour.actives, "oui", "non", x, y, l, MiseAJour::basculer);
        if (MiseAJour.neuve != null) { ui.bouton("TÉLÉCHARGER LA VERSION " + MiseAJour.neuve, x + 16, y, l - 32, 40, 14.4, Ui.Style.PLEIN, () -> f.ouvrirPage(MiseAJour.LIEN)); y += 47; }

        // (une langue pas encore apprise n'apparaît pas du tout : c'est une surprise)
        sousTitre(ui, "LANGUE", y + 20);
        y += 30;
        int n = 0;
        for (Langue langue : Langue.TOUTES) if (langue.connue()) {
            ui.bouton(Langue.fixe(langue.nom), x + 16 + n % 2 * (l - 26) / 2, y + n / 2 * 42, (l - 38) / 2, 35, 13.6, langue.choisie() ? Ui.Style.CHOISI : Ui.Style.CONTOUR,
                () -> { Langue.choisir(langue.code); Sauvegarde.ecrire("langue", langue.code); });
            n++;
        }
        y += (n + 1) / 2 * 42;
        ui.texte(MiseAJour.etat(), ui.cx(), y + 14, 11.2, false, "#888888");
        return y + 24 - haut;
    }
    private static void sousTitre(Ui ui, String t, double y) { texte(ui.g, t, ui.cx(), y, police(13.6, true, 2), "#ff6a6a", 0, null); }
    /** Un réglage qui a deux positions ; rend le y de la suite. */
    private static double bascule(Ui ui, String nom, boolean actif, String oui, String non, double x, double y, double l, Runnable action) {
        ui.bouton(nom + (actif ? oui : non), x + 16, y, l - 32, 35, 13.6, Ui.Style.CONTOUR, action);
        return y + 42;
    }
    private static double reglage(Ui ui, double x, double y, double l, String icone, String nom, double v, DoubleConsumer changer) {
        if (!icone.isEmpty()) ui.emoji(icone, x + 25, y + 17, 13.6);
        ui.gauche(nom, x + (icone.isEmpty() ? 17 : 41), y + 21, 13.6, false, "#dddddd");
        ui.curseur(x + l - 276, y + 17, 256, v, changer);
        return y + 40;
    }
}
