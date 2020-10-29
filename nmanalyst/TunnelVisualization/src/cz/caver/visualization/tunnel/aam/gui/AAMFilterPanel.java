package cz.caver.visualization.tunnel.aam.gui;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.tunnel.aam.data.AnimoAminoMinerDataset;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataset;
import java.util.Set;

/**
 * The extension of {@link PropertyFilterPanel} that works also with nested
 * plot.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AAMFilterPanel extends PropertyFilterPanel {

    /**
     * Constructs a new filter panel that can control a given set of properties.
     * In addition it also extracts the residues related properties from the
     * given AnimoAminoMinerDataset.
     *
     * @param dataset the dataset controlled by this panel
     * @param properties the set of properties controlled by this panel
     *
     * @throws IllegalArgumentException if {@code properties} is {@code null}
     * @throws IllegalArgumentException if {@code dataset} is {@code null}
     */
    public AAMFilterPanel(AnimoAminoMinerDataset dataset, Set<GenericProperty> properties) throws IllegalArgumentException {
        super(CodeUtils.requireNonNull(dataset, "dataset"), CodeUtils.requireNonNull(properties, "properties"));

        TunnelLiningResidueDataset tunDataset = dataset.getTunnelLiningResidueDataset();
        addProperties(tunDataset, tunDataset.getDataItemsProperties());
    }
}
