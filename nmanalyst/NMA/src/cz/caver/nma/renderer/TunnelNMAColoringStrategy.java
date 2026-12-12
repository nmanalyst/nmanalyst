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
import cz.caver.nma.model.TunnelChartResult;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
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

        // ============ Combined mode path ============
        if (combination != null && combination.getActiveModeCombinationCount() > 0) {
            NMACombination phaseSelection = nmaController.getActiveCnmvPhaseSelection(struct);

            // ============ Priority 1: Direct CNMV dataset lookup (exact values) ============
            // When user clicked a CNMV column header AND the CNMV dataset exists,
            // read directly from the dataset. This guarantees the 3D sphere color
            // is IDENTICAL to the chart cell color — including boundary spheres
            // that the lightweight overlay may skip.
            if (phaseSelection != null) {
                // the CNMV chart on screen only when it is this tunnel's structure's, and that structure's property
                // (apply 264; B2c-3, T41: another structure's chart and the selected structure's property were read)
                NMADataset combDataset = nmaController.getCombineDatasetOf(struct);
                if (combDataset != null && !combDataset.getDataItems().isEmpty()) {
                    PropertyValue_OLD rowKey = new PropertyValue_OLD((double) index);
                    PropertyValue_OLD columnKey = buildCnmvColumnKey(phaseSelection);
                    if (columnKey != null) {
                        NMADataItem item = combDataset.getPair(rowKey, columnKey);
                        if (item != null && computedForThisTunnel(item, tunnel, struct, nmaController, true)) {
                            GenericProperty selProp = nmaController.getSelGenericPropCombinedByStruct(struct);
                            if (selProp != null) {
                                try {
                                    return item.getColor(selProp,
                                            combDataset.getPropertyValuesRange(
                                                    PropertyController_OLD.getDefault()
                                                            .getIdentifier(selProp), false));
                                } catch (Exception ex) {
                                    // Fall through to overlay
                                }
                            }
                        }
                    }
                }
            }

            // ============ Priority 2: Lightweight overlay ============
            // Used in ALL other combo cases:
            // - Modes selected from SNMV/GUI (CNMV not yet computed)
            // - CNMV header clicked but dataset lookup failed for some reason
            // - Phase selection active but CNMV dataset doesn't exist
            Map<Integer, NMADataItem> overlay = nmaController.getComboOverlayForTunnel(struct, tunnel);
            if (overlay != null && overlay.containsKey(index)) {
                NMADataItem item = overlay.get(index);
                // this tunnel's structure's property and its own overlay's range (apply 264: the selected structure's
                // property and the range of whichever overlay was computed last)
                GenericProperty selProp = nmaController.getSelGenericPropCombinedByStruct(struct);
                if (selProp == null) {
                    selProp = nmaController.getSelGenericPropByStruct(struct);
                }
                Range range = nmaController.getComboOverlayRange(struct);
                if (item != null && selProp != null && range != null) {
                    try {
                        return item.getColor(selProp, range);
                    } catch (Exception ex) {
                        return Color.DEFAULT_COLOR;
                    }
                }
            }

            return Color.DEFAULT_COLOR;
        }

        // ============ Single mode path ============
        // the SNMV chart's cell only when it is this tunnel's structure's, in that structure's property (apply 265, D;
        // apply 264's review F8: the one chart on screen, whichever structure's, and the selected structure's property)
        NMADataset dataset = nmaController.getDataset(NMADataType.NMA);
        if (dataset != null) {
            NMA activeMode = nmaController.getActiveModeByStruct(struct);
            if (activeMode != null) {
                NMADataItem item = dataset.getPair(
                        new PropertyValue_OLD((double) index),
                        new PropertyValue_OLD((double) activeMode.getNumber()));
                if (item != null && item.getMode() != null && struct.equals(item.getMode().getStructure())
                        && computedForThisTunnel(item, tunnel, struct, nmaController, false)) {
                    GenericProperty selGenericProperty = nmaController.getSelGenericPropByStruct(struct);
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
     * Whether a chart's cell may colour this tunnel: the chart was computed for it (apply 267: every tunnel of a structure
     * took the active tunnel's cells by sphere number). A cell that names no tunnel (a computed CNMV chart's, a loaded SNMV
     * chart's with no stored tunnel): the tunnel the CNMV chart on screen was computed for, as its record names it (the
     * review's T1-1: a chart kept on screen after the active tunnel changed), else the structure's active tunnel. Tunnels
     * by internal id (the review's T2-2: Tunnel.equals reads the tunnel's result, which may be null).
     */
    private static boolean computedForThisTunnel(NMADataItem item, Tunnel tunnel, Structure struct, NMAController c,
            boolean combined) {
        int id = item.getComputedForTunnelInternalId();
        if (id < 0) {
            TunnelChartResult shown = combined ? c.getShownCnmvChartKey(struct) : null;
            Tunnel chartTunnel = shown != null && shown.getTunnel() != null ? shown.getTunnel() : c.getActiveTunnelByStruct(struct);
            id = chartTunnel == null ? -1 : chartTunnel.getInternalId();
        }
        return id >= 0 && id == tunnel.getInternalId();
    }

    /**
     * Builds the CNMV dataset column key from an NMACombination's modes and
     * phases. Must match the key format used by the CNMV dataset (e.g., "[13,
     * -14, 15]").
     */
    private PropertyValue_OLD buildCnmvColumnKey(NMACombination comb) {
        try {
            List<Integer> returnList = new java.util.ArrayList<>();
            Iterator<NMA> modeIt = comb.getNmaSet().iterator();
            Iterator<Float> phaseIt = comb.getPhases().iterator();
            while (modeIt.hasNext() && phaseIt.hasNext()) {
                int modeNum = modeIt.next().getNumber() + 1;
                float phase = phaseIt.next();
                if (Math.signum(phase) == -1) {
                    returnList.add(-1 * modeNum);
                } else {
                    returnList.add(modeNum);
                }
            }
            return new PropertyValue_OLD(returnList.toString());
        } catch (Exception ex) {
            return null;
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
