package cz.caver.visualization.workspace.old;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The storable counterpart of a {@link ResidueDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "0d7fd905-acc8-476a-99d6-11033467ed88",
        fieldOrder = {"id", "structure", "clazz", "quantitativePropertyIDs", "categoricalPropertyIDs", "visible", "selected"})
public class StorableResidueDataItem extends StorableStructureElementDataItem {

    /**
     * An empty constructor used for deserialization.
     */
    public StorableResidueDataItem() {
    }

    /**
     * Constructs a new storable object by extracting values from a given data
     * item.
     *
     * @param item the data item to be converted into this storable object
     * @param context the workspace context used to obtain other storable
     * objects
     */
    public StorableResidueDataItem(ResidueDataItem item, SaveContext context) {
        super(item, context);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IDataItem_OLD getDataItemInstance(LoadContext context) {
        return new ResidueDataItem(getResidueInstance(context));
    }

    /**
     * Returns the residue instance.
     *
     * @param context the workspace load context
     * @return the residue instance corresponding to this stored data item
     */
    public Residue getResidueInstance(LoadContext context) {
        Structure struct = context.getObject(structure, Structure.class);
        return struct.getResiduesById(id);
    }

}
