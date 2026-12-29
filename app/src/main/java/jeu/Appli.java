package jeu;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Vibrator;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.window.OnBackInvokedDispatcher;
import awt.Font;
import awt.event.KeyEvent;
import awt.son.SourceDataLine;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import jeu.base.Album;
import jeu.base.Anciens;
import jeu.base.MiseAJour;
import jeu.commandes.ManetteAndroid;
import jeu.progression.Progres;
import jeu.progression.Sauvegarde;

/** L'appli Android : son écran, et tout ce que le téléphone envoie (doigts, retour, clavier, manette). Le jeu, lui, tourne dans Fenetre. */
public final class Appli extends Activity implements SurfaceHolder.Callback {
    private static final int OUVRIR = 1, ENREGISTRER = 2;
    private static Fenetre jeu;                    // il survit si Android recrée l'activité
    private Toile toile;
    private AudioFocusRequest priorite;
    private Path aEnregistrer;
    private static Consumer<Path> suite;           // ce que le jeu attend du fichier choisi

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        if (jeu == null) {
            System.setProperty("sauvegarde", new File(getFilesDir(), "sauvegarde.properties").getPath());
            Font.charger(getAssets());
            Album.galerie = getApplicationContext().getContentResolver();
            jeu = new Fenetre(new ManetteAndroid((Vibrator) getSystemService(Context.VIBRATOR_SERVICE)));
        }
        jeu.appli = this;
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        toile = new Toile(this);
        toile.getHolder().addCallback(this);
        setContentView(toile);
        toile.requestFocus();
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, jeu::reculer);
    }
    @Override public void onBackPressed() { jeu.reculer(); }   // (avant Android 13)

    /* ---------- Devant, derrière ---------- */
    @Override protected void onResume() {
        super.onResume();
        pleinEcran();
        if (priorite == null) priorite = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).setOnAudioFocusChangeListener(c -> { }).build();
        ((AudioManager) getSystemService(AUDIO_SERVICE)).requestAudioFocus(priorite);
        SourceDataLine.endormir(false);
        jeu.visible(true);
    }
    @Override protected void onPause() {
        jeu.visible(false);                        // met la partie en pause et sauvegarde
        SourceDataLine.endormir(true);
        ((AudioManager) getSystemService(AUDIO_SERVICE)).abandonAudioFocusRequest(priorite);
        super.onPause();
    }
    @Override protected void onDestroy() { if (jeu.appli == this) jeu.appli = null; super.onDestroy(); }
    @Override public void onWindowFocusChanged(boolean oui) { super.onWindowFocusChanged(oui); if (oui) pleinEcran(); }
    /** Cache les barres du téléphone ; un glissement depuis le bord les fait revenir un instant. */
    @SuppressWarnings("deprecation") private void pleinEcran() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c == null) return;
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsets.Type.systemBars());
        } else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override public void surfaceCreated(SurfaceHolder s) { }
    @Override public void surfaceChanged(SurfaceHolder s, int format, int l, int h) { jeu.surface(s.getSurface(), l, h); }
    @Override public void surfaceDestroyed(SurfaceHolder s) { jeu.surface(null, 0, 0); }

    /* ---------- L'écran : les doigts, le clavier, la manette ---------- */
    private static final class Toile extends SurfaceView {
        boolean ecrit;                             // seulement dans la console
        Toile(Context c) { super(c); setFocusable(true); setFocusableInTouchMode(true); setDefaultFocusHighlightEnabled(false); }

        @Override protected void onLayout(boolean change, int g, int h, int d, int b) {
            super.onLayout(change, g, h, d, b);
            setSystemGestureExclusionRects(List.of(new Rect(0, 0, d - g, b - h)));   // un pouce qui part du bord ne doit pas faire « retour »
        }
        @Override public WindowInsets onApplyWindowInsets(WindowInsets i) {
            DisplayCutout trou = i.getDisplayCutout();                                // la caméra, le même espace des deux côtés
            int bord = trou == null ? 0 : Math.max(trou.getSafeInsetLeft(), trou.getSafeInsetRight());
            jeu.marges(bord, Build.VERSION.SDK_INT >= 30 ? i.getInsets(WindowInsets.Type.ime()).bottom : 0);
            return i;
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int n = e.getActionIndex(), id = e.getPointerId(n);
            float x = e.getX(n), y = e.getY(n);
            long t = e.getEventTime();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> { requestUnbufferedDispatch(e); jeu.faire(() -> jeu.poser(id, x, y, t)); }
                case MotionEvent.ACTION_MOVE -> {
                    for (int k = 0; k < e.getPointerCount(); k++) { int q = e.getPointerId(k); float qx = e.getX(k), qy = e.getY(k); jeu.faire(() -> jeu.bouger(q, qx, qy, t)); }
                }
                case MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> jeu.faire(() -> jeu.lever(id, x, y, t));
                case MotionEvent.ACTION_CANCEL -> jeu.faire(jeu::annuler);
                default -> { return false; }
            }
            return true;
        }
        @Override public boolean onGenericMotionEvent(MotionEvent e) { return jeu.source.bouger(e) || super.onGenericMotionEvent(e); }
        @Override public boolean onKeyDown(int code, android.view.KeyEvent e) {
            if (jeu.source.touche(e, true)) return true;
            int c = traduire(code);
            if (c == 0 && ecrit && e.getUnicodeChar() > 0) { taper(e); return true; }   // dans la console : / et les autres signes
            if (c == 0) return super.onKeyDown(code, e);
            if (e.getRepeatCount() == 0) jeu.faire(() -> jeu.touche(c, true));
            taper(e);
            return true;
        }
        @Override public boolean onKeyUp(int code, android.view.KeyEvent e) {
            if (jeu.source.touche(e, false)) return true;
            int c = traduire(code);
            if (c == 0) return super.onKeyUp(code, e);
            jeu.faire(() -> jeu.touche(c, false));
            return true;
        }
        private static void taper(android.view.KeyEvent e) {
            char c = e.getKeyCode() == android.view.KeyEvent.KEYCODE_DEL ? '\b' : (char) e.getUnicodeChar();
            if (c >= ' ' || c == '\b') jeu.faire(() -> jeu.ecran().caractere(c));
        }
        /** Un clavier branché (ou celui de l'écran) : les numéros d'Android deviennent ceux de Java. */
        private static int traduire(int code) {
            return switch (code) {
                case android.view.KeyEvent.KEYCODE_DPAD_UP -> KeyEvent.VK_UP;
                case android.view.KeyEvent.KEYCODE_DPAD_DOWN -> KeyEvent.VK_DOWN;
                case android.view.KeyEvent.KEYCODE_DPAD_LEFT -> KeyEvent.VK_LEFT;
                case android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> KeyEvent.VK_RIGHT;
                case android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER, android.view.KeyEvent.KEYCODE_DPAD_CENTER -> KeyEvent.VK_ENTER;
                case android.view.KeyEvent.KEYCODE_ESCAPE -> KeyEvent.VK_ESCAPE;
                case android.view.KeyEvent.KEYCODE_SPACE -> KeyEvent.VK_SPACE;
                case android.view.KeyEvent.KEYCODE_TAB -> KeyEvent.VK_TAB;
                case android.view.KeyEvent.KEYCODE_SHIFT_LEFT, android.view.KeyEvent.KEYCODE_SHIFT_RIGHT -> KeyEvent.VK_SHIFT;
                case android.view.KeyEvent.KEYCODE_DEL -> KeyEvent.VK_BACK_SPACE;
                default -> code >= android.view.KeyEvent.KEYCODE_A && code <= android.view.KeyEvent.KEYCODE_Z ? 'A' + code - android.view.KeyEvent.KEYCODE_A
                    : code >= android.view.KeyEvent.KEYCODE_0 && code <= android.view.KeyEvent.KEYCODE_9 ? '0' + code - android.view.KeyEvent.KEYCODE_0 : 0;
            };
        }

        /* Le clavier de l'écran, pour la console */
        @Override public boolean onCheckIsTextEditor() { return ecrit; }
        @Override public InputConnection onCreateInputConnection(EditorInfo i) {
            if (!ecrit) return null;
            i.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
            i.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_ACTION_SEND;
            return new BaseInputConnection(this, false) {
                private String encours = "";      // un mot que le clavier n'a pas fini de proposer
                private void remplacer(String t) {
                    int memes = 0;
                    while (memes < t.length() && memes < encours.length() && t.charAt(memes) == encours.charAt(memes)) memes++;
                    String s = "\b".repeat(encours.length() - memes) + t.substring(memes);
                    jeu.faire(() -> { for (char c : s.toCharArray()) if (c == '\n') entree(); else jeu.ecran().caractere(c); });
                    encours = t;
                }
                @Override public boolean setComposingText(CharSequence t, int p) { remplacer(t.toString()); return true; }
                @Override public boolean commitText(CharSequence t, int p) { remplacer(t.toString()); encours = ""; return true; }
                @Override public boolean finishComposingText() { encours = ""; return true; }
                @Override public boolean deleteSurroundingText(int avant, int apres) { jeu.faire(() -> { for (int k = 0; k < avant; k++) jeu.ecran().caractere('\b'); }); return true; }
                @Override public boolean performEditorAction(int a) { jeu.faire(this::entree); return true; }
                private void entree() { jeu.touche(KeyEvent.VK_ENTER, true); jeu.touche(KeyEvent.VK_ENTER, false); }
            };
        }
    }
    void ouvrirPage(String adresse) {
        runOnUiThread(() -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(adresse))); }
            catch (android.content.ActivityNotFoundException e) { System.err.println("Pas de navigateur : " + e.getMessage()); }
        });
    }
    void ouvrirPhoto(String nom, Runnable rate) {
        new Thread(() -> {                                  // (la galerie peut être lente à répondre)
            Uri u = Album.adresse(nom);
            runOnUiThread(() -> {
                try { if (u == null) rate.run(); else startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "image/png").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
                catch (android.content.ActivityNotFoundException e) { System.err.println("Pas de galerie : " + e.getMessage()); rate.run(); }
            });
        }, "galerie").start();
    }
    /** Ouvre le menu de partage avec erreurs.txt : c'est le joueur qui choisit à qui l'envoyer. */
    void partagerErreurs() {
        runOnUiThread(() -> {
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, Partage.ERREURS).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .putExtra(Intent.EXTRA_SUBJECT, "Zombie Shooter 2")
                .putExtra(Intent.EXTRA_TEXT, "Zombie Shooter 2, version " + MiseAJour.VERSION + ", Android " + Build.VERSION.RELEASE + ", " + Build.MODEL);
            i.setClipData(ClipData.newRawUri("erreurs.txt", Partage.ERREURS));   // (c'est lui qui donne le droit de lire)
            startActivity(Intent.createChooser(i, null));
        });
    }
    void clavier(boolean montrer) {
        runOnUiThread(() -> {
            InputMethodManager m = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            toile.ecrit = montrer;
            toile.requestFocus();
            m.restartInput(toile);
            if (montrer) m.showSoftInput(toile, 0); else m.hideSoftInputFromWindow(toile.getWindowToken(), 0);
        });
    }

    /* ---------- Les fichiers de sauvegarde ---------- */
    /** Demande un fichier au joueur ; la suite reçoit une copie qui a la même fin de nom (« .json » : version navigateur). */
    void choisirFichier(boolean ouvrir, String nom, Consumer<Path> ensuite) {
        runOnUiThread(() -> {
            suite = ensuite;
            Intent i = new Intent(ouvrir ? Intent.ACTION_OPEN_DOCUMENT : Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(ouvrir ? "*/*" : "application/octet-stream");
            if (!ouvrir) i.putExtra(Intent.EXTRA_TITLE, nom);
            try { startActivityForResult(i, ouvrir ? OUVRIR : ENREGISTRER); }
            catch (android.content.ActivityNotFoundException e) { System.err.println("Pas de choix de fichier : " + e.getMessage()); }
        });
    }
    @Override protected void onActivityResult(int quoi, int resultat, Intent i) {
        if (resultat != RESULT_OK || i == null || i.getData() == null || suite == null) return;
        Uri uri = i.getData();
        Consumer<Path> ensuite = suite;
        suite = null;
        jeu.faire(() -> {
            Path copie = getCacheDir().toPath().resolve("echange.properties");
            try {
                if (quoi == ENREGISTRER) {
                    ensuite.accept(copie);
                    try (OutputStream o = getContentResolver().openOutputStream(uri, "wt")) { Files.copy(copie, o); }
                } else {
                    byte[] octets;
                    try (InputStream e = getContentResolver().openInputStream(uri)) { octets = Anciens.tout(e); }
                    int k = 0;
                    while (k < octets.length && (octets[k] <= ' ')) k++;          // (les espaces, et la marque de début de certains fichiers)
                    if (k < octets.length && octets[k] == '{') copie = copie.resolveSibling("echange.json");
                    Files.write(copie, octets);
                    ensuite.accept(copie);
                }
            } catch (IOException | SecurityException e) {
                Sauvegarde.noter(e);
                Progres.annoncer("Impossible de lire ou d'écrire ce fichier.");
            } finally { try { Files.deleteIfExists(copie); } catch (IOException e) { System.err.println(e.getMessage()); } }
        });
    }
}
