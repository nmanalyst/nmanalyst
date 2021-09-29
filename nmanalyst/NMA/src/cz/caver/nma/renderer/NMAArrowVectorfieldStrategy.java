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
import cz.caver.nma.model.NMAs;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.caver.renderer.util.GLUtils;
import java.util.List;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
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

        generateGeomBuffers(gl);

        atomRadiusScale = 1.0f;// TODO FIX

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
        List<Vector3f> modePositions = getCurrentModeVector();

        Vector3f cross = new Vector3f();
        Vector3f direction = new Vector3f();
        Vector3f arrow = new Vector3f(1, 0, 0);
        int i = 0;
        for (Atom atom : getFilteredAtoms()) {

            if (atom.isAlphaCarbon() && atom.getResidue().isAminoAcid()) {
                Vector3f atomPosition = positions.get(atom.getId());
                Vector3f modePosition = modePositions.get(atom.getResidue().getId());

                direction.set(modePosition);
                direction.normalize();
                cross.cross(arrow, direction);
                cross.normalize();

                float scale = modePosition.length() * -100.0f;

                mvp.glPushMatrix();
                mvp.glTranslatef(atomPosition.x, atomPosition.y, atomPosition.z);
                float angle = direction.angle(arrow);
                mvp.glRotatef((float) (angle * 180 / Math.PI), cross.x, cross.y, cross.z);
                mvp.glScalef(scale, scale, scale);

                mvp.multPMvMatrixf(mvpData, 0);
                mvp.glPopMatrix();

                GLSLProgram program = GLSLUsableProgram.getCurrent();
                program.setUniformMatrix4("mvpMatrix", mvpData);

                // arrow tails
                gl.glDrawArrays(GL.GL_LINES, 0, 2);

                // arrow heads
                gl.glDrawArrays(GL.GL_TRIANGLE_FAN, 1, arrowSegments + 3);
            }
        }
    }

    // get current mode
    protected List<Vector3f> getCurrentModeVector() {
        setMode();
        return mode.getModeArrayList();
    }

    public void setMode() {
        NMAController nmaCont = Lookup.getDefault().lookup(NMAController.class);
        mode = nmaCont.getActiveModeByStruct(structure);
        if (mode == null) {
            if (nmaCont.getActiveCombinationByStruct(structure) != null
                    && !nmaCont.getActiveCombinationByStruct(structure).getNmalist().isEmpty()) {
                mode = nmaCont.getActiveCombinationByStruct(structure).getNmalist().iterator().next();
            }
        }
    }

    public NMAs getNMAsFromMode() {
        NMAController nmaCont = Lookup.getDefault().lookup(NMAController.class);
        NMAs nmas = nmaCont.getFirstActiveNMAResultByStruct(structure).getNMAs();
        if (nmas.getNMAList().contains(mode)) {
            return nmas;
        } else {
            return null;
        }
    }

}
