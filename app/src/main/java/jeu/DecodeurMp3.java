package jeu;

import android.media.MediaCodec;
import android.media.MediaDataSource;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Décode un MP3 avec le décodeur du téléphone : il ressort en échantillons 16 bits, au fil de la lecture. */
final class DecodeurMp3 implements AutoCloseable {
    final int frequence, canaux;
    private final MediaExtractor lecteur = new MediaExtractor();
    private final MediaCodec codec;
    private final MediaCodec.BufferInfo infos = new MediaCodec.BufferInfo();
    private boolean toutLu, fini, ferme;

    DecodeurMp3(byte[] mp3) {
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

    /** Les échantillons suivants (canaux entrelacés), ou null à la fin du morceau. */
    synchronized short[] suivants() {
        while (!fini && !ferme) {
            for (int i; !toutLu && (i = codec.dequeueInputBuffer(0)) >= 0; ) {   // on lui donne d'avance tout ce qu'il peut prendre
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
