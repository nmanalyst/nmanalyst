package cz.caver.controller.labeling;

import com.caversoft.color.Color;
import com.caversoft.structure.AbstractStructureElement;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CustomLabel implements Comparable<CustomLabel> {

    private final AbstractStructureElement element;
    private final String text;
    private final int fontSize;
    private final Color color;

    public CustomLabel(AbstractStructureElement element, String text, int fontSize, Color color) {
        this.element = element;
        this.text = text.replace("\\n", "\n");
        this.fontSize = fontSize;
        this.color = color;
    }

    public Structure getStructure() {
        if (element instanceof Residue) {
            return ((Residue) element).getStructure();
        } else if (element instanceof Atom) {
            return ((Atom) element).getStructure();
        } else if (element instanceof Chain) {
            return ((Chain) element).getStructure();
        } else {
            return null;
        }
    }

    public AbstractStructureElement getElement() {
        return element;
    }

    public String getText() {
        return text;
    }

    public int getFontSize() {
        return fontSize;
    }

    public Color getColor() {
        return color;
    }

    @SuppressWarnings("unchecked")
    @Override
    public int compareTo(CustomLabel o) {
        if (this.element instanceof Comparable) {
            return ((Comparable) this.element).compareTo(o.getElement());
        }

        return Integer.compare(this.element.getId(), o.getElement().getId());
    }
}
