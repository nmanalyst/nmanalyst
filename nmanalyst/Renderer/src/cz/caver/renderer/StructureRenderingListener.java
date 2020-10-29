package cz.caver.renderer;

/**
 * Interface representing a component which is able to listen and react to
 * structure rendering changes.
 */
public interface StructureRenderingListener {

    /**
     * Implements reaction on structure rendering start.
     */
    public void structureRenderingStarted();

    /**
     * Implements reaction on structure rendering finish.
     */
    public void structureRenderingFinished();

    /**
     * Represents a reaction on a structure rendering type activation.
     *
     * @param e event that carries activated rendering type
     */
    public void structureRenderingTypeActivated(StructureRenderingEvent e);

    /**
     * Represents a reaction on a structure rendering type deactivation.
     *
     * @param e event that carries deactivated rendering type
     */
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e);

    /**
     * Implements reaction on change of the active struture rendering types set.
     */
    public void structureRenderingTypesChanged();

    /**
     * Event that is fired when renderable structure is shown or hidden.
     *
     * @param e event that carries related structure
     */
    public void structureVisibilityChanged(StructureRenderingEvent e);

    /**
     * Event that is fired when renderable structure is locked or unlocked.
     *
     * @param e event that carries related structure
     */
    public void structureStateChanged(StructureRenderingEvent e);
}
