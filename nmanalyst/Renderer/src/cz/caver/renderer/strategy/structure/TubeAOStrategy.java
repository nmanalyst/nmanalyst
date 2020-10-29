package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.utilities.ValencesHelper;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.batch.StickAOBatch;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.TubeBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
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
 * Strategy for rendering tubes with ambient occlusion (used for AO Balls and
 * Sticks strategy).
 */
public class TubeAOStrategy extends DynamicLODStructureRenderingStrategy {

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
     * Object of tube batch for rendering.
     */
    private StickAOBatch[] tubeBatches;
    /**
     * Frustum for tubes culling.
     */
    //Frustum frustum;
    /**
     * Vector of tube direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    private int tubesPerBatch;
    private DisplayManager displayManager;
    private SettingsController settingsController;

    /**
     * Strategy for rendering tubes of given division steps.
     *
     * @param lodLevels
     * @param lodDistTresholds
     * @param lodDistTresholdsHQ
     * @param tubesPerBatch
     * 
     * @deprecated Is not used anymore and will be removed.
     */
    @Deprecated
    public TubeAOStrategy(int lodLevels, int[] lodDistTresholds, int[] lodDistTresholdsHQ, int tubesPerBatch) {
        super(lodLevels, lodDistTresholds, lodDistTresholdsHQ);
        
        this.tubesPerBatch = tubesPerBatch;
        this.batchSize = this.defaultBatchSize = 2 * tubesPerBatch;
        aoTextures = new HashMap<>();
        externalAoTextures = false;
        tubeBatches = null;
        
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Strategy for rendering tubes of given division steps.
     *
     * @param lodLevels
     * @param lodDistTresholds
     * @param lodDistTresholdsHQ
     * @param tubesPerBatch
     * @param aoTextures External AO map - for using from other strategies.
     */
    public TubeAOStrategy(int lodLevels, int[] lodDistTresholds, int[] lodDistTresholdsHQ, int tubesPerBatch, Map<Structure, AOTexture> aoTextures) {
        super(lodLevels, lodDistTresholds, lodDistTresholdsHQ);
        
        this.tubesPerBatch = tubesPerBatch;
        this.batchSize = this.defaultBatchSize = 2 * tubesPerBatch;
        this.aoTextures = aoTextures;
        externalAoTextures = true;
        atomRadiusScale = .3f;
        tubeBatches = null;
        
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        settingsController = Lookup.getDefault().lookup(SettingsController.class);

        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Attaches the proper shaders for tube rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        // ========================================================
        if (tubeBatches == null) {
            IntBuffer buff = IntBuffer.allocate(1);
            gl.glGetIntegerv(GL2GL3.GL_MAX_VERTEX_UNIFORM_VECTORS, buff);
            batchSize = Math.max(this.defaultBatchSize, buff.get(0) / 4 - 20); // in shaders, there are 4 arrays + several vec3 variables
            tubesPerBatch = batchSize / 2;
            tubeBatches = new StickAOBatch[tubesPerBatch];
        }
        // ========================================================

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/AOtube.vert",
                "/resources/shaders/ao/AOtube.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        pg.addParameter("bondWidth", String.valueOf(BOND_WIDTH));
        pg.addParameter("scaleS", "1.0");
        pg.addParameter("offsetS", "0.0");
        
        return pg.getProgram(gl);
    }

    @Override
    protected GeomBuffer createGeomBuffer(int level) {
        return new TubeBuffer(level, tubesPerBatch);
    }
    
    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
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
        
        SettingsController sc = Lookup.getDefault().lookup(SettingsController.class);
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        boolean interpolate = sc.isInterpolatedBondsVisualizationEnabled();
        
        GLSLProgram program = getProgram();
        program.setUniform("toon", toon);
        program.setUniform("interpolationEnabled", interpolate);
        program.setUniform("aoTexture", 0);

        for (int i = 0; i < lodLevels; i++) {
            tubeBatches[i] = new StickAOBatch(batchSize, getGeomBuffer(i).getFacetsCount() / tubesPerBatch);
            tubeBatches[i].setCurrentAOTexture(aoTexture);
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

                // TODO should be unnecessary
                if (pi == null || pj == null) {
                    continue;
                }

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
                boolean valences = false;
                if (RenderingOptionsPanelController.getShowValences()) {
                    valences = ValencesHelper.isAdditionalValencePresent(b);
                }

                if (!valences && (!settingsController.isMultipleBondsVisualizationEnabled() || b.getArity() <= 1)) {
                    if (tubeBatches[level].isAlmostFull() || tubeBatches[level].isFull()) {
                        renderBatch(gl, level);
                    }
                    tubeBatches[level].add(pi, ci, pj, cj, index);
                } else {
                    Vector3f shift = new Vector3f(pj);
                    shift.sub(pi);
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
                    tubeBatches[level].addDoubleBond(gl, pi, ci, pj, cj, index, shift, .7f);
                }
                index++;
            }
        }
        
        /*
         * Render last batch - if there is something to render
         */
        for (int i = 0; i < lodLevels; i++) {
            if (!tubeBatches[i].isEmpty()) {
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
        tubeBatches[level].renderBatch(gl);
        tubeBatches[level].clearBatch();
    }
    
    /**
     * Invalidate AO builder too.
     */
    @Override
    public void invalidate() {
        super.invalidate();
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
    
}
