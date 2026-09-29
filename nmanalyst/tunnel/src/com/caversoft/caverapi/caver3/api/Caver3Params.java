package com.caversoft.caverapi.caver3.api;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.beans.PropertyChangeSupport;
import com.caversoft.sites.Site;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import one.util.streamex.StreamEx;
import org.openide.util.Lookup;

/**
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Caver3Params {

    public static enum Property {
        startFrame,
        endFrame,
        tunnelCount,
        maxDistance,
        desiredRadius,
        minProbeRadius,
        clusteringThreshold,
        shellDepth,
        shellRadius,
        preferredTargetDir,
        approximationNumber,
        sparsity,
        includedResidueTypes,
        excludedResidueTypes,
        excludedResidues,
        excludedAtoms,
        startingResidues,
        startingAtoms,
        tunnelSamplingStep,
        saveVisualization
    }
    
    /**
     * Index of the first frame.
     */
    private int startFrame = 1;
    /**
     * Index of the last frame.
     */
    private int endFrame = 1;
    /**
     * Number of tunnels to compute.
     */
    private int tunnelCount = 1;
    /**
     * Maximum distance in A.
     */
    private double maxDistance = 3.0;
    /**
     * Desired radius in A.
     */
    private double desiredRadius = 5.0;
    /**
     * Minimal probe radius.
     */
    private double minProbeRadius = 0.9;
    /**
     * Clustering threshold.
     */
    private double clusteringThreshold = 3.5;
    /**
     * Shell depth.
     */
    private double shellDepth = 4.0;
    /**
     * Shell radius.
     */
    private double shellRadius = 3.0;
    /**
     * Preferred output directory.
     */
    private File preferredTargetDir;
    /**
     * Directory of last computation. Determined in Caver3.compute method.
     */
    private File lastComputationDir = null;
    /**
     * Flag to display all computed tunnels.
     */
    private boolean allTunnels = true;
    /**
     * Number of spheres that approximate every "large" atom
     */
    private int approximationNumber = 12;
    /**
     * Sparsity parameter. Each n-th frame will be taken into the computation.
     */
    private int sparsity = 1;
    /**
     * Reloads last computation data if available.
     */
    private boolean reloadTunnels = false;
    /**
     * Items included and excluded in computation.
     */
    private Set<String> includedResidueTypes = StreamEx.of("AA", "HID", "HIE", "HIP").toSet();
    private Set<String> excludedResidueTypes = Collections.emptySet();
    private Set<String> excludedResidues = Collections.emptySet();
    private Set<Integer> excludedAtoms = Collections.emptySet();
    /**
     * Starting point definition. Either a site or residues and atoms can be
     * specified.
     */
    private Site site = null;
    private Set<String> startingResidues = Collections.emptySet();
    private Set<Integer> startingAtoms = Collections.emptySet();
    /**
     * Sphere sampling step.
     */
    private double tunnelSamplingStep = 0.5;
    /**
     * Whether to save PyMOL and VMD visualization or not, {@code false} by
     * default.
     */
    private boolean saveVisualization = false;
    /**
     * Support for tracking changes of properties.
     */
    private PropertyChangeSupport pcs = new PropertyChangeSupport(this);
    
    /**
     * Default constructor. All attributes are to default values.
     */
    public Caver3Params() {
        Configuration config = Lookup.getDefault().lookup(Configuration.class);
        String caverHome = (String) config.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        preferredTargetDir = new File(caverHome, Caver3.CAVER_3_DIR);
    }

    /**
     * Copy constructor.
     * 
     * @param other 
     */
    public Caver3Params(Caver3Params other) {
        startFrame = other.startFrame;
        endFrame = other.endFrame;
        maxDistance = other.maxDistance;
        desiredRadius = other.desiredRadius;
        minProbeRadius = other.minProbeRadius;
        clusteringThreshold = other.clusteringThreshold;
        shellDepth = other.shellDepth;
        shellRadius = other.shellRadius;
        preferredTargetDir = other.preferredTargetDir;
        approximationNumber = other.approximationNumber;
        sparsity = other.sparsity;
        includedResidueTypes = new TreeSet<>(other.includedResidueTypes);
        excludedResidueTypes = new TreeSet<>(other.excludedResidueTypes);
        excludedResidues = new TreeSet<>(other.excludedResidues);
        excludedAtoms = new TreeSet<>(other.excludedAtoms);
        startingResidues = new LinkedHashSet<>(other.startingResidues);
        startingAtoms = new LinkedHashSet<>(other.startingAtoms);
        tunnelSamplingStep = other.tunnelSamplingStep;
        // TODO site
        site = other.site;
    }
    
    /**
     * Constructor.
     *
     * @param startFrame
     * @param endFrame
     * @param tunnelCount
     * @param maxDistance
     * @param desiredRadius
     * @param minProbeRadius
     * @param clusteringThreshold
     * @param shellDepth
     * @param shellRadius
     */
    public Caver3Params(int startFrame, int endFrame, int tunnelCount, double maxDistance,
            double desiredRadius, double minProbeRadius, double clusteringThreshold, double shellDepth, double shellRadius) {
        this.startFrame = startFrame;
        this.endFrame = endFrame;
        this.maxDistance = maxDistance;
        this.desiredRadius = desiredRadius;
        this.minProbeRadius = minProbeRadius;
        this.clusteringThreshold = clusteringThreshold;
        this.shellDepth = shellDepth;
        this.shellRadius = shellRadius;
    }

    public double getTunnelSamplingStep() {
        return tunnelSamplingStep;
    }

    public void setTunnelSamplingStep(double tunnelSamplingStep) {
        double oldValue = this.tunnelSamplingStep;
        this.tunnelSamplingStep = tunnelSamplingStep;
        pcs.firePropertyChange(Property.tunnelSamplingStep, oldValue, tunnelSamplingStep);
    }
    
    public Site getSite() {
        return site;
    }

    public void setSite(Site site) {
        this.site = site;
        if (site != null) {
            // atoms need to be backed up, otherwise overwritten by setStartingResidues
            Set<String> residues = site.getResiduesSequenceIdefs();
            Set<Integer> atoms = site.getAtomsSerialNumbers();
            setStartingResidues(residues);
            setStartingAtoms(atoms);
        }
    }

    public Set<String> getStartingResidues() {
        return startingResidues;
    }

    public void setStartingResidues(Set<String> startingResidues) {
        Set<String> oldValue = this.startingResidues;
        this.startingResidues = new TreeSet<>(startingResidues);
        pcs.firePropertyChange(Property.startingResidues, oldValue, this.startingResidues);
    }

    public Set<Integer> getStartingAtoms() {
        return startingAtoms;
    }

    public void setStartingAtoms(Set<Integer> startingAtoms) {
        Set<Integer> oldValue = this.startingAtoms;
        this.startingAtoms = new TreeSet<>(startingAtoms);
        pcs.firePropertyChange(Property.startingAtoms, oldValue, this.startingAtoms);
    }

    public Set<String> getIncludedResidueTypes() {
        return includedResidueTypes;
    }
    
    public void setIncludedResidueTypes(Set<String> residueTypes) {
        // clear excluded
        setExcludedResidueTypesImpl(Collections.emptySet());
        setExcludedResiduesImpl(Collections.emptySet());
        // set included
        setIncludedResidueTypesImpl(new TreeSet<>(residueTypes));
    }
    
    private void setIncludedResidueTypesImpl(Set<String> residueTypes) {
        Set<String> oldValue = includedResidueTypes;
        includedResidueTypes = residueTypes;
        pcs.firePropertyChange(Property.includedResidueTypes, oldValue, includedResidueTypes);
    }

//    public void setIncludedResiduesExact(Set<String> residues) {
//        this.includedResiduesExact = residues;
//    }
//
//    public Set<String> getIncludedResidues() {
//        return this.includedResiduesExact;
//    }
    
    public Set<String> getExcludedResidueTypes() {
        return excludedResidueTypes;
    }
    
    public void setExcludedResidueTypes(Set<String> residueTypes) {
        // clear included
        setIncludedResidueTypesImpl(Collections.emptySet());
        // set excluded
        setExcludedResidueTypesImpl(new TreeSet<>(residueTypes));
    }
    
    private void setExcludedResidueTypesImpl(Set<String> residueTypes) {
        Set<String> oldValue = excludedResidueTypes;
        excludedResidueTypes = residueTypes;
        pcs.firePropertyChange(Property.excludedResidueTypes, oldValue, excludedResidueTypes);
    }

    public Set<String> getExcludedResidues() {
        return excludedResidues;
    }
    
    public void setExcludedResidues(Set<String> residueIdefs) {
        // clear included
        setIncludedResidueTypesImpl(Collections.emptySet());
        // set excluded
        setExcludedResiduesImpl(new TreeSet<>(residueIdefs));
    }
    
    private void setExcludedResiduesImpl(Set<String> residueIdefs) {
        Set<String> oldValue = excludedResidues;
        excludedResidues = residueIdefs;
        pcs.firePropertyChange(Property.excludedResidues, oldValue, excludedResidues);
    }

    public Set<Integer> getExcludedAtoms() {
        return excludedAtoms;
    }
    
    public void setExcludedAtoms(Set<Integer> atomIdefs) {
        Set<Integer> oldValue = excludedAtoms;
        excludedAtoms = new TreeSet<>(atomIdefs);
        pcs.firePropertyChange(Property.excludedAtoms, oldValue, excludedAtoms);
    }

    public boolean getReloadResults() {
        return reloadTunnels;
    }
    
    public void setReloadResults(boolean reload) {
        reloadTunnels = reload;
    }

    public File getLastComputationDir() {
        return lastComputationDir;
    }

    public void setLastComputationDir(File lastComputationDir) {
        this.lastComputationDir = lastComputationDir;
    }

    public int getSparsity() {
        return sparsity;
    }

    public void setSparsity(int sparsity) {
        int oldValue = this.sparsity;
        this.sparsity = sparsity;
        pcs.firePropertyChange(Property.sparsity, oldValue, sparsity);
    }

    public int getApproximationNumber() {
        return approximationNumber;
    }

    public void setApproximationNumber(int approximationNumber) {
        int oldValue = this.approximationNumber;
        this.approximationNumber = approximationNumber;
        pcs.firePropertyChange(Property.approximationNumber, oldValue, approximationNumber);
    }

    public int getStartFrame() {
        return startFrame;
    }

    public void setStartFrame(int startFrame) {
        int oldValue = this.startFrame;
        this.startFrame = startFrame;
        pcs.firePropertyChange(Property.startFrame, oldValue, startFrame);
    }
    
    public int getEndFrame() {
        return endFrame;
    }

    public void setEndFrame(int endFrame) {
        int oldValue = this.endFrame;
        this.endFrame = endFrame;
        pcs.firePropertyChange(Property.endFrame, oldValue, endFrame);
    }

    public int getTunnelCount() {
        return tunnelCount;
    }

    public void setTunnelCount(int tunnelCount) {
        int oldValue = this.tunnelCount;
        this.tunnelCount = tunnelCount;
        pcs.firePropertyChange(Property.tunnelCount, oldValue, tunnelCount);
    }
    
    public double getMaxDistance() {
        return maxDistance;
    }

    public void setMaxDistance(double maxDistance) {
        double oldValue = this.maxDistance;
        this.maxDistance = maxDistance;
        pcs.firePropertyChange(Property.maxDistance, oldValue, maxDistance);
    }
    
    public double getDesiredRadius() {
        return desiredRadius;
    }

    public void setDesiredRadius(double desiredRadius) {
        double oldValue = this.desiredRadius;
        this.desiredRadius = desiredRadius;
        pcs.firePropertyChange(Property.desiredRadius, oldValue, desiredRadius);
    }
    
    public double getMinProbeRadius() {
        return minProbeRadius;
    }

    public void setMinProbeRadius(double minProbeRadius) {
        double oldValue = this.minProbeRadius;
        this.minProbeRadius = minProbeRadius;
        pcs.firePropertyChange(Property.minProbeRadius, oldValue, minProbeRadius);
    }
    
    public double getClusteringThreshold() {
        return clusteringThreshold;
    }
    
    public void setClusteringThreshold(double clusteringThreshold) {
        double oldValue = this.clusteringThreshold;
        this.clusteringThreshold = clusteringThreshold;
        pcs.firePropertyChange(Property.clusteringThreshold, oldValue, clusteringThreshold);
    }

    public double getShellDepth() {
        return shellDepth;
    }

    public void setShellDepth(double shellDepth) {
        double oldValue = this.shellDepth;
        this.shellDepth = shellDepth;
        pcs.firePropertyChange(Property.shellDepth, oldValue, shellDepth);
    }
    
    public double getShellRadius() {
        return shellRadius;
    }

    public void setShellRadius(double shellRadius) {
        double oldValue = this.shellRadius;
        this.shellRadius = shellRadius;
        pcs.firePropertyChange(Property.shellRadius, oldValue, shellRadius);
    }

    public File getPreferredTargetDir() {
        return preferredTargetDir;
    }
    
    public void setPreferredTargetDir(File targetDir) {
        File oldValue = preferredTargetDir;
        preferredTargetDir = targetDir;
        pcs.firePropertyChange(Property.preferredTargetDir, oldValue, preferredTargetDir);
    }

    public boolean getSaveVisualization() {
        return saveVisualization;
    }
    
    public void setSaveVisualization(boolean saveVisualization) {
        boolean oldValue = this.saveVisualization;
        this.saveVisualization = saveVisualization;
        pcs.firePropertyChange(Property.saveVisualization, oldValue, saveVisualization);
    }
    
    public boolean getDisplayAllTunnels() {
        return allTunnels;
    }

    public void setDisplayAllTunnels(boolean enable) {
        allTunnels = enable;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        
        sb.append("Start frame:            ").append(startFrame);
        sb.append("\nEnd frame:            ").append(endFrame);
        sb.append("\nTunnel count:         ").append(tunnelCount);
        sb.append("\nDisplay all tunnels:  ").append(allTunnels);
        sb.append("\nMax distance:         ").append(maxDistance);
        sb.append("\nDesired radius:       ").append(desiredRadius);
        sb.append("\nMin. probe radius:    ").append(minProbeRadius);
        sb.append("\nClustering threshold: ").append(clusteringThreshold);
        sb.append("\nShell depth:          ").append(shellDepth);
        sb.append("\nShell radius:         ").append(shellRadius);
        if (preferredTargetDir != null) {
            sb.append("\nTarget dir:           ").append(preferredTargetDir.getAbsoluteFile());
        }

        return sb.toString();
    }
    
    public void addPropertyChangeListener(PropertyChangeListener listener) {
        pcs.addPropertyChangeListener(listener);
    }

    public void removePropertyChangeListener(PropertyChangeListener listener) {
        pcs.removePropertyChangeListener(listener);
    }
    
    public void addPropertyChangeListener(String propertyName, PropertyChangeListener listener) {
        pcs.addPropertyChangeListener(propertyName, listener);
    }
    
    public void addPropertyChangeListener(Enum<?> property, PropertyChangeListener listener) {
        pcs.addPropertyChangeListener(property.name(), listener);
    }

    public void removePropertyChangeListener(String propertyName, PropertyChangeListener listener) {
        pcs.removePropertyChangeListener(propertyName, listener);
    }
    
    public void removePropertyChangeListener(Enum<?> property, PropertyChangeListener listener) {
        pcs.removePropertyChangeListener(property.name(), listener);
    }
    
}
