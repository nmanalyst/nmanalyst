package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.batch.StickAOBatch;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.StickBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.filter.StructureFilterListener;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.util.AOBuilder;
import cz.caver.renderer.util.AOTexture;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering sticks with ambient occlusion (it's not correct - it
 * uses stick AO textures).
 */
public class StickAOStrategy extends DynamicLODStructureRenderingStrategy implements
        StructureModificationListener, StructureFilterListener {

    public static final float BOND_WIDTH = 0.2f;
    /**
     * Map of textures needed for ambient occlusion rendering.
     */
    private Map<Structure, AOTexture> aoTextures;
    /**
     * If true, the strategy has an external ambientTextureMap.
     */
    private boolean externalAoTextures;
    /**
     * Size of one batch.
     */
    private int batchSize;
    private int defaultBatchSize;
    /**
     * Length of the stick.
     */
    private float length;
    /**
     * Object of stick batch for rendering.
     */
    private StickAOBatch[] stickBatches;
    /**
     * Frustum for sticks culling.
     */
    //Frustum frustum;
    /**
     * Vector of stick direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    private int sticksPerBatch;
    private DisplayManager displayManager;
    private SettingsController settingsController;
    /**
     * Fallback strategy for structure dynamics.
     */
    private StructureRenderingStrategy fallbackStrategy;

    /**
     * Strategy for rendering sticks of given division steps.
     *
     * @param lodLevels
     * @param lodDistTresholds
     * @param lodDistTresholdsHQ
     * @param length length of the stick
     * @param sticksPerBatch
     */
    public StickAOStrategy(int lodLevels, int[] lodDistTresholds, int[] lodDistTresholdsHQ, float length, int sticksPerBatch) {
        super(lodLevels, lodDistTresholds, lodDistTresholdsHQ);
        
        this.sticksPerBatch = sticksPerBatch;
        this.batchSize = this.defaultBatchSize = 2 * sticksPerBatch;
        this.length = length;
        aoTextures = new HashMap<>();
        externalAoTextures = false;
        atomRadiusScale = .3f;
        stickBatches = null;
        
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        
        filterManager.addFilterListener(this);
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureModificationListener(this);
        
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Attaches the proper shaders for stick rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        // ========================================================
        if (stickBatches == null) {
            IntBuffer buff = IntBuffer.allocate(1);
            gl.glGetIntegerv(GL2GL3.GL_MAX_VERTEX_UNIFORM_VECTORS, buff);
            batchSize = Math.max(this.defaultBatchSize, buff.get(0) / 6 - 20); // in shaders, there are 4 arrays + several vec3 variables
            batchSize -= (batchSize % 2);
            sticksPerBatch = batchSize / 2;
            stickBatches = new StickAOBatch[sticksPerBatch];
        }
        // ========================================================

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/AOstick.vert",
                "/resources/shaders/ao/AOstick.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        pg.addParameter("bondWidth", String.valueOf(BOND_WIDTH));
        pg.addParameter("scaleS", "0.2");
        pg.addParameter("offsetS", "0.1");
        pg.addParameter("lengthS", String.valueOf(length));
        
        return pg.getDebugProgram(gl, "AOstick");
    }

    @Override
    protected GeomBuffer createGeomBuffer(int level) {
        return new StickBuffer(level, length, sticksPerBatch);
    }
    
    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        // fall back to sphere strategy when rendering structure dynamics
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        if (!rm.isAoInDynamicsEnabled() && renderableStructure.getStructure().isDynamic()) {
            if (fallbackStrategy == null) {
                fallbackStrategy = rm.getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_STICKS);
            }
            fallbackStrategy.setStructure(renderableStructure);
            fallbackStrategy.render(gl);
            return;
        }
        
        AOTexture aoTexture = aoTextures.get(structure);
        if (aoTexture == null) {
            if (externalAoTextures) {
                // don't draw anything
                return;
            }
            AOBuilder aoBuilder = Lookup.getDefault().lookup(AOBuilder.class);
            // greater BOND_WIDTH - compensation for small cylinder radii
            float bondScale = structure.getAtomCount() > 1000 ? 1.7f : 1f;
            aoTexture = aoBuilder.createAOTexture(gl, renderableStructure, false, true, 1f, BOND_WIDTH * bondScale, 20);
            aoTextures.put(structure, aoTexture);
        }

        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, false);
        
        prepareRendering(gl);
        
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        boolean interpEnabled = settingsController.isInterpolatedBondsVisualizationEnabled();
        float aoWeight = RenderingOptionsPanelController.getAOWeight();

        GLSLProgram program = getProgram();
        program.setUniform("toon", toon);
        program.setUniform("interpolationEnabled", interpEnabled);
        program.setUniform("aoWeight", aoWeight);
        program.setUniform("aoTexture", 0);
        
        for (int i = 0; i < lodLevels; i++) {
            stickBatches[i] = new StickAOBatch(batchSize, getGeomBuffer(i).getFacetsCount() / sticksPerBatch);
            stickBatches[i].setCurrentAOTexture(aoTexture);
        }
        
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL.GL_TEXTURE_2D, aoTexture.getCylinderTexture());

        //frustum = new Frustum();
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f cr = new Matrix4f(renderableStructure.getRotation());
        cr.mul(camera.getRotationMatrix());
        Matrix4f icr = new Matrix4f(cr);
        icr.transpose();

        Map<Chain, Set<Bond>> bonds = getFilteredBonds();
        List<Vector3f> positions = structure.getCurrentAtomPositions();
        
        int index = 0;
        for (Set<Bond> ch : bonds.values()) {
            for (Bond b : ch) {
                Atom ai = b.getFirstAtom();
                Atom aj = b.getSecondAtom();
                Vector3f pi = positions.get(ai.getId());
                Vector3f pj = positions.get(aj.getId());
                Color ci = getAtomColor(b.getFirstAtom());
                Color cj = getAtomColor(b.getSecondAtom());
                
                Vector3f center = new Vector3f(pi);
                center.add(pj);
                center.scale(0.5f);
                int level = getLODofPoint(center);
                // frustum culling according to the stick length
                //direction.x = atomBPos.x - atomAPos.x;
                //direction.y = atomBPos.y - atomAPos.y;
                //direction.z = atomBPos.z - atomAPos.z;
//
//                 * float dirL = direction.length(); if
//                 * (!frustum.IsIntersect(atomAPos.x + direction.x * 0.5f,
//                 * atomAPos.y + direction.y * 0.5f, atomAPos.z + direction.z *
//                 * 0.5f, dirL)) { continue;
//                }
                if (!settingsController.isMultipleBondsVisualizationEnabled() || b.getArity() <= 1) {
                    if (stickBatches[level].isAlmostFull() || stickBatches[level].isFull()) {
                        renderBatch(gl, level);
                    }
                    stickBatches[level].add(pi, ci, pj, cj, index);
                } else {
                    Vector3f shift = new Vector3f(b.getSecondAtom().getPosition());
                    shift.sub(b.getFirstAtom().getPosition());
                    icr.transform(shift);
                    shift.z = shift.x;
                    shift.x = -shift.y;
                    shift.y = shift.z;
                    shift.z = 0f;
                    if (shift.x == 0f && shift.y == 0f) {
                        shift.x = 1f;
                    }
                    /*if (shift.x < shift.y) {
                     shift.x = shift.y;
                     shift.y = -shift.z;
                     shift.z = shift.x;
                     shift.x = 0f;
                     } else {
                     shift.y = shift.x;
                     shift.x = -shift.z;
                     shift.z = shift.y;
                     shift.y = 0f;
                     }*/
                    shift.normalize();
                    shift.scale(.15f);
                    cr.transform(shift);
                    // TODO optimize
                    bindBuffer(level);
                    stickBatches[level].addDoubleBond(gl, pi, ci, pj, cj, index, shift, .7f);
                }
                index++;
            }
        }

        // render last batch - if there is something to render
        for (int i = 0; i < lodLevels; i++) {
            if (!stickBatches[i].isEmpty()) {
                renderBatch(gl, i);
            }
        }
        
        gl.glBindVertexArray(0);
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl, int level) {
        bindBuffer(level);
        stickBatches[level].renderBatch(gl);
        stickBatches[level].clearBatch();
    }
    
    @Override
    public void invalidate() {
        super.invalidate();
        // invalidate AO builder too
        AOBuilder aoBuilder = Lookup.getDefault().lookup(AOBuilder.class);
        aoBuilder.invalidateGLResources();
        if (!externalAoTextures) {
            aoTextures.clear();
        }
    }

    /**
     * Requests recomputation of the ambient occlusion texture for given
     * structure.
     *
     * @param structure
     */
    public void requestRecomputation(Structure structure) {
        if (aoTextures.containsKey(structure)) {
            deleteTexture(structure);
            aoTextures.remove(structure);
        }
    }
    
    private void deleteTexture(Structure structure) {
        AOTexture aot = aoTextures.get(structure);
        if (aot != null) {
            aot.deleteGLTextures();
        }
    }

    @Override
    public void removeStructure(RenderableStructure rs) {
        Structure struct = rs.getStructure();
        deleteTexture(struct);
        aoTextures.remove(struct);
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        requestRecomputation(structure);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        requestRecomputation(structure);
    }

    @Override
    public void structureFiltersChanged(Structure structure) {
        requestRecomputation(structure);
    }
    
}
