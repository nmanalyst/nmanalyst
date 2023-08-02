package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.configuration.Configuration;
import cz.visitlab.core.math.Interpolation;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import cz.caver.renderer.batch.AlphaTraceBatch;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.buffer.LineBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import java.util.ArrayList;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering the Alpha trace and measurement.
 */
public class AlphaTraceStrategy extends StructureRenderingStrategy {

    /**
     * Length of the line.
     */
    float length;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Object of alpha trace batch for rendering.
     */
    private AlphaTraceBatch alphaTraceBatch;
    /**
     * Defines the smoothness of the transition between two lines.
     */
    private static final int subLevel = 10;
    /**
     * Number of lines rendered in one batch.
     */
    private int linesPerBatch;

    private Configuration configuration = null;

    private final StructureController structureController;

    /**
     * Strategy for rendering alpha trace.
     *
     * @param length length of the line.
     * @param batchSize Size of one batch.
     */
    public AlphaTraceStrategy(float length, int linesPerBatch) {
        this.length = length;
        this.linesPerBatch = linesPerBatch;
        this.batchSize = linesPerBatch * 2;
        atomRadiusScale = .1f;
        configuration = Lookup.getDefault().lookup(Configuration.class);
        registerColorable(StructureColoringGroup.CARTOON, ColoringGlobalType.STRUCTURE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new LineBuffer(linesPerBatch);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Attaches the proper shaders for lines rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    public GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/alphaTrace.vert",
                "/resources/shaders/alphaTrace.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));

        return pg.getProgram(gl);
    }

    private void putToBatch(Vector3f interpolatedPosition1, Vector3f interpolatedPosition2, Color color1, Color color2, GL2GL3 gl) {
        if (alphaTraceBatch.isAlmostFull() || alphaTraceBatch.isFull()) {
            renderBatch(gl);
        }
        try {
            alphaTraceBatch.add(interpolatedPosition1, interpolatedPosition2, color1, color2);
        } catch (BatchOverflowException ex) {
            System.err.println("Batch overflowed:" + ex.getMessage());
        }
    }

    /**
     * Rendering of alpha trace batches.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        // setup GL

        if (structure.getName().toLowerCase().contains("3mvr")) {
            gl.glLineWidth(5.5f);
        } else {
            gl.glLineWidth(RenderingOptionsPanelController.getLineWidthParam());
        }

        prepareRendering(gl);

        alphaTraceBatch = new AlphaTraceBatch(batchSize);

        for (Chain chain : structure.getChains()) {
            List<Atom> copyCAlphaAtoms = new ArrayList<>();
            List<Atom> cAlphaAtoms = chain.getAlphaCarbons();

            if (cAlphaAtoms.size() > 0) {

                copyCAlphaAtoms.add(cAlphaAtoms.get(0));
                for (int i = 0; i < cAlphaAtoms.size() - 1; i++) {
                    if ((cAlphaAtoms.get(i).getResidue().getSequenceNumber() + 1
                            == cAlphaAtoms.get(i + 1).getResidue().getSequenceNumber())
                            || (cAlphaAtoms.get(i).getResidue().isFollowedBy(cAlphaAtoms.get(i + 1).getResidue()))) {
                        copyCAlphaAtoms.add(cAlphaAtoms.get(i));
                    } else {
                        copyCAlphaAtoms.add(cAlphaAtoms.get(i));
                        copyCAlphaAtoms.add(cAlphaAtoms.get(i));
                        copyCAlphaAtoms.add(cAlphaAtoms.get(i + 1));
                    }
                }
                // checks the last residue
                if (copyCAlphaAtoms.contains(cAlphaAtoms.get(cAlphaAtoms.size() - 1))) {
                    copyCAlphaAtoms.add(cAlphaAtoms.get(cAlphaAtoms.size() - 1));
                } else {
                    copyCAlphaAtoms.add(cAlphaAtoms.get(cAlphaAtoms.size() - 1));
                    copyCAlphaAtoms.add(cAlphaAtoms.get(cAlphaAtoms.size() - 1));
                }
            }
            Atom at1, at2, at3, at4;
            Vector3f prevVec = null;
            Color prevColor = null;
            for (int i = 0; i < copyCAlphaAtoms.size() - 3; i++) {
                at1 = copyCAlphaAtoms.get(i);
                at2 = copyCAlphaAtoms.get(i + 1);
                at3 = copyCAlphaAtoms.get(i + 2);
                at4 = copyCAlphaAtoms.get(i + 3);
                // residue discontinuity detection
                if ((((at1.getResidue().getSequenceNumber() == (at2.getResidue().getSequenceNumber() - 1))
                        || // for the first CA atom which has to be duplicit in copyCAlphaAtoms list (thanks to interpolation)
                        (at1.getResidue().getSequenceNumber() == (at2.getResidue().getSequenceNumber())))
                        && (at2.getResidue().getSequenceNumber() == (at3.getResidue().getSequenceNumber() - 1))
                        && ((at3.getResidue().getSequenceNumber() == (at4.getResidue().getSequenceNumber() - 1))
                        || // for the last CA atom which has to be duplicit in copyCAlphaAtoms list (thanks to interpolation)
                        (at3.getResidue().getSequenceNumber() == (at4.getResidue().getSequenceNumber()))))
                        || (at1.getResidue().isFollowedBy(at2.getResidue()) && at2.getResidue().isFollowedBy(at3.getResidue())
                        && at3.getResidue().isFollowedBy(at4.getResidue()))) {

                    for (int j = 0; j < subLevel; j++) {
                        float coef = j / (float) subLevel;
                        Vector3f vec = Interpolation.hermitInterpolate(at2.getPosition(), at3.getPosition(), at1.getPosition(), at4.getPosition(), coef);
                        Color color = new Color(Interpolation.hermitInterpolate(
                                getAtomColor(at2).toVector(),
                                getAtomColor(at3).toVector(),
                                getAtomColor(at1).toVector(),
                                getAtomColor(at4).toVector(),
                                coef));
                        if (prevVec != null) {
                            putToBatch(prevVec, vec, color, prevColor, gl);
                        }
                        prevVec = vec;
                        prevColor = color;
                    }
                } else {
                    prevVec = null;
                }
            }
        }

        /*
         * Render last batch - if there is something to render.
         */
        if (!alphaTraceBatch.isEmpty()) {
            renderBatch(gl);
        }

        // revert GL
        gl.glLineWidth(1f);

        geomBuffer.unbind();
    }

    /**
     * Renders one batch and clears its content after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl) {
        alphaTraceBatch.renderBatch(gl);
        alphaTraceBatch.clearBatch();
    }

}
