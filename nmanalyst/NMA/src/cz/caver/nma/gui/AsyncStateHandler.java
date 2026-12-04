/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.gui;

import java.util.concurrent.CompletableFuture;

/**
 *
 * @author Pierre
 */
public class AsyncStateHandler {

    private CompletableFuture<Void> stateChangeFuture = CompletableFuture.completedFuture(null);
    private final Object lock = new Object();

    public void signalStateChange() {
        synchronized (lock) {
            stateChangeFuture = new CompletableFuture<>();
        }
    }

    public void signalStateStable() {
        CompletableFuture<Void> stable;
        synchronized (lock) {
            stable = stateChangeFuture;
        }
        // Completed after the lock (apply 230): completing runs the waiters' callbacks on this thread, and they take the
        // controller's map locks and do Swing work, which must not run while this lock is held.
        stable.complete(null);
    }

    /**
     * Starts a change as {@link #signalStateChange()} does and returns that change's own future, set together with it,
     * for {@link #signalStateStable(CompletableFuture)} (apply 230).
     */
    public CompletableFuture<Void> beginStateChange() {
        synchronized (lock) {
            signalStateChange();
            return stateChangeFuture;
        }
    }

    /**
     * Ends the change {@link #beginStateChange()} returned (apply 230): its own waiters run, on this thread, even when
     * another change began in between; that change's waiters wait for its own end.
     */
    public void signalStateStable(CompletableFuture<Void> change) {
        change.complete(null);
    }

    public CompletableFuture<Void> waitForState() {
        synchronized (lock) {
            return stateChangeFuture;
        }
    }
}
