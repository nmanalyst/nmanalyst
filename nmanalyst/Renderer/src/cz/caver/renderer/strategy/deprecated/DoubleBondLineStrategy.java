package cz.caver.renderer.strategy.deprecated;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.configuration.Configuration;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.utilities.ValencesHelper;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.batch.DoubleBondBatch;
import cz.caver.renderer.buffer.DoubleBondBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import org.openide.util.Lookup;

/**
 *
 * @author Matúš
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class DoubleBondLineStrategy extends StructureRenderingStrategy {

    private int batchSize;
    private DoubleBondBatch batch;
    private Configuration configuration = null;

    public DoubleBondLineStrategy(int batchSize) {
        this.batchSize = batchSize;
        //batch = null; //new DoubleBondBatch(batchSize);
        batch = new DoubleBondBatch(batchSize);
        configuration = Lookup.getDefault().lookup(Configuration.class);

        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new DoubleBondBuffer(batchSize / 2);
        geomBuffer.generateGLBuffers(gl);
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        // TODO: need to be properly tested on different systems!!!
        // ========================================================
//        if (batch == null) {
//            IntBuffer buff = IntBuffer.allocate(1);
//            gl.glGetIntegerv(GL2.GL_MAX_VERTEX_UNIFORM_VECTORS, buff);
//            batchSize = buff.get(0) / 2 - 20; // in shaders, there are 2 arrays + several vec3 variables
//            batch = new DoubleBondBatch(batchSize);
//        }
        // ========================================================

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/doubleBond.vert",
                "/resources/shaders/doubleBond.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        super.prepareRendering(gl);
//
//        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "interpolationEnabled");
//        boolean interpEnabled = Lookup.getDefault().lookup(SettingsController.class).isInterpolatedBondsVisualizationEnabled();
//        gl.glUniform1i(unifLoc, interpEnabled ? 1 : 0);
//
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//
//        if (configuration == null) {
//            gl.glLineWidth(1.5f);
//        } else {
//            gl.glLineWidth(RenderingOptionsPanelController.getLineWidthParam());
//        }
//
//        for (Chain mol : structure.getChains()) {
//            for (Bond bond : mol.getBonds()) {
//                boolean valences = false;
//                if (RenderingOptionsPanelController.getShowValences()) {
//                    valences = ValencesHelper.isAdditionalValencePresent(bond);
//                }
//
//                if (valences || bond.getArity() >= 2) {
//                    batch.addBond(bond, colorProfile);
//                    if (batch.isAlmostFull() || batch.isFull()) {
//                        batch.renderBatch(gl);
//                    }
//                }
//            }
//        }
//
//        if (!batch.isEmpty()) {
//            batch.renderBatch(gl);
//        }
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
    }
}
