/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.secondary.SecondaryStructureElementPart;
import com.jogamp.opengl.GL2GL3;
import cz.caver.nma.NMAController;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Pierre
 */
// First, let's create our strategy implementation
public class AlignmentArrowCartoonStrategy extends StructureRenderingStrategy {

    private int batchSize;
    private final int defaultBatchSize;
    private ArrowBufferBox bufferBox;
    private final NMAController controller;
    private CartoonArrowBatch activeBatch;
    private final Map<Structure, List<CartoonArrowBatch>> batches = new HashMap<>();
    private static final int POSITIONS_PER_ARROW = 5;  // Minimum points needed

    public AlignmentArrowCartoonStrategy(int batchSize) {
        this.defaultBatchSize = batchSize;
        this.batchSize = -1;  // Will be calculated in generateShaders
        this.controller = NMAController.getDefault();
    }

    @Override
    public void invalidateGeomBuffers() {
        bufferBox = null;
    }

    private void generateBuffers(GL2GL3 gl) {
        bufferBox = new ArrowBufferBox(
                new WaterArrowBuffer(batchSize, SecondaryStructureElementPart.START),
                new WaterArrowBuffer(batchSize, SecondaryStructureElementPart.CENTER),
                new WaterArrowBuffer(batchSize, SecondaryStructureElementPart.END)
        );

        for (SecondaryStructureElementPart part : SecondaryStructureElementPart.values()) {
            bufferBox.get(part).generateGLBuffers(gl);
        }
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        // Calculate batch size based on GPU capabilities
        if (batchSize == -1) {
            IntBuffer buff = IntBuffer.allocate(1);
            gl.glGetIntegerv(GL2GL3.GL_MAX_VERTEX_UNIFORM_VECTORS, buff);
            batchSize = Math.max(defaultBatchSize, buff.get(0) / 12 - 20);
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/cartoonArrow.vert.glsl",
                "/resources/shaders/cartoonArrow.frag.glsl");
        pg.addParameter("batchSize", String.valueOf(batchSize));

        return pg.getDebugProgram(gl, "WATER AROOOOWS");
        //return pg.getProgram(gl);
    }

    protected void updateBatches(Structure structure) {
        List<CartoonArrowBatch> newBatches = new ArrayList<>();

        // Get transformation data
        Structure refStructure = controller.getReferenceStructure();
        if (refStructure == null /*|| structure.equals(refStructure)*/) {
            return;
        }

        Vector3f com = controller.getStructureCOM(structure);
        Vector3f translation = controller.getStructureTranslation(structure);
        Matrix4f rotation = controller.getStructureRotation(structure);

        if (com == null || translation == null || rotation == null) {
            return;
        }

        // Create transformation vectors with interpolated points
        List<List<Vector3f>> transformationSteps = createTransformationSteps(com, translation, rotation);
        Color[] stepColors = {Color.GREEN, Color.RED, Color.BLUE};  // Origin, Rotation, Translation

        // Create batch for each transformation step
        AtomicInteger atomicI = new AtomicInteger();
        for (int i = 0; i < transformationSteps.size(); i++) {
            atomicI.set(i);
            CartoonArrowBatch batch = new CartoonArrowBatch(batchSize);
            List<WaterArrowData> arrowData = transformationSteps.get(i).stream()
                    .map(pos -> new WaterArrowData(pos, stepColors[atomicI.get()]))
                    .collect(Collectors.toList());

            batch.preprocess(prepareArrow(arrowData));
            newBatches.add(batch);
        }

        batches.put(structure, newBatches);
    }

    private List<List<Vector3f>> createTransformationSteps(Vector3f com, Vector3f translation, Matrix4f rotation) {
        List<List<Vector3f>> steps = new ArrayList<>();

        // For structures to align:
        // Step 1: Current position to origin (green)
        Vector3f origin = new Vector3f(0, 0, 0);
        List<Vector3f> toOrigin = interpolatePoints(com, origin);
        steps.add(toOrigin);

        // Step 2: Apply rotation at origin (red)
        Vector3f postRotation = new Vector3f(com); // Use COM to see rotation effect
        rotation.transform(postRotation);
        List<Vector3f> rotationStep = interpolatePoints(origin, postRotation);
        steps.add(rotationStep);

        // Step 3: Apply Mustang translation from rotated position (blue)
        Vector3f finalPos = new Vector3f(postRotation);
        finalPos.add(translation);
        List<Vector3f> translationStep = interpolatePoints(postRotation, finalPos);
        steps.add(translationStep);

        return steps;
    }

    private List<Vector3f> interpolatePoints(Vector3f start, Vector3f end) {
        List<Vector3f> points = new ArrayList<>();
        for (int i = 0; i < POSITIONS_PER_ARROW; i++) {
            float t = i / (float) (POSITIONS_PER_ARROW - 1);
            points.add(new Vector3f(
                    start.x + (end.x - start.x) * t,
                    start.y + (end.y - start.y) * t,
                    start.z + (end.z - start.z) * t
            ));
        }
        return points;
    }

    private Map<Integer, List<WaterArrowData>> prepareArrow(List<WaterArrowData> positions) {
        Map<Integer, List<WaterArrowData>> arrows = new HashMap<>();
        arrows.put(0, positions);
        return arrows;
    }

    @Override
    public void render(GL2GL3 gl) {
        prepareRendering(gl);

        if (bufferBox == null) {
            generateBuffers(gl);
        }

        // Update batches for current structure
        updateBatches(structure);

        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, false);

        // Set shader uniforms
        setupShaderUniforms(gl);

        // Render arrows
        List<CartoonArrowBatch> structureBatches = batches.get(structure);
        if (structureBatches != null) {
            for (CartoonArrowBatch batch : structureBatches) {
                this.activeBatch = batch;
                renderArrowBatch(gl, batch);
            }
        }

        gl.glBindVertexArray(0);
    }

    private void setupShaderUniforms(GL2GL3 gl) {
        GLSLUsableProgram program = GLSLUsableProgram.getCurrent();

        // Set toon shading
        int uniformLocation = gl.glGetUniformLocation(program.id, "toon");
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        gl.glUniform1i(uniformLocation, toon ? 1 : 0);

        // Set scale
        uniformLocation = gl.glGetUniformLocation(program.id, "scale");
        int size = 200;
        gl.glUniform3f(uniformLocation, 0.01f * size, 0.01f * size, 0.01f * size);
    }

    private void renderArrowBatch(GL2GL3 gl, CartoonArrowBatch batch) {
        for (SecondaryStructureElementPart part : SecondaryStructureElementPart.values()) {
            WaterArrowBuffer buffer = bufferBox.get(part);
            bindBuffer(buffer);

            batch.setFacetsCount(buffer.getFacetsCount() / batchSize);

            int curvatureLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "curvature");
            gl.glUniform1f(curvatureLoc, 0.5f);

            int arrowsCount = batch.getArrowsCount();

            for (int arrow = 0; arrow < arrowsCount; arrow++) {
                int elementsCount = batch.getArrowElementsCount(arrow);
                renderArrowPart(gl, part, elementsCount, arrow);
            }

            if (!batch.isEmpty()) {
                batch.renderBatch(gl);
            }
        }
    }

    private void renderArrowPart(GL2GL3 gl, SecondaryStructureElementPart part, int elementsCount, int arrow) {
        switch (part) {
            case START:
                incrementSingleBatch(gl, 0, arrow);
                break;
            case CENTER:
                incrementBatch(gl, 1, elementsCount - 5, arrow);
                break;
            case END:
                incrementSingleBatch(gl, elementsCount - 4, arrow);
                break;
        }
    }

    protected void incrementSingleBatch(GL2GL3 gl, int index, int arrow) {
        incrementBatch(gl, index, index, arrow);
    }

    protected void incrementBatch(GL2GL3 gl, int start, int end, int arrow) {
        for (int i = start; i <= end; i++) {
            if (activeBatch.isFull()) {
                activeBatch.renderBatch(gl);
            }
            activeBatch.incrementCurrentBatchSize(i, arrow);
        }
    }
}
