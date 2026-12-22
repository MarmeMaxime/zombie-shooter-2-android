package awt;

public abstract class Image {
    public static final int SCALE_AREA_AVERAGING = 16;
    public abstract Image getScaledInstance(int l, int h, int methode);
}
