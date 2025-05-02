/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.workspace.impl;

/**
 *
 * @author Pierre
 */
/**
 * SPI for components that need to perform actions *after* the main
 * workspace state loading and directory registration is complete.
 */
public interface PostLoadProcessor {
    /**
     * Called by WorkspaceController after main state loading and
     * directory registration are finished. Implementations should
     * trigger their main post-load logic here.
     */
    void processAfterLoad();
}
