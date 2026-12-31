package jeu.ecrans;

import static jeu.base.Dessin.*;
import awt.Graphics2D;
import java.nio.file.Files;
import java.util.function.DoubleConsumer;
import jeu.Fenetre;
import jeu.base.Confort;
import jeu.base.Langue;
import jeu.miseajour.MiseAJour;
import jeu.base.Playlist;
import jeu.base.Son;
import jeu.commandes.Manette;
import jeu.commandes.Tactile;
import jeu.partie.Conseils;
import jeu.persos.Joueur;
import jeu.progression.Sauvegarde;

/** Le son, les commandes au doigt et la langue. Ouvert depuis le menu ou depuis la partie : il revient d'où il vient. */
public class Options extends EcranListe {
    private static final double SENSIBLE_MIN = 0.7, SENSIBLE_MAX = 2.7, PAS = 50;
    public final Ecran avant;
    private int tapes;
    private long dernier;

    public Options(Fenetre f, Ecran avant) { super(f); this.avant = avant; }
    @Override public void dessinerFond(Graphics2D g, double dt) { if (avant instanceof Menu) super.dessinerFond(g, dt); else avant.dessinerFond(g, 0); }   // en pause, la partie reste derrière
    @Override public void retour() { Sauvegarde.sauver(); f.montrer(avant); }
    @Override public Ecran dessous() { return avant; }

    /** Trois touches de suite sur le titre : la console. */
    @Override public void clic(double x, double y) {
        boolean titre = Math.abs(x - f.ui.cx()) < 120 && y < f.ui.cy() - 150 * Math.min(1, f.ui.h / 410);
        long t = System.nanoTime();
        tapes = !titre ? 0 : t - dernier < 1_000_000_000L ? tapes + 1 : 1;
        dernier = t;
        if (tapes == 3) { tapes = 0; f.montrer(new Console(f, this)); }
    }

    /* ---------- Les rubriques, à gauche ---------- */
    private enum Rubrique {
        SON("SON"), COMMANDES("COMMANDES"), AIDE("AFFICHAGE ET AIDE"), LANGUE("LANGUE");
        final String nom;
        Rubrique(String nom) { this.nom = nom; }
    }
    private Rubrique rubrique = Rubrique.SON;

    @Override public void dessiner(Ui ui) {
        double y = page(ui, "OPTIONS"), x = ui.cx() - Ui.LARGE / 2;
        for (Rubrique r : Rubrique.values()) ui.onglet(r.nom, "", x, y + r.ordinal() * 54, 222, 46, r == rubrique, () -> { rubrique = r; defile = 0; });
        ui.bloc(x + 230, y, Ui.LARGE - 230, Ui.HAUT, Ui.BORD);
        liste(ui, x + 242, y + 10, Ui.LARGE - 254, Ui.HAUT - 20);
    }
    @Override double contenu(Ui ui, double x, double y, double l) {
        l -= 5;
        return switch (rubrique) { case SON -> son(ui, x, y, l); case COMMANDES -> commandes(ui, x, y, l); case AIDE -> aide(ui, x, y, l); case LANGUE -> langues(ui, x, y, l); } - y;
    }
    private double son(Ui ui, double x, double y, double l) {
        y = bascule(ui, "Son : ", Son.actif, "activé", "coupé", x, y, l, () -> { Son.actif = !Son.actif; Sauvegarde.ecrire("son", Son.actif); });
        y = reglage(ui, x, y, l, "musique", "Musique", Son.volumeMusique, pourcent(Son.volumeMusique), v -> { Son.volumeMusique = v; Sauvegarde.poser("volume.musique", Math.round(v * 100)); });
        y = reglage(ui, x, y, l, "effets", "Effets", Son.volumeEffets, pourcent(Son.volumeEffets), v -> { Son.volumeEffets = v; Sauvegarde.poser("volume.effets", Math.round(v * 100)); });
        ui.bloc(x, y, l, 42, Ui.BORD);
        ui.ajuste("Playlist du Hardcore", x + 14, y + 26, 13.5, true, l - 260, "#dddddd", -1);
        for (int i = 0; i < 2; i++) { boolean euro = i == 1; ui.onglet(euro ? "Alternatif" : "Classique", "", x + l - 236 + 116 * i, y + 4, 112, 34, Playlist.eurobeat() == euro, () -> playlist(euro)); }
        y += PAS;
        int n = Playlist.cochees();
        boolean survol = ui.tuile(x, y, l, 42, false, () -> f.montrer(new Jukebox(f, this)));
        ui.gauche("Jukebox", x + 14, y + 26, 13.5, true, survol ? Ui.BLANC : "#dddddd");
        ui.ajuste(n == 0 ? "Playlists habituelles ▶" : n == 1 ? "1 musique choisie ▶" : n + " musiques choisies ▶", x + l - 14, y + 26, 13, true, l - 120, n == 0 ? "#999999" : Ui.OR, 1);
        return y + PAS;
    }
    private static void playlist(boolean eurobeat) {
        Playlist.eurobeat(eurobeat);
        Sauvegarde.ecrire("musique.hardcore", eurobeat ? "eurobeat" : "classique");
        Son.choixChange();
    }
    private double commandes(Ui ui, double x, double y, double l) {
        y = choix(ui, "Déplacement : ", Tactile.joystick ? "joystick" : "le perso suit le pouce", x, y, l, () -> { Tactile.joystick = !Tactile.joystick; Sauvegarde.ecrire("tactile.joystick", Tactile.joystick); });
        if (!Tactile.joystick) y = reglage(ui, x, y, l, "", "Sensibilité du pouce", (Tactile.sensibilite - SENSIBLE_MIN) / (SENSIBLE_MAX - SENSIBLE_MIN), "",
            v -> { Tactile.sensibilite = SENSIBLE_MIN + v * (SENSIBLE_MAX - SENSIBLE_MIN); Sauvegarde.poser("tactile.sensibilite", Math.round(Tactile.sensibilite * 100)); });
        y = choix(ui, "Bouton de tir : ", Tactile.gaucher ? "à gauche" : "à droite", x, y, l, () -> { Tactile.gaucher = !Tactile.gaucher; Sauvegarde.ecrire("tactile.gaucher", Tactile.gaucher); });
        y = bascule(ui, "Tir automatique : ", Joueur.tirAuto, "activé", "désactivé", x, y, l, () -> { Joueur.tirAuto = !Joueur.tirAuto; Sauvegarde.ecrire("tirAuto", Joueur.tirAuto); });
        return bascule(ui, "Vibrations : ", Manette.vibrations, "activées", "coupées", x, y, l,
            () -> { Manette.vibrations = !Manette.vibrations; Sauvegarde.ecrire("vibrations", Manette.vibrations); Manette.vibrer(0.5, 120); });
    }
    private double aide(Ui ui, double x, double y, double l) {
        y = bascule(ui, "Conseils du sergent : ", Conseils.actifs, "activés", "coupés", x, y, l, () -> { Conseils.actifs = !Conseils.actifs; Sauvegarde.ecrire("conseils", Conseils.actifs); });
        y = bascule(ui, "Secousses et flashs : ", !Confort.reduit, "normaux", "réduits", x, y, l, () -> { Confort.reduit = !Confort.reduit; Sauvegarde.ecrire("confort", Confort.reduit); });
        y = bascule(ui, "Prévenir des nouvelles versions : ", MiseAJour.actives, "oui", "non", x, y, l, MiseAJour::basculer);
        if (MiseAJour.neuve != null) { ui.bouton("TÉLÉCHARGER LA VERSION " + MiseAJour.neuve, x + 4, y, l - 8, 42, 14.4, Ui.Style.PLEIN, () -> f.ouvrirPage(MiseAJour.LIEN)); y += 50; }
        double b = (l - 16) / 2;
        ui.bouton("Quoi de neuf ?", x + 4, y, b, 42, 13.6, Ui.Style.CONTOUR, () -> f.montrer(new QuoiDeNeuf(f, this)));
        ui.bouton("Signaler un problème", x + 12 + b, y, b, 42, 13.6, Ui.Style.CONTOUR, () -> f.montrer(new Signaler()));
        ui.gauche(MiseAJour.etat(), x + 12, y + 64, 11.5, false, "#999999");
        return y + 72;
    }
    /** (Une langue pas encore apprise n'apparaît pas du tout : c'est une surprise.) */
    private double langues(Ui ui, double x, double y, double l) {
        for (Langue langue : Langue.TOUTES) if (langue.connue()) {
            boolean ici = langue.choisie(), survol = ui.tuile(x, y, l, 42, ici, () -> { Langue.choisir(langue.code); Sauvegarde.ecrire("langue", langue.code); });
            ui.gauche(Langue.fixe(langue.nom), x + 14, y + 26, 14, true, ici ? Ui.OR : survol ? Ui.BLANC : "#dddddd");
            if (ici) ui.droite("✓", x + l - 14, y + 26, 15, true, Ui.OR);
            y += PAS;
        }
        return y;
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

    /** Un réglage qui a deux positions, avec son interrupteur ; comme les suivants, rend le y de la suite. */
    private static double bascule(Ui ui, String nom, boolean actif, String oui, String non, double x, double y, double l, Runnable action) {
        boolean survol = ui.tuile(x, y, l, 42, false, action);
        ui.ajuste(nom + (actif ? oui : non), x + 14, y + 26, 13.5, true, l - 84, survol ? Ui.BLANC : "#dddddd", -1);
        arrondi(ui.g, x + l - 58, y + 11, 44, 20, 10, actif ? "#3f9a4a" : "#555555");
        couleur(ui.g, Ui.BLANC);
        ovale(ui.g, x + l - (actif ? 24 : 48), y + 21, 8, 8);
        return y + PAS;
    }
    /** Un choix entre deux façons de faire : ni l'une ni l'autre n'est « éteinte ». */
    private static double choix(Ui ui, String nom, String valeur, double x, double y, double l, Runnable action) {
        boolean survol = ui.tuile(x, y, l, 42, false, action);
        ui.ajuste(nom + valeur, x + 14, y + 26, 13.5, true, l - 50, survol ? Ui.BLANC : "#dddddd", -1);
        ui.droite("▶", x + l - 14, y + 26, 13, true, survol ? Ui.OR : "#888888");
        return y + PAS;
    }
    private static String pourcent(double v) { return Math.round(v * 100) + " %"; }
    private static double reglage(Ui ui, double x, double y, double l, String icone, String nom, double v, String valeur, DoubleConsumer changer) {
        ui.bloc(x, y, l, 42, Ui.BORD);
        if (!icone.isEmpty()) ui.emoji(icone, x + 22, y + 21, 15);
        ui.ajuste(nom, x + (icone.isEmpty() ? 14 : 40), y + 26, 13.5, true, 145, "#dddddd", -1);
        ui.curseur(x + 180, y + 21, l - 244, v, changer);
        ui.droite(valeur, x + l - 14, y + 26, 13, true, Ui.OR);
        return y + PAS;
    }
}
