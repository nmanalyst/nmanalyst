/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.nma.NMAController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.StickBatch;
import cz.caver.renderer.buffer.TubeBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Pierre
 */
public class AlignmentDebugStrategy extends StructureRenderingStrategy {

    private static final com.caversoft.log.Log LOG = new com.caversoft.log.Log(AlignmentDebugStrategy.class);

    private final int divSteps;
    private final int tubesPerBatch;
    private final int batchSize;
    private final Map<Structure, AlignmentDebugData> structureDataMap = new ConcurrentHashMap<>();
    private final NMAController controller;
    private final StructureController structureController;
    private final RenderManager renderManager;

    private static class AlignmentDebugData {

        final Structure structure;
        final ArrayList<StickBatch> transformationStepBatches = new ArrayList<>();

        AlignmentDebugData(Structure struct) {
            this.structure = struct;
        }

        void clearBatches() {
            transformationStepBatches.forEach(StickBatch::clearBatch);
            transformationStepBatches.clear();
        }
    }

    public AlignmentDebugStrategy(int divSteps, int tubesPerBatch) {
        this.divSteps = divSteps;
        this.tubesPerBatch = tubesPerBatch;
        this.batchSize = 2 * tubesPerBatch;
        this.controller = Lookup.getDefault().lookup(NMAController.class);
        this.structureController = Lookup.getDefault().lookup(StructureController.class);
        this.renderManager = Lookup.getDefault().lookup(RenderManager.class);
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/stick.vert",
                "/resources/shaders/stick.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        pg.addParameter("bondWidth", "0.5");
        pg.addParameter("scaleS", "1.0");
        pg.addParameter("offsetS", "0.0");
        return pg.getProgram(gl);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new TubeBuffer(divSteps, tubesPerBatch);
        geomBuffer.generateGLBuffers(gl);
    }

    private void updateDebugVectors(Structure structure) {
        AlignmentDebugData data = structureDataMap.computeIfAbsent(structure, AlignmentDebugData::new);
        data.clearBatches();

        Structure refStructure = controller.getReferenceStructure();
        if (refStructure == null || structure.equals(refStructure)) {
            return;
        }

        // Get transformation data from controller
        Vector3f com = controller.getStructureCOM(structure);
        Vector3f refCom = controller.getStructureCOM(refStructure);
        Vector3f translation = controller.getStructureTranslation(structure);
        Matrix4f rotation = controller.getStructureRotation(structure);

        if (com == null || translation == null || rotation == null) {
            return;
        }

        StickBatch stepBatch = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
        data.transformationStepBatches.add(stepBatch);

        // Define colors for different transformation steps
        Color comColor = new Color(255, 255, 0);      // Yellow for COM
        Color originMoveColor = new Color(0, 255, 0); // Green for origin movement
        Color rotationColor = new Color(255, 0, 0);   // Red for rotation
        Color alignColor = new Color(0, 0, 255);      // Blue for final position

        try {
            // Draw COM to origin movement
            Vector3f origin = new Vector3f(0, 0, 0);
            addDebugLine(stepBatch, com, origin, originMoveColor);

            // Draw rotation effect
            Vector3f rotatedPoint = new Vector3f(com);
            rotation.transform(rotatedPoint);
            addDebugLine(stepBatch, origin, rotatedPoint, rotationColor);

            // Draw final translation
            Vector3f finalPos = new Vector3f(translation);
            if (refCom != null) {
                finalPos.add(refCom);
            }
            addDebugLine(stepBatch, rotatedPoint, finalPos, alignColor);

        } catch (BatchOverflowException ex) {
            LOG.error("Batch overflow in debug rendering: " + ex.getMessage());
        }
    }

    private void addDebugLine(StickBatch batch, Vector3f start, Vector3f end, Color color)
            throws BatchOverflowException {
        Atom atomStart = new Atom();
        List<Structure> structureList = structureController.getStructures();
        atomStart.setSerialNumber(10000);
        atomStart.setName("TEST");
        atomStart.setElement((byte) Chemistry.getAtomType("C").getAtomicNumber());
        structureList.get(0).getResidues().get(0).addAtom(atomStart);
        atomStart.setPosition(start);

        Atom atomEnd = new Atom();
        structureList.get(0).getResidues().get(0).addAtom(atomEnd);
        atomEnd.setSerialNumber(10000);
        atomEnd.setName("TEST");
        atomEnd.setElement((byte) Chemistry.getAtomType("C").getAtomicNumber());
        atomEnd.setPosition(end);

        // Create dummy atoms for the line endpoints
        batch.add(atomStart, atomEnd, color, color);
    }

    @Override
    public void render(GL2GL3 gl) {
        gl.glDisable(GL.GL_CULL_FACE);

        // Get all structures except reference
        Structure refStructure = controller.getReferenceStructure();
        Set<Structure> structures = new HashSet<>(structureController.getStructures());
        structures.remove(refStructure);

        // Update and render debug vectors for each structure
        for (Structure struct : structures) {
            RenderableStructure rs = renderManager.getRenderableStructure(struct);

            prepareRenderingForStructure(gl, struct, rs);

            updateDebugVectors(struct);

            AlignmentDebugData data = structureDataMap.get(struct);
            if (data != null) {
                for (StickBatch batch : data.transformationStepBatches) {
                    batch.renderBatch(gl);
                }
            }
        }

        geomBuffer.unbind();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        geomBuffer = null;
    }

    private void prepareRenderingForStructure(GL2GL3 gl, Structure struct, RenderableStructure rs) {
        this.structure = struct;
        this.renderableStructure = rs;
        prepareRendering(gl);
    }

}
