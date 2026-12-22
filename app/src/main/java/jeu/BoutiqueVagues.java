package jeu;

import static jeu.Dessin.*;
import awt.Graphics2D;

/** La boutique entre deux vagues, étalée en largeur : sur un téléphone, celle de Windows serait trop petite à lire. */
final class BoutiqueVagues {
    /** prete : faux la première seconde ; on tirait encore, rien ne doit s'acheter ni la fermer. */
    static void dessiner(Ui ui, Partie p, boolean prete, Runnable suivante) {
        Vagues v = p.vagues;
        Graphics2D g = ui.g;
        ui.voile(0, 0, 0, 0.8);
        double y = ui.carte(776, 386, "VAGUE " + v.numero + " TERMINÉE", 27), x = ui.cx() - 366, l = 344, d = x + l + 20, ld = 368;
        ui.texte("Une amélioration", x + l / 2, y + 63, 14.4, true, Ui.OR);
        int n = v.propositions.size();
        double la = (l - 10 * (n - 1)) / n;
        for (int i = 0; i < n; i++) amelioration(ui, v, prete, v.propositions.get(i), x + i * (la + 10), y + 74, la);
        ui.texte("Objets : ils servent une fois", d + ld / 2, y + 63, 14.4, true, Ui.OR);
        double h = (236.0 - 6 * (v.objets.size() - 1)) / v.objets.size();
        for (int i = 0; i < v.objets.size(); i++) objet(ui, v, prete, v.objets.get(i), d, y + 74 + i * (h + 6), ld, h);

        boolean vie = p.viePossible();
        double yv = y + 248;
        if (ui.zone(x, yv, l, 40, vie && prete, () -> { if (p.acheterVie()) Son.effet("pouvoirPret"); })) rect(g, x, yv, l, 40, "#33290f");
        alpha(g, vie ? 1 : 0.45);
        ui.cadre(x, yv, l, 40, 2, Ui.BLANC);
        ui.emoji("vie", x + 21, yv + 20, 13.6);
        ui.gauche("Acheter une vie (" + p.vies + ")", x + 38, yv + 25, 12.8, false, Ui.BLANC);
        ui.droite(p.prixVie + " pts", x + l - 12, yv + 25, 12.8, true, Ui.OR);
        alpha(g, 1);
        ui.texte("Points : " + p.score, x + l / 2, y + 306, 14.4, true, Ui.OR);
        ui.texte(v.suite(), ui.cx(), y + 325, 12.8, true, "#8fc0ff");
        ui.parDefaut();
        boolean survol = ui.zone(x, y + 334, 732, 42, prete, suivante) && prete;
        alpha(g, prete ? 1 : 0.4);
        rect(g, x, y + 334, 732, 42, survol ? "#ff5a5a" : Ui.ROUGE);
        ui.texte("VAGUE SUIVANTE ▶", ui.cx(), y + 360.5, 19.2, true, Ui.BLANC);
        alpha(g, 1);
    }
    private static void amelioration(Ui ui, Vagues v, boolean prete, Vagues.Amelioration a, double x, double y, double l) {
        boolean prise = a == v.choisie, possible = v.abordable(a), survol = ui.zone(x, y, l, 164, possible && prete, () -> v.choisir(a)) && possible && prete;
        double m = x + l / 2;
        alpha(ui.g, prise || possible ? 1 : v.choisie != null ? 0.3 : 0.45);
        if (prise || survol) rect(ui.g, x, y, l, 164, "#33290f");
        ui.cadre(x, y, l, 164, 2, prise || survol ? Ui.OR : "#6a5a2c");
        ui.emoji(a.icone, m, y + 25, 25);
        double s = paragraphe(ui.g, a.nom, m, y + 57, l - 14, 15, police(13.6, true, 0), Ui.BLANC, 0);
        texte(ui.g, "●".repeat(a.niveau) + "○".repeat(Math.max(0, a.max - a.niveau)), m, s + 2, police(12, false, 2), Ui.OR, 0, null);
        paragraphe(ui.g, a.description, m, s + 20, l - 16, 14.5, police(11.5, false, 0), Ui.GRIS, 0);
        ui.texte(prise ? "Acheté" : a.prix() == 0 ? "Gratuit" : a.prix() + " pts", m, y + 154, 13.6, true, !prise && v.choisie == null && !possible ? "#ff6b6b" : Ui.OR);
        alpha(ui.g, 1);
    }
    private static void objet(Ui ui, Vagues v, boolean prete, Vagues.Objet o, double x, double y, double l, double h) {
        boolean pret = v.enService(o), possible = v.possible(o);
        if (ui.zone(x, y, l, h, possible && prete, () -> v.acheter(o)) && possible && prete) rect(ui.g, x, y, l, h, "#33290f");
        alpha(ui.g, pret || possible ? 1 : 0.45);
        ui.cadre(x, y, l, h, 2, pret ? "#6fbf4a" : Ui.BLANC);
        ui.emoji(o.icone, x + 24, y + h / 2, 20);
        ui.gauche(o.nom, x + 46, y + 18, 12.8, true, Ui.BLANC);
        ui.droite(pret ? "En réserve" : o.prix() + " pts", x + l - 10, y + 18, 12.8, true, pret ? "#6fbf4a" : Ui.OR);
        paragraphe(ui.g, o.description, x + 46, y + 33, l - 56, 13, police(11, false, 0), "#aaaaaa", -1);
        alpha(ui.g, 1);
    }
    private BoutiqueVagues() { }
}
