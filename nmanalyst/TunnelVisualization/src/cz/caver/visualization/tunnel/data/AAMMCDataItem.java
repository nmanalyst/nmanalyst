package cz.caver.visualization.tunnel.data;

import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.dataitem.interfaces.ITunnelDataItem;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataItem;
import java.util.Set;
import cz.caver.visualization.dataitem.interfaces.ITimeDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.newAPI.properties.IPropertyID;

/**
 * The common base class for both AAM an MC data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AAMMCDataItem extends DefaultDataItem_OLD implements IDataItem_OLD, ITimeDataItem, ITunnelDataItem {

    /**
     * The corresponding tunnel representation.
     */
    protected final Tunnel tunnel;
    /**
     * The keyframe in molecular dynamics simulation.
     */
    private final int keyframe;

    /**
     * Constructs a new MoleCollar data item from given values.
     *
     * @param tunnel the corresponding tunnel representation
     * @param keyframe the corresponding keyframe
     * @param propertyIDs the collection of properties describing this data item
     * @exception IllegalArgumentException if {@code tunnel} is {@code null}
     */
    public AAMMCDataItem(Tunnel tunnel, int keyframe, IPropertyID... propertyIDs) {
        super(propertyIDs);
        this.keyframe = keyframe;
        this.tunnel = CodeUtils.requireNonNull(tunnel, "tunnel");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getKeyframe() {
        return keyframe;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Tunnel getTunnel() {
        return tunnel;
    }

    /**
     * Returns a set of residues surrounding a tunnel at the keyframe
     * represented by this data item.
     *
     * @return the set of residues
     */
    public abstract Set<TunnelLiningResidueDataItem> getResidues();
}
