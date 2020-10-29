package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.CustomAtomColorController;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.batch.SphereAOBatch;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.util.AOBuilder;
import cz.caver.renderer.util.AOTexture;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.filter.StructureFilterListener;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.util.StructureColorCache;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering spheres with ambient occlusion.
 */
public class SphereAOStrategy extends DynamicLODStructureRenderingStrategy implements
        StructureModificationListener, StructureFilterListener {

    /**
     * Constants that are used to cut off the fog when the camera is inside a
     * structure.
     */
    private static final float RADIUS_SCALE_INSIDE = 0.65f;
    private static final float RADIUS_SCALE_CUTOFF = 0.5f;
    
    private DisplayManager displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    private StructureColorCache colorsManager = Lookup.getDefault().lookup(StructureColorCache.class);
    
    /**
     * Map of textures needed for ambient occlusion rendering.
     */
    private Map<Structure, AOTexture> aoTextures;
    /**
     * If true, the strategy has an external ambientTextureMap.
     */
    private boolean externalAoTextures;
    /**
     * Batch of spheres for rendering.
     */
    private SphereAOBatch[] sphereAOBatches;
    /**
     * Size of one batch.
     */
    private int batchSize;
    private int defaultBatchSize;
    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    private boolean isBallsAndSticks;
    /**
     * Custom colors.
     */
    private CustomAtomColorController customAtomColorController = Lookup.getDefault().lookup(CustomAtomColorController.class);
    /**
     * Fallback strategy for structure dynamics.
     */
    private StructureRenderingStrategy fallbackStrategy;
    /**
     * Camera frustum for culling.
     */
    //private Frustum frustum;
    
    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param lodLevels number of levels of detail (1 = dynamic LOD disabled)
     * @param lodDistTresholds distance thresholds to determine, when to switch
     * on lower level of detail. Size of this array must equal {@code lodLevels - 1}.
     * @param lodDistTresholdsHQ
     * @param batchSize Size of one batch.
     * @param isBallsAndSticks
     */
    public SphereAOStrategy(int lodLevels, int[] lodDistTresholds, int[] lodDistTresholdsHQ, int batchSize, boolean isBallsAndSticks) {
        super(lodLevels, lodDistTresholds, lodDistTresholdsHQ);
        
        this.batchSize = this.defaultBatchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        aoTextures = new HashMap<>();
        externalAoTextures = false;
        atomRadiusScale = isBallsAndSticks ? 1f / 3f : 1f;
        highlightingRequirement = HighlightingRequirement.ENABLE;
        sphereAOBatches = null;
        
        fallbackStrategy = new SphereStrategy(3, batchSize, isBallsAndSticks);
        
        filterManager.addFilterListener(this);
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureModificationListener(this);
        
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param lodLevels Number of levels of detail. (1 = dynamic LOD disabled)
     * @param lodDistTresholds Distance thresholds to determine, when to switch
     * on lower level of detail. Size of this array must equal lodLevels-1.
     * @param lodDistTresholdsHQ
     * @param batchSize
     * @param isBallsAndSticks
     * @param aoTextures External AO textures - for using from other strategies.
     */
    public SphereAOStrategy(int lodLevels, int[] lodDistTresholds, int[] lodDistTresholdsHQ, int batchSize, boolean isBallsAndSticks, Map<Structure, AOTexture> aoTextures) {
        super(lodLevels, lodDistTresholds, lodDistTresholdsHQ);
        
        this.batchSize = this.defaultBatchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        this.aoTextures = aoTextures;
        externalAoTextures = true;
        sphereAOBatches = null;
        
        fallbackStrategy = new SphereStrategy(3, batchSize, isBallsAndSticks);
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureModificationListener(this);
        
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        // TODO: need to be properly tested on different systems!!!
        // ========================================================
        if (sphereAOBatches == null) {
            IntBuffer buff = IntBuffer.allocate(1);
            gl.glGetIntegerv(GL2GL3.GL_MAX_VERTEX_UNIFORM_VECTORS, buff);
            batchSize = Math.max(this.defaultBatchSize, buff.get(0) / 4 - 20); // in shaders, there are 4 arrays + several vec3 variables
            sphereAOBatches = new SphereAOBatch[lodLevels];
        }
        // ========================================================

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/ao/AOsphere.vert",
                "/resources/shaders/ao/AOsphere.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        //return pg.getDebugProgram(gl, "AOsphere");
        return pg.getProgram(gl);
    }
    
    @Override
    protected GeomBuffer createGeomBuffer(int level) {
        return new SphereBuffer(level, batchSize);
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
                fallbackStrategy = rm.getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_VDW);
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
            aoTexture = aoBuilder.createAOTexture(gl, renderableStructure);
            aoTextures.put(structure, aoTexture);
            // debug
            //RenderingUtils.debugSaveTexture(gl, "c:/users/adam/desktop/aoTexture.png", aoTexture.getSphereTexture());
        }
        
        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, true);
        rs.getCullFace().setMode(gl, GL.GL_BACK);

        prepareRendering(gl);
        
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Vector3f center = new Vector3f(renderableStructure.getTranslation()); // (relativna) poloha molekuly
        center.sub(renderableStructure.getSceneCenter());
        center.sub(camera.getInvZPos()); // vektor kamera->molekula
        float dist = center.length(); // vzdialenost od kamery
        float r = renderableStructure.getBoundingBox().getRadius(); // polomer bounding sphere
        
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        float aoWeight = RenderingOptionsPanelController.getAOWeight();
        // limit AO weight by proximity to structure's center
        if (dist < RADIUS_SCALE_INSIDE * r) {
            float t = MathUtilities.smoothstep(RADIUS_SCALE_CUTOFF * r, RADIUS_SCALE_INSIDE * r, dist);
            aoWeight = Math.min(0.5f + 0.5f * t, aoWeight);
        }
        
        GLSLProgram program = getProgram();
        program.setUniform("toon", toon);
        program.setUniform("aoWeight", aoWeight);
        program.setUniform("aoTexture", 0);

        for (int i = 0; i < lodLevels; i++) {
            sphereAOBatches[i] = new SphereAOBatch(batchSize, getGeomBuffer(i).getFacetsCount() / batchSize, isBallsAndSticks);
            sphereAOBatches[i].setCurrentAOTexture(aoTexture);
        }

        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL.GL_TEXTURE_2D, aoTexture.getSphereTexture());

        //frustum = new Frustum();

        // get atom positions
        List<Vector3f> atomPositions = getCurrentAtomPositions();
        
        int counter = 0;
        float vdwScaleFactor = RenderingOptionsPanelController.getVdwScaleFactor();
        for (Atom atom : getFilteredAtoms()) {
            /*
             * Frustum culling according to the atom radius.
             */
            /*
             * float radius =
             * elTypes.getElementType(atom.getElement()).getVDWRadius(); if
             * (!frustum.IsIntersect(atomPos.x, atomPos.y, atomPos.z, radius)) {
             * continue;
             }
             */
            Vector3f position = atomPositions.get(atom.getId()); // positions.get(counter);
            
            if (position == null)
                continue;
            
            int level = getLODofPoint(position);
            if (sphereAOBatches[level].isFull()) {
                renderBatch(gl, level);
            }
            
            float radius = Chemistry.getElementVDWRadius(atom) * vdwScaleFactor;

            // TODO custom colors
            if (customAtomColorController != null && customAtomColorController.useCustomAtomColors()) {
                Color color = new Color(customAtomColorController.getColor(atom));
                sphereAOBatches[level].add(position, counter++, radius, color);
            } else {
                sphereAOBatches[level].add(position, counter++, radius, getAtomColor(atom));
            }
        }

        // render last batch - if there is something to render.
        for (int i = 0; i < lodLevels; i++) {
            if (!sphereAOBatches[i].isEmpty()) {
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
        sphereAOBatches[level].renderBatch(gl);
        sphereAOBatches[level].clearBatch();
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
