package awt;

/** Une couleur : rouge, vert, bleu et opacité, de 0 à 255. */
public final class Color implements Paint {
    public static final Color BLACK = new Color(0), WHITE = new Color(0xffffff), LIGHT_GRAY = new Color(192, 192, 192);
    final int argb;

    public Color(int rvb) { argb = 0xff000000 | rvb; }
    public Color(int arvb, boolean opacite) { argb = opacite ? arvb : 0xff000000 | arvb; }
    public Color(int r, int v, int b) { this(r, v, b, 255); }
    public Color(int r, int v, int b, int a) { argb = a << 24 | r << 16 | v << 8 | b; }
    public static Color decode(String hexa) { return new Color(Integer.decode(hexa)); }
    public static Color getHSBColor(float teinte, float saturation, float clarte) {
        return new Color(android.graphics.Color.HSVToColor(new float[] { (teinte - (float) Math.floor(teinte)) * 360, saturation, clarte }));
    }
    public int getRed() { return argb >> 16 & 255; }
    public int getGreen() { return argb >> 8 & 255; }
    public int getBlue() { return argb & 255; }
    public int getAlpha() { return argb >>> 24; }
    public float[] getRGBColorComponents(float[] c) {
        if (c == null) c = new float[3];
        c[0] = getRed() / 255f; c[1] = getGreen() / 255f; c[2] = getBlue() / 255f;
        return c;
    }
    @Override public android.graphics.Shader shader() { return null; }
}
