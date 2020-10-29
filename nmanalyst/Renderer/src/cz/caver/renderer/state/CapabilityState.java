package cz.caver.renderer.state;

import cz.caver.renderer.util.GLUtils;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class CapabilityState extends GLState implements Cloneable {
    
    protected int capability;
    protected boolean enabled;
    
    public CapabilityState(String name, GL2GL3 gl, int capability) {
        super(name);
        this.capability = capability;
        enabled = gl.glIsEnabled(capability);
    }
    
    public CapabilityState(CapabilityState state) {
        super(state.name);
        capability = state.capability;
        enabled = state.enabled;
    }

    public int getCapability() {
        return capability;
    }
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public void set(GL2GL3 gl, CapabilityState state) {
        if (enabled != state.enabled) {
            setEnabled(gl, state.enabled);
        }
    }
    
    public void setEnabled(GL2GL3 gl, boolean enabled) {
        this.enabled = enabled;
        GLUtils.setCapabilityEnabled(gl, capability, enabled);
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 37 * hash + this.capability;
        hash = 37 * hash + (this.enabled ? 1 : 0);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final CapabilityState other = (CapabilityState) obj;
        if (this.capability != other.capability) {
            return false;
        }
        if (this.enabled != other.enabled) {
            return false;
        }
        return true;
    }
    
    @Override
    public CapabilityState clone() {
        try {
            return (CapabilityState) super.clone();
        } catch (CloneNotSupportedException ex) {
            throw new InternalError(ex.getMessage());
        }
    }

    @Override
    public String toString() {
        return name + ": enabled = " + enabled;
    }
    
}
