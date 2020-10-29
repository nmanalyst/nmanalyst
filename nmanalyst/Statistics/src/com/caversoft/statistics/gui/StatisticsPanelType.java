package com.caversoft.statistics.gui;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.gui.PanelType;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Representation of a statistics panel type.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = "04be4d6e-8608-49ea-866c-7cf209ac2d96")
public enum StatisticsPanelType implements PanelType {
    
    @XStreamAlias("TUNNELS")
    TUNNELS,
    
    @XStreamAlias("RESIDUES")
    RESIDUES,
    
    @XStreamAlias("BOTTLENECKS")
    BOTTLENECKS
    
}
