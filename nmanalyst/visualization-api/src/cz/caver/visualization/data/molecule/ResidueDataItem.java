package cz.caver.visualization.data.molecule;

import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.visualization.dataitem.interfaces.IHydrophobicityDataItem;
import cz.caver.visualization.dataitem.interfaces.IResidueDataItem;
import cz.caver.visualization.dataitem.interfaces.IResidueSequenceChainDataItem;
import cz.caver.visualization.dataitem.interfaces.IResidueSequenceDataItem;
import cz.caver.visualization.dataitem.interfaces.IStringDataItem;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyID;
import java.util.Collection;
import java.util.Objects;
import javax.vecmath.Vector3f;
import org.apache.commons.lang3.ArrayUtils;
import org.openide.util.Lookup;

/**
 * The basic implementation of {@link IResidueDataItem} representing some
 * molecular data corresponding to a single {@link Residue} in primary structure
 * representation, for instance, a single amino acid, solvent, or ligand.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ResidueDataItem extends StructureElementDataItem implements IResidueDataItem, IStringDataItem, SelectionChangeListener, 
        IHydrophobicityDataItem, IResidueSequenceDataItem, IResidueSequenceChainDataItem {

    /**
     * Constructs a new residue data item with default properties.
     *
     * @param residue the corresponding residue
     * @throws IllegalArgumentException if {@code residue} is {@code null}
     */
    public ResidueDataItem(Residue residue) throws IllegalArgumentException {
        this( Assert.nonNullArgument(residue, "residue"), new IPropertyID[0]);
    }

    /**
     * Constructs a new residue data item with a specified collection of
     * properties.
     * <p>
     * Note that the specified properties are added on top of the default ones.
     *
     * @param residue the corresponding residue
     * @param propertyIDs the collection of properties describing this data item
     * @throws IllegalArgumentException if {@code residue} is {@code null}
     */
    public ResidueDataItem(Residue residue, IPropertyID... propertyIDs) throws IllegalArgumentException {
        super(residue, ArrayUtils.addAll(new IPropertyID[]{PropertyID.HYDROPHOBICITY, PropertyID.CHARGE, PropertyID.DONORS_ACCEPTORS, 
            PropertyID.RESIDUE_SEQUENCE_NUMBER, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER}, propertyIDs));
        SelectionController.getDefault().addSelectionChangeListener(this);
    }

    /**
     * {@inheritDoc }
     * <p>
     * Returns the name of this residue defined as one letter abbreviation of
     * amino acid type plus sequence number. The string "N/A" is returned for
     * unknown amino acids.
     *
     * @return the name of this residue
     */
    @Override
    public String getName() {
        if (getResidue().getType() != null) {
            StringBuilder name = new StringBuilder();
            if (getResidue().getStructure().getChainCount() > 1) {
                name.append(getResidue().getChain().getIdentifier()).append(":");
            }
            name.append(getResidue().getType().getShortcut()).append(getResidue().getSequenceNumber());
            return name.toString();
        } else {
            return "N/A";
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getToolTipText() {
        return getResidue().getToolTipText().replace("<html>", "").replace("</html>", "")
                + "<HR>"
                + super.getToolTipText()
                + "<BR>"
                + "When selected, the residue will be highlighted in 3D.";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Residue getResidue() {
        return (Residue) element;
    }

    /**
     * Computes a residue position at a given keyframe.
     *
     * @param keyframe the keyframe
     * @return the position
     */
    public Vector3f getPosition(int keyframe) {
       Vector3f center = new Vector3f(0, 0, 0);
        for (Atom atom : getResidue().getAtoms()) {
            Vector3f atomPosition = atom.getPosition(keyframe);
            center.add(atomPosition);
        }
        center.scale(1f / getResidue().getAtoms().size());
        return center;
    }


    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding residue will be selected in 3D.
     */
    @Override
    protected void onSelectionChanged() {
        SelectionController seelctionContoller = Lookup.getDefault().lookup(SelectionController.class);
        if (isSelected()) {
            SelectionController.getDefault().select(getResidue());
        } else {
            SelectionController.getDefault().deselect(getResidue());
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked this data item will be marked as selected if the given
     * collection contains the corresponding residue.
     */
    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        if (elements.contains(getResidue())) {
            this.setSelection(true);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked this data item will be marked as not-selected if the given
     * collection contains the corresponding residue.
     */
    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        if (elements.contains(getResidue())) {
            this.setSelection(false);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     * <p>
     * TODO Finish this
     */
    @Override
    public void selectionChanged(GlobalSelection selection) {
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {
        // nothing
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return (getResidue().getType() == null ? "SOLVENT:" : getResidue().getType().getShortcut()) + " " + getResidue().resolveResidueSequenceChainNumber();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        int hash = 13 * 7 + Objects.hashCode(this.getResidue()) + Objects.hashCode(this.getResidue().getChain());
        return hash;
    }

    /**
     * Indicates whether some other object is "equal to" this object.
     * <p>
     * The two residue data items are considered to be equal if they represent
     * the same residue.
     *
     * @param object the reference object with which to compare
     * @return {@code true} if this object is the same as the {@code object}
     * argument; {@code false} otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (object == null) {
            return false;
        }
        if (getClass() != object.getClass()) {
            return false;
        }
        final ResidueDataItem other = (ResidueDataItem) object;

        if (Objects.equals(this.getResidue(), other.getResidue())) {
            return Objects.equals(this.getResidue().getChain(), other.getResidue().getChain());
        }
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getHydrophobicity() {
        if (getResidue().getType() == null) {
            return 0f;
        }
        return getResidue().getType().getHydrophobicity();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getSequenceNumber() {
        return getResidue().getSequenceNumber();
    }

    @Override
    public int getSequenceChainNumber() {
        return (int) getResidue().resolveResidueSequenceChainNumber();
    }
}
