package jeu.base;

import android.media.MediaCodec;
import android.media.MediaDataSource;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/** Décode un MP3 avec le décodeur du téléphone : il ressort en échantillons 16 bits, au fil de la lecture. */
public final class DecodeurMp3 implements AutoCloseable {
    public final int frequence, canaux;
    private final MediaExtractor lecteur = new MediaExtractor();
    private final MediaCodec codec;
    private final MediaCodec.BufferInfo infos = new MediaCodec.BufferInfo();
    private boolean toutLu, fini, ferme;
    private final byte[] mp3;
    private int trame = -1;                // après un saut, on lit les trames nous-mêmes : où commence la prochaine

    public DecodeurMp3(byte[] mp3) {
        this.mp3 = mp3;
        MediaCodec c = null;
        try {
            lecteur.setDataSource(new MediaDataSource() {
                @Override public int readAt(long position, byte[] but, int debut, int n) {
                    if (position >= mp3.length) return -1;
                    n = (int) Math.min(n, mp3.length - position);
                    System.arraycopy(mp3, (int) position, but, debut, n);
                    return n;
                }
                @Override public long getSize() { return mp3.length; }
                @Override public void close() { }
            });
            MediaFormat f = lecteur.getTrackFormat(0);
            lecteur.selectTrack(0);
            frequence = f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            canaux = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            c.configure(f, null, null, 0);
            c.start();
            codec = c;
        } catch (IOException | RuntimeException e) {
            if (c != null) c.release();
            lecteur.release();
            throw new IllegalStateException("MP3 : " + e.getMessage(), e);
        }
    }

    private static final int LIGNES = 1152, AVANCE = 3;
    private static final int[] DEBITS = { 0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0 };
    /** La taille de la trame qui commence là (MPEG 1, couche 3), ou 0 s'il n'y en a plus. */
    private int longueur(int p) {
        if (p + 4 > mp3.length || (mp3[p] & 0xff) != 0xff || (mp3[p + 1] & 0xfe) != 0xfa) return 0;
        int l = 144_000 * DEBITS[mp3[p + 2] >> 4 & 15] / frequence + (mp3[p + 2] >> 1 & 1);
        return p + l > mp3.length ? 0 : l;
    }
    /** Où commence la première trame, après les étiquettes. */
    private int debut() { return mp3[0] == 'I' && mp3[1] == 'D' && mp3[2] == '3' ? 10 + (mp3[6] << 21 | mp3[7] << 14 | mp3[8] << 7 | mp3[9]) : 0; }
    /** La durée du morceau, en secondes : on compte ses trames sans les décoder. */
    double duree() {
        int n = 0;
        for (int p = debut(), l; (l = longueur(p)) > 0; p += l) n++;
        return (double) n * LIGNES / frequence;
    }
    /** Va à cet instant du morceau, à quelques centièmes près : l'extracteur d'Android, lui, se trompe parfois d'une seconde. Rend les échantillons à partir de lui. */
    synchronized short[] aller(double secondes) {
        if (ferme) return new short[0];
        int voulu = (int) (secondes * frequence), n = Math.max(0, voulu / LIGNES - AVANCE), p = debut();
        for (int k = 0; k < n; k++) p += longueur(p);
        codec.flush();
        trame = p;
        toutLu = fini = false;
        int passer = (voulu - n * LIGNES) * canaux;                    // les trames d'avant ne servent qu'à lancer le décodeur
        for (short[] s; (s = suivants()) != null; passer -= s.length) if (s.length > passer) return Arrays.copyOfRange(s, passer, s.length);
        return new short[0];
    }

    /** Les échantillons suivants (canaux entrelacés), ou null à la fin du morceau. */
    synchronized short[] suivants() {
        while (!fini && !ferme) {
            for (int i; !toutLu && (i = codec.dequeueInputBuffer(0)) >= 0; ) {   // on lui donne d'avance tout ce qu'il peut prendre
                if (trame >= 0) {
                    int n = longueur(trame);
                    toutLu = n == 0;
                    codec.getInputBuffer(i).put(mp3, trame, n);
                    codec.queueInputBuffer(i, 0, n, 0, toutLu ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    trame += n;
                    continue;
                }
                int n = lecteur.readSampleData(codec.getInputBuffer(i), 0);
                toutLu = n < 0;
                codec.queueInputBuffer(i, 0, Math.max(0, n), toutLu ? 0 : lecteur.getSampleTime(), toutLu ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                if (!toutLu) lecteur.advance();
            }
            int o = codec.dequeueOutputBuffer(infos, 5000);
            if (o < 0) continue;
            fini = (infos.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
            ByteBuffer b = codec.getOutputBuffer(o);
            b.position(infos.offset).limit(infos.offset + infos.size);
            short[] s = new short[infos.size / 2];
            b.order(ByteOrder.nativeOrder()).asShortBuffer().get(s);
            codec.releaseOutputBuffer(o, false);
            if (s.length > 0) return s;
        }
        return null;
    }
    @Override public synchronized void close() {
        if (ferme) return;
        ferme = true;
        codec.release();
        lecteur.release();
    }
}
