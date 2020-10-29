package cz.caver.renderer.state;

import cz.caver.renderer.util.GLUtils;
import com.jogamp.opengl.GL2GL3;
import java.util.Arrays;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class IndexedCapabilityState extends GLState implements Cloneable {
    
    protected int capability;
    protected boolean[] enabled;
    
    public IndexedCapabilityState(String name, GL2GL3 gl, int capability, int count) {
        super(name);
        this.capability = capability;
        enabled = new boolean[count];
        for (int i = 0; i < count; i++) {
            enabled[i] = gl.glIsEnabled(capability + i);
        }
    }
    
    public IndexedCapabilityState(IndexedCapabilityState state) {
        super(state.name);
        capability = state.capability;
        enabled = Arrays.copyOf(state.enabled, state.enabled.length);
    }

    public int getCapability() {
        return capability;
    }
    
    public boolean isEnabled(int index) {
        return enabled[index];
    }
    
    public void set(GL2GL3 gl, IndexedCapabilityState state) {
        for (int i = 0; i < enabled.length; i++) {
            if (enabled[i] != state.enabled[i]) {
                setEnabled(gl, i, state.enabled[i]);
            }
        }
    }
    
    public void setEnabled(GL2GL3 gl, int index, boolean enabled) {
        this.enabled[index] = enabled;
        GLUtils.setCapabilityEnabled(gl, capability + index, enabled);
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 37 * hash + this.capability;
        hash = 37 * hash + Arrays.hashCode(enabled);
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
        final IndexedCapabilityState other = (IndexedCapabilityState) obj;
        if (this.capability != other.capability) {
            return false;
        }
        if (!Arrays.equals(this.enabled, other.enabled)) {
            return false;
        }
        return true;
    }
    
    @Override
    public IndexedCapabilityState clone() {
        try {
            return (IndexedCapabilityState) super.clone();
        } catch (CloneNotSupportedException ex) {
            throw new InternalError(ex.getMessage());
        }
    }

    @Override
    public String toString() {
        return name + ": enabled = " + enabled;
    }
    
}
