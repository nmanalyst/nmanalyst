package com.caversoft.core.lock;

/**
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id$
 */
public abstract class SimpleLockable implements Lockable {

    /**
     * Locked flag. Use for concurrent modification prevention.
     */
    private boolean locked;

    public SimpleLockable() {
        locked = false;
    }

    public SimpleLockable(boolean locked) {
        this.locked = locked;
    }

    @Override
    public boolean acquireLock() {
        if (locked) {
            return false;
        }
        locked = true;
        return true;
    }

    @Override
    public boolean unlock() {
        if (!locked) {
            return false;
        }
        locked = false;
        return true;
    }

    @Override
    public boolean isLocked() {
        return locked;
    }
}
