package awt;

public final class BasicStroke {
    public static final int CAP_BUTT = 0, JOIN_MITER = 0, JOIN_ROUND = 1;
    final float epaisseur, phase;
    final int jointure;
    final float[] pointilles;
    public BasicStroke(float epaisseur) { this(epaisseur, CAP_BUTT, JOIN_MITER); }
    public BasicStroke(float epaisseur, int bout, int jointure) { this(epaisseur, bout, jointure, 10, null, 0); }
    public BasicStroke(float epaisseur, int bout, int jointure, float pointe, float[] pointilles, float phase) {
        this.epaisseur = epaisseur; this.jointure = jointure; this.pointilles = pointilles; this.phase = phase;
    }
}
