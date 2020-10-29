package cz.caver.visualization.tunnel.molecollar;

import cz.caver.visualization.tunnel.gui.StructureTunnelProviderlListener;

/**
 * The listener interface for receiving "interesting" events regarding the
 * MoleCollar visualization.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @see MoleCollarController
 */
public interface MoleCollarListener extends StructureTunnelProviderlListener {

    /**
     * Invoked when a new contour is added to the visualization.
     */
    //public void contourAdded();

    /**
     * Invoked when a new residue is added to the visualization.
     */
    //public void residueAdded();

    /**
     * Invoked when a active contour was changed.
     */
    //public void activeContoursChanged();

    /**
     * Invoked when a selected contour was changed.
     */
   // public void selectedContourChanged();

    /**
     * Invoked when a user changes the coloring scheme for the visualization.
     */
   // public void coloringChanged();

}
