package cz.caver.nma;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.strategy.AbstractAtomColoringStrategy;
import com.caversoft.structure.primary.Atom;
import cz.caver.gui.functions.Functions;
import java.util.HashMap;
import java.util.Map;
import org.openide.util.Lookup;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NormalModeColoringStrategy extends AbstractAtomColoringStrategy {

    private static final Log LOG_NMA = new Log(Functions.class);

    public NormalModeColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "NormalModeColoringStrategy", isDefault);
    }

    /**
     * What the colouring panels display.
     * <p>
     * Deliberately NOT the name. The name -- "NormalModeColoringStrategy" -- is this strategy's
     * identity: the colour controller files strategies under it, the NMA module looks it up by that
     * literal, and saved colour schemes record it as their {@code strategy} attribute. Only the
     * label changes here, so it reads like its neighbours ("B-factor", "Rainbow") while every lookup
     * and every scheme already on disk keeps working. The selection colouring panel's wrapper
     * delegates {@code toString()} here as well. Pinned by
     * {@code NormalModeColoringStrategyLabelTest}.
     */
    @Override
    public String toString() {
        return "Normal mode fluctuation";
    }

    @Override
    public Color getColor(Atom atom, ColorProfile profile) {
        NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
        Structure structure = atom.getStructure();

        // Non-blocking check for computation completion
        ComputationState state = nmaController.getComputationStatesByStruct(structure);
        if (state != ComputationState.COMPLETED) {
            // Fluctuations not yet computed; return default color
            return Color.DEFAULT_COLOR;
        }

        Double value = nmaController.getFluctuationByStruct(structure, atom.getResidue());

        return getColor((int) (value * 100), profile);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Color getColor(int index, ColorProfile profile) {
        if (profile == null) {
            return new Color();
        }

        if (getColors(profile) == null || getColors(profile).get(index) == null) {

            Color color = Color.DEFAULT_COLOR;
            color = Color.interpolate(Color.BLUE, Color.RED, index / 100.0f);
            setColor(index, new Color(Math.min(color.getR(), 1), Math.min(color.getG(), 1), Math.min(color.getB(), 1)), profile);

        }
        return getColors(profile).get(index);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        HashMap<Integer, String> map = new HashMap<>();
        for (int i = 0; i < 100; i++) {
            map.put(i, i / 100.f + "-" + ((i + 1) / 100.f));
        }
        return map;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getElementName(int elementId) {
        return String.valueOf(elementId);
    }

}
