/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.statistics.controls;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CheckComboItem {
    
    private String text;
    private Object value;
    private boolean state = false;
    
    public CheckComboItem(String text, Object value, boolean state) {
        this.text = text;
        this.value = value;
        this.state = state;
    }
    
    public Object getValue() {
        return this.value;
    }
    
    public String getText() {
        return this.text;
    }
    
    public boolean getState() {
        return this.state;
    }
    
    public void setState(boolean state) {
        this.state = state;
    }
    
    @Override
    public String toString() {
        return this.getText();
    }
}
