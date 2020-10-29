package cz.caver.renderer.renderable;

import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Label {
    
    private String text;
    private Vector3f position = new Vector3f();

    public Label(String label) {
        this.text = label;
    }
    
    public Label(String text, Vector3f position) {
        this.text = text;
        this.position = position;
    }
    
    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public Vector3f getPosition() {
        return position;
    }

    public void setPosition(Vector3f position) {
        this.position = position;
    }
    
}
