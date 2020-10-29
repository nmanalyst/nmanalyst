package cz.caver.controller.devel;

/**
 * Interface representing a component which is able to listen and channel
 * and binding site changes.
 */
public interface CenterPointEventListener {

    /**
     * Represents a reaction on a change of current binding site.
     * @param e event that carries changed binding site
     */
    public void centerPointChanged(CenterPointEvent e);
}
