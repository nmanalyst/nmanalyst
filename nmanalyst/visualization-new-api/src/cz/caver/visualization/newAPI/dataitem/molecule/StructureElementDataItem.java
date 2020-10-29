package cz.caver.visualization.newAPI.dataitem.molecule;

import com.caversoft.structure.StructureElement;
import cz.caver.visualization.newAPI.dataitem.DefaultDataItem;
import lombok.NonNull;

/**
 * The data item used to represent any {@link StructureElement} from the molecule structure representation.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class StructureElementDataItem extends DefaultDataItem {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The corresponding structure element representation from the molecule structure.
     */
    protected final StructureElement element;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureElementDataItem}.
     *
     * @param element corresponding structure element from the molecule
     */
    public StructureElementDataItem(@NonNull StructureElement element) {
        this.element = element;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the associated structure element.
     *
     * @return the structure element
     */
    public StructureElement getElement() {
        return element;
    }

}
