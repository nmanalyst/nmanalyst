package cz.caver.nma;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.strategy.AbstractAtomColoringStrategy;
import com.caversoft.structure.primary.Atom;
import java.util.HashMap;
import java.util.Map;
import org.openide.util.Lookup;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NormalModeColoringStrategy extends AbstractAtomColoringStrategy {

    public NormalModeColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "NormalModeColoringStrategy", isDefault);
    }

    @Override
    public Color getColor(Atom atom, ColorProfile profile) {
        NMAController controller = Lookup.getDefault().lookup(NMAController.class);

        Structure structure = atom.getStructure();
        if (controller.getIsFromWorkspaceVolatile()) {
            controller.waitForFluctuationsComputation(structure);
        }

        double value = controller.getFluctuationByStruct(atom.getStructure(), atom.getResidue());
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
