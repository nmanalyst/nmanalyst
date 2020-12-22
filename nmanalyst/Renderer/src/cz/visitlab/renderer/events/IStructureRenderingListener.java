package cz.visitlab.renderer.events;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureListener;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.StructureRenderingEvent;
import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.core.events.INotificationBroadcaster;
import java.awt.EventQueue;

/**
 * The interface representing a component which is able to listen and react to structure rendering changes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
public interface IStructureRenderingListener extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when a structure rendering type is activated.
     *
     * @param event the event that carries activated rendering type
     */
    public void structureRenderingTypeActivated(StructureRenderingEvent event);

    /**
     * Invoked when a structure rendering type is deactivated.
     *
     * @param event the event that carries deactivated rendering type
     */
    public void structureRenderingTypeDeactivated(StructureRenderingEvent event);

    /**
     * Invoked when the rendering of a structure has started.
     */
    public void structureRenderingStarted();

    /**
     * Invoked when the rendering of all structures has finished.
     */
    public void structureRenderingFinished();

    /**
     * A convenience method that is invoked when some active structures were removed. The main intention for this event
     * is to enable reaction to structures activity changes without the need to register
     * {@link StructureActivityListener}.
     */
    public void activeStructuresRemoved();

    /**
     * Invoked when a structure visibility has changed.
     *
     * @param event the event that carries the corresponding structure
     */
    public void structureVisibilityChanged(StructureRenderingEvent event);

    /**
     * Invoked when a structure has been locked or unlocked.
     *
     * @param event the event that carries the corresponding structure
     */
    public void structureLockStateChanged(StructureRenderingEvent event);

//==============================================================================
// Deault mehotds
//==============================================================================
    /**
     * Notifies all listeners registered with a specified broadcaster that a structure rendering type has been
     * activated. The event is fired in the dispatch thread of the system EventQueue.
     *
     * @param broadcaster   the relevant broadcaster whose listeners will be notified
     * @param structure     the structure relevant to the event
     * @param renderingType the activated rendering type
     */
    public static void fireStructureRenderingTypeActivatedEvent(INotificationBroadcaster broadcaster, Structure structure, RenderingType renderingType) {
        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                final StructureRenderingEvent event = new StructureRenderingEvent(broadcaster, structure, renderingType);
                broadcaster.getSpecificListeners(IStructureRenderingListener.class).forEach((listener) -> {
                    listener.structureRenderingTypeActivated(event);
                });
            }
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a structure rendering type has been
     * deactivated.
     *
     * @param broadcaster   the relevant broadcaster whose listeners will be notified
     * @param structure     the structure relevant to the event
     * @param renderingType the deactivated rendering type
     */
    public static void fireStructureRenderingTypeDeactivatedEvent(INotificationBroadcaster broadcaster, Structure structure, RenderingType renderingType) {
        final StructureRenderingEvent event = new StructureRenderingEvent(broadcaster, structure, renderingType);
        broadcaster.getSpecificListeners(IStructureRenderingListener.class).forEach((listener) -> {
            listener.structureRenderingTypeDeactivated(event);
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that the rendering of a structure has started.
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireStructureRenderingStartedEvent(INotificationBroadcaster broadcaster) {
        broadcaster.getSpecificListeners(IStructureRenderingListener.class).forEach((listener) -> {
            listener.structureRenderingStarted();
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that the rendering of all structures has finished.
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireStructureRenderingFinishedEvent(INotificationBroadcaster broadcaster) {
        broadcaster.getSpecificListeners(IStructureRenderingListener.class).forEach((listener) -> {
            listener.structureRenderingFinished();
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that some active structures were removed.
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireActiveStructuresRemovedEvent(INotificationBroadcaster broadcaster) {
        broadcaster.getSpecificListeners(IStructureRenderingListener.class).forEach((listener) -> {
            listener.activeStructuresRemoved();
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a structure visibility has changed.
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     * @param structure   the corresponding structure
     */
    public static /*synchronized*/ void fireStructureVisibilityChangedEvent(INotificationBroadcaster broadcaster, Structure structure) {
        StructureRenderingEvent event = new StructureRenderingEvent(broadcaster, structure, null);
        broadcaster.getSpecificListeners(IStructureRenderingListener.class).forEach((listener) -> {
            listener.structureVisibilityChanged(event);
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a structure has been locked or unlocked.
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     * @param structure   the corresponding structure
     */
    public static void fireStructureLockStateChangedEvent(INotificationBroadcaster broadcaster, Structure structure) {
        StructureRenderingEvent event = new StructureRenderingEvent(broadcaster, structure, null);
        broadcaster.getSpecificListeners(IStructureRenderingListener.class).forEach((listener) -> {
            listener.structureLockStateChanged(event);
        });
    }
}
