package jeu.miseajour;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import jeu.base.Version;
import jeu.progression.Progres;
import jeu.progression.Sauvegarde;

/** Au lancement, on lit le numéro de la dernière version publiée pour les joueurs. Android ne laisse pas une appli se remplacer toute seule :
 *  si une nouvelle est sortie, on le dit, et les options ont un bouton pour la télécharger. Rien n'est envoyé sur le joueur. */
public final class MiseAJour {
    private static final String PUBLIEES = "https://github.com/MarmeMaxime/zombie-shooter-2-android/releases/latest";
    public static final String LIEN = PUBLIEES + "/download/Zombie-Shooter-2.apk";
    private static final Pattern ETIQUETTE = Pattern.compile("/tag/v(\\d{1,4}(?:\\.\\d{1,4}){1,3})$");

    public static boolean actives = true;
    public static volatile String neuve;                  // le numéro de la nouvelle version (null : on a la dernière)
    private static volatile boolean cherche;
    private static Consumer<Runnable> fil;         // Fenetre.faire : les annonces se font entre deux images

    public static String etat() { return "Version " + Version.ACTUELLE; }
    public static void demarrer(Consumer<Runnable> filDuJeu) {
        fil = filDuJeu;
        if (actives) chercher();
    }
    public static void basculer() {
        actives = !actives;
        Sauvegarde.ecrire("maj", actives);
        if (actives) chercher(); else neuve = null;
    }
    private static void chercher() {
        if (cherche) return;
        cherche = true;
        Thread t = new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(PUBLIEES).openConnection();
                c.setInstanceFollowRedirects(false);   // l'adresse vers laquelle GitHub renvoie finit par le numéro : rien d'autre à lire
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                String ou = c.getHeaderField("Location");
                c.disconnect();
                Matcher m = ETIQUETTE.matcher(ou == null ? "" : ou);
                if (!m.find() || !Version.plusRecente(m.group(1), Version.ACTUELLE)) return;
                String v = m.group(1);
                fil.accept(() -> { if (actives) { neuve = v; Progres.annoncer("La version " + v + " est sortie : elle se télécharge dans les options."); } });
            } catch (IOException | RuntimeException e) { System.err.println("Mise à jour : " + e); }   // (pas de réseau : tant pis)
            finally { cherche = false; }
        }, "mise à jour");
        t.setDaemon(true);
        t.start();
    }
    private MiseAJour() { }
}
