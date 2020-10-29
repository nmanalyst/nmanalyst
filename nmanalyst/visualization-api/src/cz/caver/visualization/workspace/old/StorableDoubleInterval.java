package cz.caver.visualization.workspace.old;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.newAPI.dataitem.Interval;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The storable counterpart of a {@link Interval<Double>}. TODO consider making this class also a template.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "199852ae-5cc3-49fe-957d-910ae347ac10",
        fieldOrder = {"start", "end", "clazz", "quantitativePropertyIDs", "categoricalPropertyIDs", "visible", "selected"})
public class StorableDoubleInterval extends StorableDataItem {

    /**
     * The start point of this interval.
     */
    @XStreamAlias("start")
    protected double start;
    /**
     * The end point of this interval.
     */
    @XStreamAlias("end")
    protected double end;

    /**
     * An empty constructor used for deserialization.
     */
    public StorableDoubleInterval() {
    }

    /**
     * Constructs a new storable object by extracting values from a given data item.
     *
     * @param item the data item to be converted into this storable object
     * @param context the workspace context used to obtain other storable objects
     */
    public StorableDoubleInterval(Interval<Double> item, SaveContext context) {
        this.start = (double) item.getStart(); // this will not work for non number intervals
        this.end = (double) item.getEnd(); // this will not work for non number intervals
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IDataItem_OLD getDataItemInstance(LoadContext context) {
        //TODO
        //return new Interval<>(this.start, this.end);
        return null;
    }

}
