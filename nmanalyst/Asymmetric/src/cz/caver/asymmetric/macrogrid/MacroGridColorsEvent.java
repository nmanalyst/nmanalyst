package cz.caver.asymmetric.macrogrid;

import com.caversoft.color.Color;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;

/**
 *
 * @author Jan Byška <author01@nmanalyst.invalid>
 */
public class MacroGridColorsEvent {

    private Tunnel tunnel;
    private Integer key;
    private List<Color> colors;

    public MacroGridColorsEvent(Tunnel tunnel, Integer key, List<Color> colors) {
        this.tunnel = tunnel;
        this.key = key;
        this.colors = colors;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public Integer getKey() {
        return key;
    }

    public List<Color> getColors() {
        return colors;
    }
}
