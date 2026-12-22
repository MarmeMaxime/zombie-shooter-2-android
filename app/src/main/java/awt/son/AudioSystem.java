package awt.son;

public final class AudioSystem {
    public static SourceDataLine getSourceDataLine(AudioFormat f) { return new SourceDataLine(); }
    private AudioSystem() { }
}
