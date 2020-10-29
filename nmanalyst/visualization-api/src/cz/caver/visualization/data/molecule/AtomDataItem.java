package cz.caver.visualization.data.molecule;

import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.structure.primary.Atom;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.PropertyID;
import org.apache.commons.lang3.ArrayUtils;

/**
 * The data item representing a single {@link Atom} in primary structure
 * representation.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AtomDataItem extends StructureElementDataItem {

    /**
     * Constructs a new atom data item with default properties.
     *
     * @param atom the corresponding atom
     * @throws IllegalArgumentException if {@code atom} is {@code null}
     */
    public AtomDataItem(Atom atom) throws IllegalStateException {
        super(CodeUtils.requireNonNull(atom, "atom"), ArrayUtils.addAll(new IPropertyID[]{PropertyID.ATOM_ELEMENT, PropertyID.CHARGE, PropertyID.ATOM_RESIDUE_ID}));
    }

    /**
     * Returns the corresponding atom.
     *
     * @return the corresponding atom
     */
    public Atom getAtom() {
        return (Atom) element;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDataItemID() {
        return String.valueOf(getAtom().getStructure().getName() + ":" + getAtom().getChain().getIdentifier() + ":" + getAtom().getSerialNumber());
    }
}
