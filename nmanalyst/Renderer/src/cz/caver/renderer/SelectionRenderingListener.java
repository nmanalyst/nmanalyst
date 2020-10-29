package cz.caver.renderer;

/**
 * Interface representing a component which is able to listen and react to
 * selection rendering changes.
 */
public interface SelectionRenderingListener {

    /**
     * Implements reaction on rendering start.
     */
    public void renderingStarted();

    /**
     * Implements reaction on rendering finish.
     */
    public void renderingFinished();

    /**
     * Represents a reaction on a rendering type activation.
     *
     * @param e event that carries activated rendering type
     */
    public void renderingTypeActivated(SelectionRenderingEvent e);

    /**
     * Represents a reaction on a rendering type deactivation.
     *
     * @param e event that carries deactivated rendering type
     */
    public void renderingTypeDeactivated(SelectionRenderingEvent e);

    /**
     * Implements reaction on change of the active rendering types set.
     */
    public void renderingTypesChanged();

    /**
     * Event that is fired when renderable is shown or hidden.
     *
     * @param e event that carries related selection
     */
    public void visibilityChanged(SelectionRenderingEvent e);

    /**
     * Event that is fired when renderable is locked or unlocked.
     *
     * @param e event that carries related selection
     */
    public void stateChanged(SelectionRenderingEvent e);
}
