package jeu.miseajour;

import jeu.Fenetre;
import jeu.ecrans.Ui;

/** Dans le menu, sous les boutons du coin : de quoi télécharger la nouvelle version sans passer par les options. */
public final class PanneauMiseAJour {
    public static void dessiner(Ui ui, Fenetre f) {
        if (MiseAJour.neuve != null) ui.colore("TÉLÉCHARGER LA " + MiseAJour.neuve, ui.bord() - 200, 70, 188, 38, 12.8, "#1a1608", Ui.OR, Ui.OR, () -> f.ouvrirPage(MiseAJour.LIEN));
    }
    private PanneauMiseAJour() { }
}
