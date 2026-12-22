package awt.son;

import android.media.AudioAttributes;
import android.media.AudioTrack;

/** La sortie son. Quand l'appli passe derrière une autre, elle se tait et fait attendre le mélangeur : rien n'est perdu, rien ne consomme. */
public final class SourceDataLine implements AutoCloseable {
    private static final Object VERROU = new Object();
    private static boolean endormie;
    private AudioTrack piste;

    public static void endormir(boolean oui) { synchronized (VERROU) { endormie = oui; VERROU.notifyAll(); } }

    public void open(AudioFormat f, int tampon) throws LineUnavailableException {
        int canaux = f.canaux() == 1 ? android.media.AudioFormat.CHANNEL_OUT_MONO : android.media.AudioFormat.CHANNEL_OUT_STEREO, bits = android.media.AudioFormat.ENCODING_PCM_16BIT;
        try {
            piste = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new android.media.AudioFormat.Builder().setSampleRate(f.frequence()).setEncoding(bits).setChannelMask(canaux).build())
                .setBufferSizeInBytes(Math.max(tampon, AudioTrack.getMinBufferSize(f.frequence(), canaux, bits)))
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build();
        } catch (UnsupportedOperationException | IllegalArgumentException e) { throw new LineUnavailableException(e.getMessage()); }
    }
    public void start() { piste.play(); }
    public int write(byte[] sons, int debut, int n) {
        synchronized (VERROU) {
            if (endormie) {
                piste.pause();
                while (endormie) try { VERROU.wait(); } catch (InterruptedException e) { return 0; }
                piste.play();
            }
        }
        int fait = 0;
        while (fait < n) {   // (une écriture peut s'arrêter en route)
            int k = piste.write(sons, debut + fait, n - fait);
            if (k <= 0) return fait;
            fait += k;
        }
        return fait;
    }
    @Override public void close() { if (piste != null) piste.release(); }
}
