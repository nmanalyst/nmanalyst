package cz.caver.gui.utilities;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JTextField;
import javax.swing.plaf.synth.SynthContext;
import javax.swing.plaf.synth.SynthTextFieldUI;

/**
 * Provides colored background for text fields when GTK look and feel is used.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ColoredTextFieldUI extends SynthTextFieldUI {
    
    /**
     * Enables colored background for text fields when GTK look and feel is
     * used. Notice, the current background of a text field will be seen as
     * default and hence it <b>will not</b> be drawn.
     * 
     * @param tf text field
     */
    public static void enableColoredBackground(JTextField tf) {
        enableColoredBackground(tf, tf.getBackground());
    }
    
    /**
     * Enables colored background for text fields when GTK look and feel is
     * used. Notice, it will be forced to draw the current background of a text
     * field.
     * 
     * @param tf text field
     */
    public static void enableColoredBackgroundForce(JTextField tf) {
        enableColoredBackground(tf, null);
    }
    
    private static void enableColoredBackground(JTextField tf, Color defaultBackground) {
        if (!LookAndFeelUtils.isGTKLookAndFeel()) {
            // do nothing when GTK LaF not set
            return;
        }
        // create and set UI
        ColoredTextFieldUI ui = new ColoredTextFieldUI(defaultBackground);
        tf.setUI(ui);
    }
    
    /**
     * Default background color which won't be modulated.
     */
    private final Color defaultBackground;
    /**
     * Shared image used to paint GTK component.
     */
    private static BufferedImage bi;

    private ColoredTextFieldUI(Color defaultBackground) {
        this.defaultBackground = defaultBackground;
    }
    
    @Override
    public void update(Graphics g, JComponent c) {
        if (c.isEnabled() && !c.getBackground().equals(defaultBackground)) {
            // draw to image, modulate background and blit
            updateImage(c);
            g.drawImage(bi, 0, 0, null);
        } else {
            super.update(g, c);
        }
    }
    
    private void updateImage(JComponent c) {
        if (bi == null
                || bi.getWidth() < c.getWidth()
                || bi.getHeight() < c.getHeight()) {
            bi = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_ARGB);
        }
        
        // draw component to image
        super.update(bi.getGraphics(), c);
    }

    @Override
    protected void paint(SynthContext context, Graphics g) {
        JComponent c = context.getComponent();
        Color bkg = c.getBackground();
        
        // modulate text field using background color
        if (c.isEnabled() && !bkg.equals(defaultBackground)) {    
            Rectangle rect = getVisibleEditorRect();
            
            // top and bottom lines
            int top = rect.y - 3;
            int bottom = rect.y + rect.height + 2;
            modulateRow(bi, top, rect.x - 2, rect.width + 4, bkg);
            modulateRow(bi, bottom, rect.x - 2, rect.width + 4, bkg);
            
            // body quad
            for (int y = rect.y - 2; y < rect.y + rect.height + 2; y++) {
                modulateRow(bi, y, rect.x - 3, rect.width + 6, bkg);
            }
        }
        
        // paint text
        super.paint(context, g);
    }

    private void modulateRow(BufferedImage bi, int y, int x, int width, Color color) {
        for (int rx = x; rx < x + width; rx++) {
            int pixel = modulate(bi.getRGB(rx, y), color);
            bi.setRGB(rx, y, pixel);
        }
    }
    
    private int modulate(int argb, Color color) {
        float r = ((argb >> 16) & 0xff) / 255f;
        float g = ((argb >> 8) & 0xff) / 255f;
        float b = (argb & 0xff) / 255f;

        return (0xff000000 & argb)
                | (Math.round(r * color.getRed()) << 16)
                | (Math.round(g * color.getGreen()) << 8)
                | Math.round(b * color.getBlue());
    }
    
}
