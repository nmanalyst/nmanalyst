package cz.visitlab.structure.controller;

import com.caversoft.structure.Structure;
import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.core.events.INotificationBroadcaster;
import java.util.Collections;
import java.util.List;
import lombok.NonNull;

/**
 * Interface representing a component which is able to listen and react to structure(s) activity events. <<interface>>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <A href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IStructureActivityListener extends IGenericEventListener {

    /**
     * Represents a reaction on an active structure(s) addition.
     *
     * @param structures added active structure(s)
     */
    void activeStructuresAdded(@NonNull List<Structure> structures);

    /**
     * Represents a reaction on an active structure(s) removal.
     *
     * @param structures removed active structure(s)
     */
    void activeStructuresRemoved(@NonNull List<Structure> structures);

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners registered with a specified broadcaster that structure(s) have been activated.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     * @param structures  the structures relevant to the event
     */
    public static void fireActiveStructuresAdded(@NonNull INotificationBroadcaster broadcaster, @NonNull List<Structure> structures) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(IStructureActivityListener.class).forEach((listener) -> {
                listener.activeStructuresAdded(structures);
            });
        }
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a structure have been activated.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     * @param structures  the structures relevant to the event
     */
    public static void fireActiveStructureAdded(@NonNull INotificationBroadcaster broadcaster, @NonNull Structure structure) {
        fireActiveStructuresAdded(broadcaster, Collections.singletonList(structure));
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that structure(s) have been deactivated.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     * @param structures  the structures relevant to the event
     */
    public static void fireActiveStructuresRemoved(@NonNull INotificationBroadcaster broadcaster, @NonNull List<Structure> structures) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(IStructureActivityListener.class).forEach((listener) -> {
                listener.activeStructuresRemoved(structures);
            });
        }
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a structure have been deactivated.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     * @param structure   the structure relevant to the event
     */
    public static void fireActiveStructureRemoved(@NonNull INotificationBroadcaster broadcaster, @NonNull Structure structure) {
        fireActiveStructuresRemoved(broadcaster, Collections.singletonList(structure));
    }

}
