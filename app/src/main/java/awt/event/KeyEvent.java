package awt.event;

/** Les numéros des touches, pour ceux qui branchent un clavier. */
public final class KeyEvent {
    public static final int VK_BACK_SPACE = 8, VK_TAB = 9, VK_ENTER = 10, VK_SHIFT = 16, VK_CONTROL = 17, VK_ALT = 18, VK_ESCAPE = 27, VK_SPACE = 32,
        VK_LEFT = 37, VK_UP = 38, VK_RIGHT = 39, VK_DOWN = 40, VK_A = 65, VK_B = 66, VK_D = 68, VK_E = 69, VK_P = 80, VK_Q = 81, VK_S = 83, VK_V = 86, VK_W = 87, VK_Z = 90,
        VK_NUMPAD0 = 96, VK_NUMPAD9 = 105, VK_DELETE = 127, VK_ALT_GRAPH = 65406;
    public static String getKeyText(int code) { return String.valueOf((char) code); }
    private KeyEvent() { }
}
