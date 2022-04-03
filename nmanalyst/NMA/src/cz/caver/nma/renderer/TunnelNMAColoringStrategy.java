package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.core.math.geometry.Vertex;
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

        int index = -1;
        for (Vector4f s : tunnel.getTunnelSnapshotById(keyframe).getSpheres()) {
            index++;
            if (sphere.equals(s)) {
                break;
            }
        }

        NMADataset dataset = nmaController.getDataset(NMADataType.NMA);
        if (dataset != null) {
            NMACombination combination = nmaController.getActiveCombinationByStruct(tunnel.getStructure());
            if (combination != null) {
                if (combination.getActiveModeCombinationCount() > 0) {
                    // last clicked?
                    NMA nma = (NMA) combination.getNmalist().toArray()[combination.getNmalist().size() - 1];
                    NMADataItem item = dataset.getPair(new PropertyValue_OLD(index), new PropertyValue_OLD(nma.getNumber()));
                    if (item != null) {
                        GenericProperty selGenericProperty = nmaController.getSelGenericPropByStruct(nmaController.getSelectedStructure());
                        return item.getColor(selGenericProperty,
                                dataset.getPropertyValuesRange(PropertyController_OLD.getDefault()
                                        .getIdentifier(selGenericProperty), false));
                    }
                    // After active mode / active combination rework
                } else if (nmaController.getActiveModeByStruct(tunnel.getStructure()) != null) {
                    NMA nma = nmaController.getActiveModeByStruct(tunnel.getStructure());
                    NMADataItem item = dataset.getPair(new PropertyValue_OLD(index), new PropertyValue_OLD(nma.getNumber()));
                    if (item != null) {
                        GenericProperty selGenericProperty = nmaController.getSelGenericPropByStruct(nmaController.getSelectedStructure());
                        return item.getColor(selGenericProperty,
                                dataset.getPropertyValuesRange(PropertyController_OLD.getDefault()
                                        .getIdentifier(selGenericProperty), false));
                    }
                }
            }
        }
        return Color.DEFAULT_COLOR;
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
