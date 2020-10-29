package cz.caver.visualization.workspace.old;

import com.caversoft.structure.controller.StorableStructure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.data.molecule.StructureElementDataItem;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * The storable counterpart of a {@link StructureElementDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "272e1661-8f00-4858-a943-95e957708d61",
        fieldOrder = {"id", "structure", "clazz", "quantitativePropertyIDs", "categoricalPropertyIDs", "visible", "selected"})
public class StorableStructureElementDataItem extends StorableDataItem {

    /**
     * The internal ID of the element.
     */
    @XStreamAlias("id")
    public int id;

    /**
     * The element's related structure.
     */
    @XStreamAlias("structure")
    public StorableStructure structure;

    /**
     * An empty constructor used for deserialization.
     */
    public StorableStructureElementDataItem() {
    }

    /**
     * Constructs a new storable object by extracting values from a given data
     * item.
     *
     * @param item the data item to be converted into this storable object
     * @param context the workspace context used to obtain other storable
     * objects
     */
    public StorableStructureElementDataItem(StructureElementDataItem item, SaveContext context) {
        super(item);
        this.id = item.getElement().getId();
        this.structure = context.getStorable(item.getElement().getStructure(), StorableStructure.class);
    }

}
