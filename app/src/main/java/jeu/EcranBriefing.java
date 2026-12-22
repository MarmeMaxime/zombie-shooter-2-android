package jeu;

import static jeu.Dessin.*;
import awt.Font;
import awt.Graphics2D;

/** L'écran « ? » : les commandes au doigt, et l'entraînement à refaire. */
final class EcranBriefing extends EcranListe {
    private static final Font TOUCHE = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    EcranBriefing(Fenetre f) { super(f); }

    @Override public void dessiner(Ui ui) {
        ui.voile(0, 0, 0, 0.9);
        double y = ui.carte(560, 384, "MISSION BRIEFING", 36), x = ui.cx() - 258;
        liste(ui, x, y + 58, 516, 262);
        ui.bouton("🎯 ENTRAÎNEMENT", x, y + 330, 252, 42, 16, Ui.Style.DORE, f::entrainer);
        ui.parDefaut();
        ui.bouton("À L'ATTAQUE !", x + 264, y + 330, 252, 42, 16, Ui.Style.PLEIN, this::retour);
    }
    @Override double contenu(Ui ui, double x, double y, double l) {
        double haut = y;
        y = ligne(ui, x, y, l, "SE DÉPLACER", "", "Glisse un pouce ↑ ↓");
        y = ligne(ui, x, y, l, "TIRER", "", "Reste appuyé en face");
        y = ligne(ui, x, y, l, "POUVOIR SPÉCIAL", "(QUAND LA ★ EST PLEINE)", "★");
        y = ligne(ui, x, y, l, "ACHETER VIE", "(SI SCORE VERT)", "❤");
        y = ligne(ui, x, y, l, "PAUSE", "", "⏸ ou retour");
        y = ligne(ui, x, y, l, "SUITE D'UNE DISCUSSION", "", "Touche l'écran");
        ui.texte("Toutes les 3 min, un boss débarque : esquive ses attaques.", x + l / 2, y + 14, 11.5, false, Ui.GRIS);
        ui.texte("Tes points rapportent des 💀 pour ouvrir des caisses.", x + l / 2, y + 32, 11.5, false, Ui.GRIS);
        return y + 42 - haut;
    }
    private double ligne(Ui ui, double x, double y, double l, String action, String note, String geste) {
        Graphics2D g = ui.g;
        ui.zone(x, y, l, 46, false, null);   // (une étape à la manette, pour faire défiler)
        arrondi(g, x, y, l, 46, 8, "#222222");
        double large = Math.max(40, largeur(g, geste, TOUCHE) + 22);
        arrondi(g, x + 12, y + 8, large, 30, 6, "#999999");
        arrondi(g, x + 12, y + 8, large, 27, 6, "#e0e0e0");
        texte(g, geste, x + 12 + large / 2, y + 26, TOUCHE, "#333333", 0, null);
        ui.droite(action, x + l - 14, y + (note.isEmpty() ? 28 : 21), 13.6, true, Ui.BLANC);
        ui.droite(note, x + l - 14, y + 37, 10.1, false, "#00ff00");
        return y + 53;
    }
}
