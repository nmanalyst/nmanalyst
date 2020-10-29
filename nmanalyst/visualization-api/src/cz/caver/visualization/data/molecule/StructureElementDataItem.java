package cz.caver.visualization.data.molecule;

import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.structure.StructureElement;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.newAPI.properties.IPropertyID;

/**
 * The data item used to represent any {@link StructureElement}
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class StructureElementDataItem extends DefaultDataItem_OLD {

    /**
     * The corresponding structure element representation from the molecule
     * structure.
     */
    protected final StructureElement element;

    /**
     * Creates a structure element data item.
     *
     * @param element corresponding structure element from the molecule
     * @param propertyIDs the collection of properties describing this data item
     *
     * @throws IllegalArgumentException if {@code element} is {@code null}
     */
    public StructureElementDataItem(StructureElement element, IPropertyID... propertyIDs) {
        super(propertyIDs);
        this.element = CodeUtils.requireNonNull(element, "element");
    }

    /**
     * Returns the associated structure element.
     *
     * @return the structure element
     */
    public StructureElement getElement() {
        return element;
    }

}
