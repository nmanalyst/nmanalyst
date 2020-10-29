package cz.caver.renderer;

import com.caversoft.structure.Structure;
import java.util.EventObject;

/**
 * Event related to structure rendering types change.
 */
public class StructureRenderingEvent extends EventObject {

    /**
     * Rendering type, to which the occured event relates.
     */
    private RenderingType renderingType;
    /**
     * Related structure, to which the occured event relates.
     */
    private Structure structure;

    public StructureRenderingEvent(Object source, Structure structure, RenderingType renderingType) {
        super(source);
        this.structure = structure;
        this.renderingType = renderingType;
    }

    /**
     * @return null if all active structures are involved, structure otherwise
     */
    public Structure getStructure() {
        return structure;
    }

    public RenderingType getRenderingType() {
        return renderingType;
    }
}
