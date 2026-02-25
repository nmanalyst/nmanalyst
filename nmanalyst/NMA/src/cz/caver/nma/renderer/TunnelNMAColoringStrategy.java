package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.color.strategy.AbstractTunnelColoringStrategy;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.vecmath.Vector4f;
import org.jfree.data.Range;

/**
 * Strategy for tunnel sphere coloring
 *
 * @author Jan Byška <author01@nmanalyst.invalid>
 */
public class TunnelNMAColoringStrategy extends AbstractTunnelColoringStrategy {

    private static final int MINIMUM_COLOR_ID = 1;
    private static final int MAXIMUM_COLOR_ID = 2;

    private static final Map<Integer, String> ELEMENTS;

    static {
        ELEMENTS = Collections.unmodifiableMap(new HashMap<Integer, String>() {
            {
                put(MINIMUM_COLOR_ID, "Minimum");
                put(MAXIMUM_COLOR_ID, "Maximum");
            }
        });
    }

    public TunnelNMAColoringStrategy(ColorController controller, ColoringType coloringType, boolean isDefault) {
        super(controller, coloringType, "NMA", isDefault);
    }

    @Override
    public Color getColor(Vector4f sphere, Tunnel tunnel, ColorProfile colorProfile) {
        int keyframe = tunnel.getStructure().getCurrentKeyframe();
        NMAController nmaController = NMAController.getDefault();

        // Find sphere index
        int index = -1;
        int idx = 0;
        for (Vector4f s : tunnel.getTunnelSnapshotById(keyframe).getSpheres()) {
            if (sphere.equals(s)) {
                index = idx;
                break;
            }
            idx++;
        }
        if (index < 0) {
            return Color.DEFAULT_COLOR;
        }

        Structure struct = tunnel.getStructure();
        NMACombination combination = nmaController.getActiveCombinationByStruct(struct);

        // ============ Combined mode path — always use overlay ============
        if (combination != null && combination.getActiveModeCombinationCount() > 0) {
            Map<Integer, NMADataItem> overlay = nmaController.getComboOverlayForTunnel(struct, tunnel);
            if (overlay != null && overlay.containsKey(index)) {
                NMADataItem item = overlay.get(index);
                GenericProperty selProp = nmaController.getSelGenericPropCombinedByStruct(
                        nmaController.getSelectedStructure());
                if (selProp == null) {
                    selProp = nmaController.getSelGenericPropByStruct(
                            nmaController.getSelectedStructure());
                }
                Range range = nmaController.getComboOverlayRange();
                if (item != null && selProp != null && range != null) {
                    try {
                        return item.getColor(selProp, range);
                    } catch (Exception ex) {
                        return Color.DEFAULT_COLOR;
                    }
                }
            }
            // Overlay not ready yet — will repaint when async computation completes
            return Color.DEFAULT_COLOR;
        }

        // ============ Single mode path ============
        NMADataset dataset = nmaController.getDataset(NMADataType.NMA);
        if (dataset != null) {
            NMA activeMode = nmaController.getActiveModeByStruct(struct);
            if (activeMode != null) {
                NMADataItem item = dataset.getPair(
                        new PropertyValue_OLD((double) index),
                        new PropertyValue_OLD((double) activeMode.getNumber()));
                if (item != null) {
                    GenericProperty selGenericProperty = nmaController.getSelGenericPropByStruct(
                            nmaController.getSelectedStructure());
                    return item.getColor(selGenericProperty,
                            dataset.getPropertyValuesRange(
                                    PropertyController_OLD.getDefault()
                                            .getIdentifier(selGenericProperty), false));
                }
            }
        }

        return Color.DEFAULT_COLOR;
    }

    /**
     * Gets the color for a sphere from the CNMV dataset by finding the maximum
     * property value across all phase combinations. This shows the worst-case
     * deformation at each sphere position.
     */
    private Color getCombinedColor(NMADataset combDataset, int sphereIndex,
            NMAController nmaController) {
        PropertyValue_OLD rowKey = new PropertyValue_OLD((double) sphereIndex);

        GenericProperty selGenericProperty = nmaController.getSelGenericPropCombinedByStruct(
                nmaController.getSelectedStructure());
        if (selGenericProperty == null) {
            return Color.DEFAULT_COLOR;
        }

        // Find the item with the maximum property value for this sphere
        // across all phase combinations
        Map<PropertyValue_OLD, NMADataItem> rowMap = combDataset.getLookupTable() != null
                ? combDataset.getLookupTable().get(rowKey)
                : null;

        if (rowMap == null || rowMap.isEmpty()) {
            return Color.DEFAULT_COLOR;
        }

        NMADataItem maxItem = null;
        double maxValue = Double.NEGATIVE_INFINITY;

        for (NMADataItem item : rowMap.values()) {
            if (item != null) {
                try {
                    double value = item.getPropertyValue(selGenericProperty).doubleValue();
                    if (!Double.isNaN(value) && !Double.isInfinite(value) && value > maxValue) {
                        maxValue = value;
                        maxItem = item;
                    }
                } catch (Exception ex) {
                    // Skip problematic items
                }
            }
        }

        if (maxItem == null) {
            return Color.DEFAULT_COLOR;
        }

        // Use the same color mapping as the rest of the codebase
        try {
            return maxItem.getColor(selGenericProperty,
                    combDataset.getPropertyValuesRange(
                            PropertyController_OLD.getDefault().getIdentifier(selGenericProperty),
                            false));
        } catch (Exception ex) {
            return Color.DEFAULT_COLOR;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * This default implementation treats the element ID as an index to the
     * color profile.
     */
    @Override
    public Color getElementColor(int elementId, ColorProfile profile) {
        return Color.DEFAULT_COLOR;
    }

    @Override
    public Color getColor(Vertex vertex, Tunnel tunnel, ColorProfile colorProfile) {
        int keyframe = tunnel.getStructure().getCurrentKeyframe();

        float min = Float.MAX_VALUE;
        float max = Float.MIN_VALUE;
        float minDistSq = Float.MAX_VALUE;
        Vector4f sphere = null;
        for (Vector4f s : tunnel.getTunnelSnapshotById(keyframe).getSpheres()) {
            float dSq = (float) Math.pow((s.x - vertex.x), 2) + (float) Math.pow((s.y - vertex.y), 2) + (float) Math.pow((s.z - vertex.z), 2);
            if (dSq < minDistSq) {
                sphere = s;
                minDistSq = dSq;
            }
            if (min > s.w) {
                min = s.w;
            }
            if (max < s.w) {
                max = s.w;
            }
        }
        if (sphere == null) {
            return Color.DEFAULT_COLOR;
        }

        return getColor(sphere, tunnel, colorProfile);
    }

    /**
     * Sets the labels for the three border colors.
     */
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return ELEMENTS;
    }

}
