package awt;

/** De quoi remplir une forme : une couleur ou un dégradé. */
public interface Paint {
    /** Le dégradé d'Android, ou null pour une couleur unie. */
    android.graphics.Shader shader();
}
