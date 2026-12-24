package awt;

public final class RenderingHints {
    public static final Object KEY_INTERPOLATION = "interpolation", VALUE_INTERPOLATION_BILINEAR = "douce", VALUE_INTERPOLATION_NEAREST_NEIGHBOR = "gros pixels",
        KEY_TEXT_ANTIALIASING = "texte", VALUE_TEXT_ANTIALIAS_ON = "lisse",
        KEY_ANTIALIASING = "bords", VALUE_ANTIALIAS_ON = "lisses", KEY_STROKE_CONTROL = "traits", VALUE_STROKE_PURE = "exacts";   // toujours le cas ici
    private RenderingHints() { }
}
