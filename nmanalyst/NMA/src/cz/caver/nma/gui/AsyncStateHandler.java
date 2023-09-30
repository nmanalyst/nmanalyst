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
        synchronized (lock) {
            stateChangeFuture.complete(null);
        }
    }

    public CompletableFuture<Void> waitForState() {
        synchronized (lock) {
            return stateChangeFuture;
        }
    }
}
