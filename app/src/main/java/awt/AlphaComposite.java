package awt;

import android.graphics.PorterDuff;

/** Comment un dessin se mélange à ce qui est dessous. */
public final class AlphaComposite {
    public static final AlphaComposite SrcOver = new AlphaComposite(null, 1), Src = new AlphaComposite(PorterDuff.Mode.SRC, 1), DstOut = new AlphaComposite(PorterDuff.Mode.DST_OUT, 1),
        SrcAtop = new AlphaComposite(PorterDuff.Mode.SRC_ATOP, 1), Clear = new AlphaComposite(PorterDuff.Mode.CLEAR, 1);
    final PorterDuff.Mode mode;
    final float alpha;
    private AlphaComposite(PorterDuff.Mode mode, float alpha) { this.mode = mode; this.alpha = alpha; }
    public AlphaComposite derive(float alpha) { return new AlphaComposite(mode, alpha); }
}
