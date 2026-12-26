package jeu.commandes;

import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

/** Une manette Bluetooth ou USB, dite par Android ; elle compte comme branchée à partir de son premier bouton. Les vibrations, elles, sont celles du téléphone. */
public final class ManetteAndroid implements Manette.Source {
    private final Vibrator vibreur;
    private volatile int appareil = -1, boutons, croix;
    private volatile double axeX, axeY;
    private long verifiee;

    public ManetteAndroid(Vibrator v) { vibreur = v; }

    @Override public Manette.Etat lire() {
        if (appareil < 0) return null;
        if (System.nanoTime() > verifiee) {
            verifiee = System.nanoTime() + 1_000_000_000L;
            if (InputDevice.getDevice(appareil) == null) { appareil = -1; boutons = croix = 0; axeX = axeY = 0; return null; }
        }
        return new Manette.Etat(boutons | croix, axeX, axeY);
    }
    @Override public void vibrer(double force) {
        if (vibreur == null) return;
        if (force <= 0) vibreur.cancel(); else vibreur.vibrate(VibrationEffect.createOneShot(1000, (int) Math.max(1, Math.min(255, 40 + 215 * force))));
    }
    /** Un bouton ; rend true si c'en est un de manette. */
    public boolean touche(KeyEvent e, boolean appui) {
        if (!e.isFromSource(InputDevice.SOURCE_GAMEPAD) && !e.isFromSource(InputDevice.SOURCE_JOYSTICK)) return false;
        Manette.Bouton b = switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_BUTTON_A -> Manette.Bouton.A;
            case KeyEvent.KEYCODE_BUTTON_B -> Manette.Bouton.B;
            case KeyEvent.KEYCODE_BUTTON_X -> Manette.Bouton.X;
            case KeyEvent.KEYCODE_BUTTON_Y -> Manette.Bouton.Y;
            case KeyEvent.KEYCODE_BUTTON_L1 -> Manette.Bouton.LB;
            case KeyEvent.KEYCODE_BUTTON_R1 -> Manette.Bouton.RB;
            case KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> Manette.Bouton.GACHETTE;
            case KeyEvent.KEYCODE_BUTTON_START -> Manette.Bouton.START;
            case KeyEvent.KEYCODE_DPAD_UP -> Manette.Bouton.HAUT;
            case KeyEvent.KEYCODE_DPAD_DOWN -> Manette.Bouton.BAS;
            case KeyEvent.KEYCODE_DPAD_LEFT -> Manette.Bouton.GAUCHE;
            case KeyEvent.KEYCODE_DPAD_RIGHT -> Manette.Bouton.DROITE;
            default -> null;
        };
        if (b == null) return false;
        appareil = e.getDeviceId();
        boutons = appui ? boutons | b.masque : boutons & ~b.masque;
        return true;
    }
    /** Le stick, la croix et les gâchettes. */
    public boolean bouger(MotionEvent e) {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.getActionMasked() != MotionEvent.ACTION_MOVE) return false;
        appareil = e.getDeviceId();
        axeX = e.getAxisValue(MotionEvent.AXIS_X);
        axeY = e.getAxisValue(MotionEvent.AXIS_Y);
        float x = e.getAxisValue(MotionEvent.AXIS_HAT_X), y = e.getAxisValue(MotionEvent.AXIS_HAT_Y);
        croix = (y < -0.5 ? Manette.Bouton.HAUT.masque : y > 0.5 ? Manette.Bouton.BAS.masque : 0) | (x < -0.5 ? Manette.Bouton.GAUCHE.masque : x > 0.5 ? Manette.Bouton.DROITE.masque : 0)
            | (Math.max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS)) > 0.12 ? Manette.Bouton.GACHETTE.masque : 0);
        return true;
    }
}
