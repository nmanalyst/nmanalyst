package cz.caver.gui.structure.sequence;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Point;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class FastRulerLabel {

    private Dimension size = new Dimension(20, 14);
    private Point position = new Point();
    private String text = "";
    //private Color color = new Color();

    public FastRulerLabel(String text) {
        this.text = text;
    }

    public Point getPosition() {
        return position;
    }
    
    public void setPosition(int x, int y) {
        position.x = x;
        position.y = y;
    }
    
    public Dimension getSize() {
        return size;
    }
    
    public void setSize(Dimension d) {
        size = d;
    }

    public void draw(Graphics g) {
        //g.setColor(color.toColor());
        //g.fillRect(position.x, position.y, size.width, size.height);
        //g.setColor(java.awt.Color.black);
        g.drawString(text, position.x, position.y + size.height);
    }
    
}
