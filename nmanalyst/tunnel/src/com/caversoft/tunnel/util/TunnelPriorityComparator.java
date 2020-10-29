package com.caversoft.tunnel.util;

import com.caversoft.tunnel.model.Tunnel;
import java.util.Comparator;

/**
 * Compares tunnels according to their priority (or rank) within their result
 * set.
 * 
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 */
public class TunnelPriorityComparator implements Comparator<Tunnel> {

    @Override
    public int compare(Tunnel t1, Tunnel t2) {
        return t1.getPriority() - t2.getPriority();
    }
    
}
