package com.caversoft.core.gui;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import org.openide.util.ImageUtilities;

/**
 * Provides common icon methods and resources.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class IconUtils {
    
    public static Icon getInfoIcon() {
        return ImageUtilities.loadImageIcon("org/netbeans/modules/dialogs/info.png", false);
    }
    
    public static Icon getWarningIcon() {
        return ImageUtilities.loadImageIcon("org/netbeans/modules/dialogs/warning.gif", false);
    }
    
    public static Icon getErrorIcon() {
        return ImageUtilities.loadImageIcon("org/netbeans/modules/dialogs/error.gif", false);
    }
    
    private static Icon getScaledIcon(Icon icon, int w, int h) {
        BufferedImage original = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        BufferedImage resized = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        
        Graphics2D g2d = original.createGraphics();
        icon.paintIcon(null, g2d, 0, 0);
        g2d.dispose();

        g2d = resized.createGraphics();
        
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        
        g2d.drawImage(original, 0, 0, w, h, null);
        g2d.dispose();

        return new ImageIcon(resized);
    }
    
}
