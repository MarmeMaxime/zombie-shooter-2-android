package jeu;

import static jeu.Dessin.*;
import awt.Graphics2D;
import java.nio.file.Files;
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
    @Override public Ecran dessous() { return avant; }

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
        y = bascule(ui, "Secousses et flashs : ", Confort.reduit, "réduits", "normaux", x, y, l, () -> { Confort.reduit = !Confort.reduit; Sauvegarde.ecrire("confort", Confort.reduit); });
        y = bascule(ui, "Prévenir des nouvelles versions : ", MiseAJour.actives, "oui", "non", x, y, l, MiseAJour::basculer);
        if (MiseAJour.neuve != null) { ui.bouton("TÉLÉCHARGER LA VERSION " + MiseAJour.neuve, x + 16, y, l - 32, 40, 14.4, Ui.Style.PLEIN, () -> f.ouvrirPage(MiseAJour.LIEN)); y += 47; }

        ui.bouton("Quoi de neuf ?", x + 16, y, (l - 38) / 2, 35, 13.6, Ui.Style.CONTOUR, () -> f.montrer(new QuoiDeNeuf(f, this)));
        ui.bouton("Signaler un problème", x + 22 + (l - 38) / 2, y, (l - 38) / 2, 35, 13.6, Ui.Style.CONTOUR, () -> f.montrer(new Signaler()));
        y += 42;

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
    /** Prépare l'envoi d'erreurs.txt : rien ne part sans que le joueur ait choisi à qui. */
    private final class Signaler extends Menu {
        private final boolean erreurs = Files.exists(Sauvegarde.erreurs());
        Signaler() { super(Options.this.f); }
        @Override public Ecran dessous() { return Options.this; }
        @Override public void dessinerFond(Graphics2D g, double dt) { Options.this.dessinerFond(g, dt); }
        @Override public void retour() { f.montrer(Options.this); }
        @Override public void dessiner(Ui ui) {
            ui.voile(0, 0, 0, 0.85);
            double y = ui.carte(640, 314, "SIGNALER UN PROBLÈME", 32.5), x = ui.cx() - 300;
            y = paragraphe(ui.g, "Raconte ce que tu faisais quand c'est arrivé à la personne qui t'a donné le jeu.", ui.cx(), y + 82, 570, 20, police(14.4, false, 0), Ui.BLANC, 0);
            y = paragraphe(ui.g, erreurs ? "Le jeu a noté des erreurs : partage aussi ce fichier avec elle." : "Le jeu n'a noté aucune erreur : ton explication suffit. Une capture d'écran aide aussi.", ui.cx(), y + 30, 570, 20, police(14.4, false, 0), Ui.OR, 0);
            ui.texte("Rien n'est envoyé tout seul.", ui.cx(), y + 32, 12, false, "#888888");
            y = ui.cy() + 157 - 60;
            ui.parDefaut();
            if (erreurs) ui.bouton("PARTAGER LE FICHIER", x, y, 296, 42, 14.4, Ui.Style.PLEIN, f::partagerErreurs);
            ui.bouton("RETOUR", erreurs ? x + 304 : x, y, erreurs ? 296 : 600, 42, 14.4, Ui.Style.CONTOUR, this::retour);
        }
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
