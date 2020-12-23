package com.caversoft.core.lock;

/**
 * Gives an entity a lock ability, to prevent concurrent modification.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public interface Lockable {

    /**
     * Locks the entity to prevent concurrent modification.
     *
     * @return true if entity was locked before
     */
    boolean acquireLock();

    /**
     * Unlocks the entity to enable deliberate usage.
     *
     * @return true if entity was unlocked before
     */
    boolean unlock();

    /**
     * Determines if the entity is locked.
     *
     * @return true, if entity is locked, false otherwise
     */
    boolean isLocked();
}
