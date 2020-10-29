package cz.caver.gui.structure.sequence;

import com.caversoft.color.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Point;

/**
 * TODO JavaDoc
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public abstract class FastSymbol {

    /**
     * Font and default dimension configuration.
     */
    public static final Font LABEL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 13);
    public static final int DEFAULT_VERT_SIZE = 17;
    
    protected Point position = new Point(0, 0);
    protected Dimension size = new Dimension(18, 20);
    protected String label = "";
    /**
     * Symbol tooltip. The tooltip is lazy initialized in {@link #getTooltip}.
     */
    private String tooltip = null;
    protected Color foregroundColor;
    protected Color backgroundColor;    
    protected FastSequencePanel panel;
    protected FastSymbolState state = FastSymbolState.UNMARKED;

    public FastSymbol(Point position, FastSequencePanel panel) {
        this.position = position;
        this.panel = panel;
    }

    public Dimension getSize() {
        return size;
    }
    
    public FastSymbolState getState() {
        return state;
    }
    
    public int getX() {
        return position.x;
    }
    
    public int getY() {
        return position.y;
    }
    
    public int getWidth() {
        return size.width;
    }
    
    public int getHeight() {
        return size.height;
    }

    public void setForeground(Color color) {
        foregroundColor = color;        
    }

    public void setBackground(Color color) {
        backgroundColor = color;
    }

    public String getTooltip() {
        if (tooltip == null) {
            tooltip = newTooltip();
        }
        return tooltip;
    }
    
    protected abstract String newTooltip();
    
    @Override
    public String toString() {
        return label;
    }
    
    public abstract void draw(Graphics g);
    
    protected void drawCenteredString(Graphics g, String s, int x, int y, int width, int height) {
        g.setColor(foregroundColor.toColor());
        
        // Find the size of string s in the font of the Graphics context "page"
        FontMetrics fm = g.getFontMetrics(g.getFont());
        java.awt.geom.Rectangle2D rect = fm.getStringBounds(s, g);
        int textHeight = (int) (rect.getHeight());
        int textWidth = (int) (rect.getWidth());

        // Center text horizontally and vertically within provided rectangular bounds
        int textX = x + (width - textWidth) / 2;
        int textY = y + (height - textHeight) / 2 + fm.getAscent();
        g.drawString(s, textX, textY);
    }
    
}
