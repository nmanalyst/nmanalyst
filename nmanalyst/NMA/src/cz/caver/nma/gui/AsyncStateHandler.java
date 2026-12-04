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

    public CompletableFuture<Void> waitForState() {
        synchronized (lock) {
            return stateChangeFuture;
        }
    }
}
