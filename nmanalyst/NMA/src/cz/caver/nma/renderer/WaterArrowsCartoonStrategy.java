/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import com.caversoft.structure.secondary.SecondaryStructureElementPart;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.settings.RenderingOptionsPanelController;

import cz.caver.renderer.state.RenderState;

import java.nio.IntBuffer;

/**
 *
 * @author tomas
 */
public class WaterArrowsCartoonStrategy extends GeneralWaterArrowsStrategy {

    public ArrowBufferBox bufferBox;

    public WaterArrowsCartoonStrategy(int batchSize) {
        super(batchSize);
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

        // ========================================================
        if (batchSize == -1) {
            IntBuffer buff = IntBuffer.allocate(1);
            gl.glGetIntegerv(GL2GL3.GL_MAX_VERTEX_UNIFORM_VECTORS, buff);
            batchSize = Math.max(defaultBatchSize, buff.get(0) / 12 - 20); // in shaders, there are 4 arrays + several vec3 variables            
        }
        // ========================================================

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/cartoonArrow.vert.glsl",
                "/resources/shaders/cartoonArrow.frag.glsl");
        pg.addParameter("batchSize", String.valueOf(batchSize));

        return pg.getDebugProgram(gl, "WATER AROOOOWS");
        //return pg.getProgram(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        prepareRendering(gl);

        if (bufferBox == null) {
            generateBuffers(gl);
        }

        if (!modifiedStructures.isEmpty()) {
            modifiedStructures.forEach((s) -> {
                updateBatches(s);
            });
            modifiedStructures.clear();
        } else {
            updateBatches(structure);
        }

        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, false);

        int uniformLocation = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        gl.glUniform1i(uniformLocation, toon ? 1 : 0);

        uniformLocation = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "scale");
        int size = 200;
        gl.glUniform3f(uniformLocation, 0.01f * size, 0.01f * size, 0.01f * size);

        batches.get(structure).forEach((arrowData) -> {
            if (arrowData != null) {
                this.activeBatch = arrowData;
                for (SecondaryStructureElementPart part : SecondaryStructureElementPart.values()) {
                    WaterArrowBuffer buffer = bufferBox.get(part);
                    bindBuffer(buffer);

                    activeBatch.setFacetsCount(buffer.getFacetsCount() / batchSize);

                    int curvatureLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "curvature");
                    gl.glUniform1f(curvatureLoc, 0.5f);

//                    int arrowsCount = activeBatch.getArrowsCount() - 1;
                    int arrowsCount = activeBatch.getArrowsCount();

                    for (int arrow = 0; arrow < arrowsCount; arrow++) {
                        int elementsCount = activeBatch.getArrowElementsCount(arrow);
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
                    if (!activeBatch.isEmpty()) {
                        activeBatch.renderBatch(gl);
                    }
                }
            }
        });
        gl.glBindVertexArray(0);
    }
}
