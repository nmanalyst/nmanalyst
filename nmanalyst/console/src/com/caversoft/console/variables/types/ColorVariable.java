package com.caversoft.console.variables.types;

import com.caversoft.color.Color;
import com.caversoft.console.variables.AbstractVariable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class ColorVariable extends AbstractVariable<Color> {

    public ColorVariable(String name) {
        this(name, "", "");
    }

    public ColorVariable(String name, String description) {
        this(name, description, "");
    }

    public ColorVariable(String name, String description, String hint) {
        super(name, Color.class, description, hint);
    }

    @Override
    public String print() {
        int r = value.getRed();
        int g = value.getGreen();
        int b = value.getBlue();
        Color c = getColor();

        return String.format(this.getName() + "=color: [%d, %d, %d], [%f, %f, %f]", r, g, b, c.getR(), c.getG(), c.getB());
    }

    @Override
    public void parseValue(String value) throws WrongValueException {
        value = value.trim();
        this.value = new Color(value);
    }

    public Color getColor() {
        return new Color(value.getRed(), value.getGreen(), value.getBlue());
    }

    public void setColor(Color c) {
        value = c;
    }
    
}
