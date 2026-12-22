package jeu;

import fr.marme.zombieshooter2.BuildConfig;

/** Sur Android, une nouvelle version est un nouveau fichier à installer : il n'y a que son numéro à dire. */
final class MiseAJour {
    static final String VERSION = BuildConfig.VERSION_NAME;
    static String etat() { return "Version " + VERSION; }
    static void demarrer() {
        String vue = Sauvegarde.lire("versionVue", "");
        if (vue.equals(VERSION)) return;
        Sauvegarde.ecrire("versionVue", VERSION);
        if (!vue.isEmpty()) Progres.annoncer("Le jeu est passé à la version " + VERSION);
    }
    private MiseAJour() { }
}
