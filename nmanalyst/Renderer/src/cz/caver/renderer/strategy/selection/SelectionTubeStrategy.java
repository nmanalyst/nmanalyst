package cz.caver.renderer.strategy.selection;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.utilities.ValencesHelper;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.StickBatch;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.TubeBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.RenderState;
import java.util.List;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering tubes within the selection (used for Balls and Sticks
 * selection strategy).
 */
public class SelectionTubeStrategy extends DynamicLODSelectionRenderingStrategy {

    public static final float BOND_WIDTH = 0.2f;
    
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Object of tube batch for rendering.
     */
    private StickBatch[] tubeBatches;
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
     */
    public SelectionTubeStrategy(int lodLevels, int[] lodDistTresholds, int[] lodDistTresholdsHQ, int tubesPerBatch) {
        super(lodLevels, lodDistTresholds, lodDistTresholdsHQ);
        
        this.tubesPerBatch = tubesPerBatch;
        this.batchSize = 2 * tubesPerBatch;
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        tubeBatches = new StickBatch[tubesPerBatch];
        
        registerColorable(SelectionColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.SELECTION);
    }
    
    /**
     * Attaches the proper shaders for tube rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/stick.vert",
                "/resources/shaders/stick.frag");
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
        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, false);

        prepareRendering(gl);

        for (int i = 0; i < lodLevels; i++) {
            tubeBatches[i] = new StickBatch(batchSize, getGeomBuffer(i).getFacetsCount() / tubesPerBatch);
        }

        //frustum = new Frustum();
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f cr = new Matrix4f(renderableStructureSelection.getRenderableStructure().getRotation());
        cr.mul(camera.getRotationMatrix());
        Matrix4f icr = new Matrix4f(cr);
        icr.transpose();

        int globalSelectionId = structureSelection.getGlobalSelection().getId();
        List<Vector3f> positions = getCurrentAtomPositions();
        
        for (Bond bond : getFilteredBonds()) {
            Atom ai = bond.getFirstAtom();
            Atom aj = bond.getSecondAtom();
            Vector3f pi = positions.get(ai.getId());
            Vector3f pj = positions.get(aj.getId());
            Color ci = getAtomColor(bond.getFirstAtom());
            Color cj = getAtomColor(bond.getSecondAtom());

            // TODO should be unnecessary
            if (pi == null || pj == null) {
                continue;
            }

            Vector3f center = new Vector3f(pi);
            center.add(pj);
            center.scale(0.5f);
            int level = getLODofPoint(center);
            //Vector3f atomAPos = atomA.getPosition(0);
            //Vector3f atomBPos = atomB.getPosition(0);

            /**
             * Frustum culling according to the stick length.
             */
            //direction.x = atomBPos.x - atomAPos.x;
            //direction.y = atomBPos.y - atomAPos.y;
            //direction.z = atomBPos.z - atomAPos.z;
            /*float dirL = direction.length();
             if (!frustum.IsIntersect(atomAPos.x + direction.x * 0.5f, atomAPos.y + direction.y * 0.5f, atomAPos.z + direction.z * 0.5f, dirL)) {
             continue;
             }*/
            try {
                boolean valences = false;
                if(RenderingOptionsPanelController.getShowValences()) {
                    valences = ValencesHelper.isAdditionalValencePresent(bond);
                }

                if (!valences && (!settingsController.isMultipleBondsVisualizationEnabled() || bond.getArity() <= 1)) {
                    if (tubeBatches[level].isAlmostFull() || tubeBatches[level].isFull()) {
                        renderBatch(gl, level);
                    }
                    tubeBatches[level].add(globalSelectionId, pi, ci, pj, cj, colorProfile);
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
                    tubeBatches[level].addDoubleBond(gl, globalSelectionId, pi, ci, pj, cj, colorProfile, shift, .7f);
                }
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed:" + ex.getMessage());
            }
        }

        /*
         * Render last batch - if there is something to render.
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
    
}
