/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.tunnel.model.StorableTunnel;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.workspace.old.StorableDataset;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@WorkspaceType(uuid = "06346663-913d-4e09-87a0-64f64677d22a",
        fieldOrder = {"structure", "datasets", "activeTunnel", "cursorPosition",
            "computationDirectory", "chartComboBoxString", "amplitude",
            "conformerAmplitude", "gateScanProvenance", "gateScanRows", "columnOrder"})
public class StorableCombineNMAChart {

    /**
     * The value of {@link #columnOrder} for a chart shown in gate-opening order.
     */
    public static final String COLUMN_ORDER_GATE_OPENING = "gateOpening";

    @XStreamAlias("structure")
    public StorableStructure structure;

    @XStreamAlias("datasets")
    public Map<StorableTunnel, StorableDataset> datasets = new HashMap<>();

    /**
     * The currently active tunnel stored in controller.
     */
    @XStreamAlias("activeTunnel")
    public Optional<StorableTunnel> activeTunnel = Optional.empty();

    /**
     * The positions of MoleCollar cursor. TODO change to allow multiple values
     * later.
     */
    @XStreamAlias("cursorPosition")
    public double cursorPosition;

    @XStreamAlias("computationDirectory")
    public File computationDirectory;

    @XStreamAlias("chartComboBoxString")
    public String chartComboBoxString;
    
    /**
     * The SCREENING amplitude the chart cells were computed at.
     */
    @XStreamAlias("amplitude")
    public float amplitude;

    /**
     * The TRAJECTORY amplitude conformers are generated at. Separate from
     * {@link #amplitude} because the two drive different computations and must not
     * be conflated. Workspaces written before this field existed deserialize it as
     * 0.0f, which the load path treats as absent.
     */
    @XStreamAlias("conformerAmplitude")
    public float conformerAmplitude;

    /**
     * Provenance of the imported gate-scan table, or {@code null} when this
     * chart has none.
     * <p>
     * NULL IS THE PRE-CHANGE STATE AND IS NOT AN ERROR. A workspace saved before
     * these two fields existed deserializes them as null, which is exactly the
     * "no table" signal the chart needs in order to fall back to mode-number
     * ordering. That is why both are reference types and why neither is given an
     * initialiser: an empty list would be indistinguishable from a table that
     * was imported and turned out to hold nothing.
     */
    @XStreamAlias("gateScanProvenance")
    public StorableGateScanProvenance gateScanProvenance;

    /**
     * The gate-scan rows, one per canonical sign combination, or {@code null}
     * when this chart has no imported table.
     * <p>
     * Written and read only together with {@link #gateScanProvenance}: a row set
     * without its provenance cannot be verified against the workspace and must
     * not be used, so the save site writes both or neither.
     */
    @XStreamAlias("gateScanRows")
    public List<StorableGateScanRow> gateScanRows;

    /**
     * The column order the chart was shown in: {@link #COLUMN_ORDER_GATE_OPENING}, or {@code null} for mode-number
     * order.
     * <p>
     * NULL IS NOT WRITTEN. XStream skips a null field, so a chart saved in mode-number order carries no such element
     * and stays readable by builds without this field, which fail the whole load on an element they do not know. A
     * workspace written before this field existed reads it as null: mode-number order, as such workspaces always
     * opened. Set only together with {@link #gateScanRows}, since the ranking cannot be shown without them.
     */
    @XStreamAlias("columnOrder")
    public String columnOrder;

    public StorableCombineNMAChart() {
        // For deserialization
    }

}
