/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.window.text;

import java.awt.Color;
import java.awt.Font;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class WindowTextObject {
    
    private String name;
    private String text;
    private int x,y;
    private Color color;
    private int fontSize = 12;
    private int fontStyle = Font.PLAIN;
    private String fontName = Font.DIALOG;
    
    // the object will be visible only for given time if not refreshed
    private int visibilityDuration;
    
    public WindowTextObject(String name) {
        this.name = name;
        this.x = 0;
        this.y = 0;
        this.text = "";
        this.color = Color.white;
    }

    public Color getColor() {
        return this.color;
    }
    
    public void setColor(Color clr) {
        this.color = clr;
    }
    
    public String getName() {
        return this.name;
    }
    
    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public int getX() {
        return x;
    }

    public void setX(int x) {
        this.x = x;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }
    
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }    
    
    public void setVisisbilityDuration(int amount) {
        this.visibilityDuration = amount;
    }
    
    public int getVisibilityDuration() {
        return this.visibilityDuration;
    }
    
    public int getFontSize() {
        return fontSize;
    }

    public void setFontSize(int fontSize) {
        this.fontSize = fontSize;
    }

    public int getFontStyle() {
        return fontStyle;
    }

    public void setFontStyle(int fontStyle) {
        this.fontStyle = fontStyle;
    }    

    public String getFontName() {
        return fontName;
    }

    public void setFontName(String fontName) {
        this.fontName = fontName;
    }    
}
