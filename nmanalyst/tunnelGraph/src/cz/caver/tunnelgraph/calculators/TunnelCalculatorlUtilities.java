package cz.caver.tunnelgraph.calculators;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.structure.controller.StructureController;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @date $Id$
 */
public class TunnelCalculatorlUtilities {

    public static double distance(Vector4f g1, Vector4f g2) {
        double distance = Math.sqrt(Math.pow(g1.x - g2.x, 2)
                + Math.pow(g1.y - g2.y, 2)
                + Math.pow(g1.z - g2.z, 2));
        return distance;
    }

    public static Structure getSelectedStructure(StructureController structureManager) {
        //List<Structure> activeStructures = structureManager.getActiveStructures();
        //activeStructures.size() == 1) ? activeStructures.get(0) : null;
        Structure selected = structureManager.getFirstActiveStructure(); 
        return selected;
    }

    public static double minWidth(TunnelSnapshot tunnel) {
        double minWidth = Double.MAX_VALUE;
        for (int i = 0; i < tunnel.getSphereCount(); i++) {
            Vector4f sphere = tunnel.getSphere(i);
            minWidth = Math.min(minWidth, sphere.w);
        }
        return minWidth;
    }

    public static double avgWidth(TunnelSnapshot tunnel) {
        double widthSum = 0;
        for (int i = 0; i < tunnel.getSphereCount(); i++) {
            Vector4f sphere = tunnel.getSphere(i);
            widthSum += sphere.w;
        }
        return widthSum / tunnel.getSphereCount();
    }

    public static double length(TunnelSnapshot tunnel) {
        double length = 0;
        Vector4f a;
        Vector4f b = tunnel.getSphere(0);
        for (int i = 1; i < tunnel.getSphereCount(); i++) {
            a = b;
            b = tunnel.getSphere(i);
            length += distance(a, b);
        }
        return length;
    }

    public static double curvature(TunnelSnapshot tunnel) {
        double length = length(tunnel);
        double distance = distance(tunnel.getSphere(0), tunnel.getSphere(tunnel.getSphereCount() - 1));

        return length / distance;
    }
}
