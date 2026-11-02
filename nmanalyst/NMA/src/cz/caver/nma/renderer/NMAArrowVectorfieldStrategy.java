package cz.caver.nma.renderer;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.nma.model.NetworkNodes;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.caver.renderer.util.GLUtils;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.TransformerUtils;
import org.openide.util.Lookup;

/**
 * Strategy for rendering spheres.
 */
public class NMAArrowVectorfieldStrategy extends StructureRenderingStrategy {

    // current mode
    protected NMA mode;

    // fixed amplitude (linked with ModeTraj amplitude?)
    protected int amplitude;

    int arrowSegments = 10;

    /**
     * Controls the diameter of the arrow head cones (1.0 = original, lower =
     * thinner).
     */
    private float arrowHeadDiameterScale = 0.45f;

    private static final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

    public NMAArrowVectorfieldStrategy() {
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new ArrowBuffer(arrowSegments);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/unlit.vert",
                "/resources/shaders/unlit.frag");
        pg.addParameter("CUSTOM_MVP", "");

        return pg.getProgram(gl);
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        setMode();
        if (mode != null) {
            generateGeomBuffers(gl);

            atomRadiusScale = 1.0f;// TODO FIX

            //gl.glDisable(GL.GL_CULL_FACE);
            prepareRendering(gl);

            Camera camera = Lookup.getDefault().lookup(DisplayManager.class).getCamera(DisplayType.DEFAULT);
            Matrix4f view = new Matrix4f(camera.getMatrix());
            Matrix4f structMatrix = new Matrix4f(renderableStructure.getTransformation());
            view.transpose();
            structMatrix.transpose();
            float[] mvpData = new float[16];

            PMVMatrix mvp = new PMVMatrix();
            mvp.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
            mvp.glMultMatrixf(GLUtils.asArray(camera.getProjectionMatrix2()), 0);
            mvp.glMatrixMode(GLMatrixFunc.GL_MODELVIEW);
            mvp.glMultMatrixf(GLUtils.asArray(view), 0);
            mvp.glMultMatrixf(GLUtils.asArray(structMatrix), 0);

            List<Vector3f> positions = getCurrentAtomPositions();
            // Selecting all atoms position atom map
            final List<Atom> atoms;
            if (nmaController.getIsStructAlternateMap().get(structure) != null && nmaController.getIsStructAlternateMap().get(structure)) {
                atoms = structure.getAllAtoms();
            } else {
                atoms = structure.getAtoms();
            }
            Map<Atom, Vector3f> posAtomMap = zipToMap(atoms, positions);
            Map<Atom, Vector3f> modePositions = getCurrentModeVector();

            Vector3f cross = new Vector3f();
            Vector3f direction = new Vector3f();
            Vector3f arrow = new Vector3f(1, 0, 0);
            int i = 0;
            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
            for (Atom atom : getFilteredAtoms()) {

                if (nmaResult.isPresent() && drawsArrow(atom, nmaResult.get())) {
                    Vector3f atomPosition = posAtomMap.get(atom);
                    Vector3f modePosition = modePositions.get(atom);

                    direction.set(modePosition);
                    direction.normalize();
                    cross.cross(arrow, direction);
                    cross.normalize();

                    float scale = modePosition.length() * -100.0f;

                    mvp.glPushMatrix();
                    mvp.glTranslatef(atomPosition.x, atomPosition.y, atomPosition.z);
                    float angle = direction.angle(arrow);
                    mvp.glRotatef((float) (angle * 180 / Math.PI), cross.x, cross.y, cross.z);
                    mvp.glScalef(scale, scale * arrowHeadDiameterScale, scale * arrowHeadDiameterScale);

                    mvp.multPMvMatrixf(mvpData, 0);
                    mvp.glPopMatrix();

                    GLSLProgram program = GLSLUsableProgram.getCurrent();
                    program.setUniformMatrix4("mvpMatrix", mvpData);

                    // arrow tails
                    gl.glDrawArrays(GL.GL_LINES, 0, 2);

                    // arrow heads
                    gl.glDrawArrays(GL.GL_TRIANGLE_FAN, 1, arrowSegments + 3);
                    gl.glDrawArrays(GL.GL_TRIANGLE_FAN, arrowSegments + 5, arrowSegments + 3);
                }
            }
        }
    }

    /**
     * Whether the atom gets an arrow: the CA of a node of the chains the result was computed for.
     *
     * @param atom the atom
     * @param nmaResult the structure's latest completed result
     * @return true when the atom is a node CA of the result's chains
     */
    static boolean drawsArrow(Atom atom, NMAResult nmaResult) {
        return NetworkNodes.isNodeCa(atom, nmaResult.getNMAs().getComputedForChainList());
    }

    public <K, V> Map<K, V> zipToMap(List<K> keys, List<V> values) {
        Iterator<K> keyIter = keys.iterator();
        Iterator<V> valIter = values.iterator();
        ArrayList<Integer> statistics
                = new ArrayList<>(CollectionUtils.collect(keys, TransformerUtils.invokerTransformer("getSerialNumber")));

        if (keys.size() != values.size()) {
            return IntStream.range(0, keys.size())
                    //.filter(predicate -> !nmaController.getListMissingMap()
                    //.get(this.structure).contains(predicate))
                    .boxed()
                    .collect(Collectors.toMap(_i -> keyIter.next(), _i -> valIter.next(), (x, y) -> y, LinkedHashMap::new));
        } else {
            return IntStream.range(0, keys.size())
                    .boxed()
                    .collect(Collectors.toMap(_i -> keyIter.next(), _i -> valIter.next(), (x, y) -> y, LinkedHashMap::new));
        }
    }

    // get current mode
    protected Map<Atom, Vector3f> getCurrentModeVector() {
        //setMode();
        return mode.getModeAtomMap();
    }

    public void setMode() {
        NMAController nmaCont = Lookup.getDefault().lookup(NMAController.class);
        mode = nmaCont.getActiveModeByStruct(structure);
        if (mode == null) {
            if (nmaCont.getActiveCombinationByStruct(structure) != null
                    && !nmaCont.getActiveCombinationByStruct(structure).getNmaSet().isEmpty()) {
                mode = nmaCont.getActiveCombinationByStruct(structure).getNmaSet().iterator().next();
            }
        }
    }

    public NMAs getNMAsFromMode() {
        NMAController nmaCont = Lookup.getDefault().lookup(NMAController.class);
        Optional<NMAResult> nmaResult = nmaCont.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent() && nmaResult.get().getNMAs().getNMAList().contains(mode)) {
            return nmaResult.get().getNMAs();
        } else {
            return null;
        }
    }

    public float getArrowHeadDiameterScale() {
        return arrowHeadDiameterScale;
    }

    /**
     * Sets the arrow head diameter scale.
     *
     * @param scale value between 0.1 and 1.0 (1.0 = original size)
     */
    public void setArrowHeadDiameterScale(float scale) {
        this.arrowHeadDiameterScale = Math.max(0.1f, Math.min(1.0f, scale));
    }

}
