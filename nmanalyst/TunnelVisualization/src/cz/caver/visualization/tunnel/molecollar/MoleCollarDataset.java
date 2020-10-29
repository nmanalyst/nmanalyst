package cz.caver.visualization.tunnel.molecollar;

import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.tunnel.aam.AnimoAminoMinerController;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataset;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.newAPI.properties.PropertyID;

/**
 * The dataset storing individual MoleCollar contours.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MoleCollarDataset extends DefaultDataset<MoleCollarDataItem> {

    /**
     * The dataset storing the tunnel lining residues generated from the visible
     * MoleCollar data items.
     */
    private final TunnelLiningResidueDataset tunnelLiningResidueDataset = new TunnelLiningResidueDataset();

    /**
     * Constructs an empty MoleCollar dataset.
     */
    public MoleCollarDataset() {
        super();

        tunnelLiningResidueDataset.registerDatasetCallback(this, () -> {
            Set<IDataItem_OLD> uniqueResidues = new HashSet<>();
            data.stream().filter((moleCollarDataItem) -> (moleCollarDataItem.isVisible())).forEach((moleCollarDataItem) -> {
                uniqueResidues.addAll(moleCollarDataItem.getResidues());
            });
            return uniqueResidues;
        });
    }

    /**
     * Returns an excircle radius of the biggest contour stored in this dataset.
     *
     * @return the radius of the biggest contour
     */
    public float getMaxExcircleRadius() {
        float maxRadius = 0;
        for (MoleCollarDataItem item : data) {
            if (maxRadius < item.getExcircleRadius()) {
                maxRadius = item.getExcircleRadius();
            }
        }
        return maxRadius;
    }

    /**
     * Returns an incircle radius of the smallest contour stored in this
     * dataset.
     *
     * @return the radius of the biggest contour
     */
    public float getMinIncircleRadius() {
        float minRadius = Float.MAX_VALUE;
        for (MoleCollarDataItem item : data) {
            if (minRadius > item.getIncircleRadius()) {
                minRadius = item.getIncircleRadius();
            }
        }
        return minRadius;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the AnimoAminoMiner dataset will be synchronized.
     */
    @Override
    public void fireDatasetItemsVisibilityModifiedEvent(Collection<? extends IDataItem_OLD> items) {
        super.fireDatasetItemsVisibilityModifiedEvent(items);

        GenericProperty property = PropertyController_OLD.getDefault().getProperty(PropertyID.TIME);
        AnimoAminoMinerController.getDefault().getFirstDataset().synchronize(this, property);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the AnimoAminoMiner dataset will be synchronized.
     */
    @Override
    public void fireDatasetItemsSelectionModifiedEvent(Collection<? extends IDataItem_OLD> items) {
        super.fireDatasetItemsSelectionModifiedEvent(items);

        GenericProperty property = PropertyController_OLD.getDefault().getProperty(PropertyID.TIME);
        AnimoAminoMinerController.getDefault().getFirstDataset().synchronize(this, property);
    }

    /**
     * Returns a dataset storing the tunnel lining residues generated from the
     * visible MoleCollar data items.
     */
    public TunnelLiningResidueDataset getTunnelLiningResidueDataset() {
        return tunnelLiningResidueDataset;
    }

}
