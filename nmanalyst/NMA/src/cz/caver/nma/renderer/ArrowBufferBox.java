package cz.caver.nma.renderer;

import com.caversoft.structure.secondary.SecondaryStructureElementPart;

/**
 *
 * @author tomas
 */
public class ArrowBufferBox {

    private final WaterArrowBuffer startBuffer;
    private final WaterArrowBuffer centerBuffer;
    private final WaterArrowBuffer endBuffer;

    public ArrowBufferBox(WaterArrowBuffer start, WaterArrowBuffer center, WaterArrowBuffer end) {
        this.startBuffer = start;
        this.centerBuffer = center;
        this.endBuffer = end;
    }

    public WaterArrowBuffer get(SecondaryStructureElementPart part) {
        switch (part) {
            case START:
                return startBuffer;
            case CENTER:
                return centerBuffer;
            case END:
                return endBuffer;
            default:
                return null;
        }
    }
}
