package cz.caver.visualization.tunnel.aam.data;

import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.tunnel.molecollar.MoleCollarController;
import cz.caver.visualization.tunnel.molecollar.MoleCollarDataset;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.newAPI.properties.PropertyID;

/**
 * The dataset storing individual AninoAminoMiner data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AnimoAminoMinerDataset extends DefaultDataset<AnimoAminoMinerDataItem> {

    /**
     * The dataset storing the tunnel lining residues generated from the visible
     * AnimoAminoMiner data items.
     */
    private final TunnelLiningResidueDataset tunnelLiningResidueDataset = new TunnelLiningResidueDataset();

    public AnimoAminoMinerDataset() {
        super();

        tunnelLiningResidueDataset.registerDatasetCallback(this, () -> {
            Set<IDataItem_OLD> uniqueResidues = new HashSet<>();
            data.stream()
                    .filter((item) -> (item.isVisible()))
                    .forEach((item) -> {
                        item.getResidues().stream().forEach((residueDataItem) -> {
                            uniqueResidues.add(residueDataItem);
                            residueDataItem.setKeyframeIndices(item.getKeyframe(), item.getSphereIndices(residueDataItem));
                        });
                    });
            return uniqueResidues;
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the MoleCollar dataset will be synchronized.
     */
    @Override
    public void fireDatasetItemsVisibilityModifiedEvent(Collection<? extends IDataItem_OLD> items) {
        super.fireDatasetItemsVisibilityModifiedEvent(items);

        GenericProperty property = PropertyController_OLD.getDefault().getProperty(PropertyID.TIME);
        MoleCollarDataset MCDataset = MoleCollarController.getDefault().getFirstDataset();
        if (MCDataset != null) {
            MoleCollarController.getDefault().getFirstDataset().synchronize(this, property);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the MoleCollar dataset will be synchronized.
     */
    @Override
    public void fireDatasetItemsSelectionModifiedEvent(Collection<? extends IDataItem_OLD> items) {
        super.fireDatasetItemsSelectionModifiedEvent(items);

        GenericProperty property = PropertyController_OLD.getDefault().getProperty(PropertyID.TIME);
        MoleCollarDataset MCDataset = MoleCollarController.getDefault().getFirstDataset();
        if (MCDataset != null) {
            MoleCollarController.getDefault().getFirstDataset().synchronize(this, property);
        }
    }

    /**
     * Returns a dataset storing the tunnel lining residues generated from the
     * visible AminoAnimoMiner data items.
     */
    public TunnelLiningResidueDataset getTunnelLiningResidueDataset() {
        return tunnelLiningResidueDataset;
    }

}
