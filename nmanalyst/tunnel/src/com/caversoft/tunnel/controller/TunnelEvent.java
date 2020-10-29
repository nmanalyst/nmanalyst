package com.caversoft.tunnel.controller;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import java.util.EventObject;

/**
 * Representation of an event related to tunnels.
 */
public class TunnelEvent extends EventObject {

    /**
     * Structure, to which the occured event relates.
     */
    private Structure structure;
    /**
     * TunnelResult, to which the occured event relates.
     */
    private TunnelResult result;
    /**
     * Tunnel to which the occured event relates.
     */
    private Tunnel tunnel;
    /**
     * Parameters used for the computation of TunnelResult.
     */
    private Caver3Params params;

    public TunnelEvent(Object source, Structure structure, TunnelResult result, Tunnel tunnel, Caver3Params params) {
        super(source);
        this.structure = structure;
        this.result = result;
        this.tunnel = tunnel;
        this.params = params;
    }

    public Structure getStructure() {
        return this.structure;
    }

    public TunnelResult getTunnelResult() {
        return result;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public Caver3Params getCaver3Params() {
        return this.params;
    }
}
