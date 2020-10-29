package cz.caver.controller.algorithm.pore;

import java.util.Set;
import javax.vecmath.Matrix3f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PoreComputationParams {
    
    private float sampling = 0.5f;
    private Set<String> includedResiduesTypes;
    private Set<String> excludedResiduesTypes;
    private Set<String> excludedResiduesExact;
    private Set<Integer> excludedAtomsExact;
    private Vector3f translation = new Vector3f();
    
    public void setTranslation(Vector3f v) {
        translation = v;
    }
    
    public Vector3f getTranslation() {
        return translation;
    }
    
    public float getSampling() {
        return sampling;
    }

    public void setSampling(float sampling) {
        this.sampling = sampling;
    }    
    
    // TESTING
    private boolean generateAtomsSets = false;
    
    public void testGenerateAtomsSets(boolean state) {
        generateAtomsSets = state;
    }
    
    public boolean getTestGenerateAtomsSets() {
        return generateAtomsSets;
    }
    
    public void setIncludedResiduesTypes(Set<String> types) {
        includedResiduesTypes = types;
    }
    
    public Set<String> getIncludedResiduesTypes() {
        return includedResiduesTypes;
    }
    
    public void setExcludedResiduesTypes(Set<String> types) {
        excludedResiduesTypes = types;
    }
    
    public Set<String> getExcludedResiduesTypes() {
        return excludedResiduesTypes;
    }
    
    public void setExcludedResiduesExact(Set<String> types) {
        excludedResiduesExact = types;
    }
    
    public Set<String> getExcludedResiduesExact() {
        return excludedResiduesExact;
    }
    
    public void setExcludedAtomsExact(Set<Integer> atoms) {
        excludedAtomsExact = atoms;
    }
    
    public Set<Integer> getExcludedAtomsExact() {
        return excludedAtomsExact;
    }
}
