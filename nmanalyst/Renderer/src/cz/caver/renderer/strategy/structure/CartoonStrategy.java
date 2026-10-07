package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.secondary.SecondaryStructureElement;
import com.caversoft.structure.secondary.SecondaryStructureElementPart;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.batch.CartoonBatch;
import cz.caver.renderer.buffer.CartoonBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.gui.Functions;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.RenderState;
import java.nio.IntBuffer;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering cartoon (secondary structure).
 */
public final class CartoonStrategy extends StructureRenderingStrategy implements StructureListener, StructureModificationListener {

    /**
     * Color controller.
     */
    private StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
    /**
     * Size of one batch.
     */
    private int batchSize;
    private int defaultBatchSize;
    private final Map<Structure, Map<Chain, CartoonBatch>> batches = new HashMap<>();
    private CartoonBatch activeBatch;
    private int lastProcessedKeyframe = -1;
    /**
     * TODO generalize for all strategies
     */
    private final Set<Structure> modifiedStructures = new HashSet<>();

    /**
     * Box class for holding buffers for different particles
     */
    // <editor-fold defaultstate="collapsed" desc="private class BufferBox...">
    private class BufferBox {

        private CartoonBuffer startBuffer;
        private CartoonBuffer centerBuffer;
        private CartoonBuffer endBuffer;

        public BufferBox(CartoonBuffer start, CartoonBuffer center, CartoonBuffer end) {
            this.startBuffer = start;
            this.centerBuffer = center;
            this.endBuffer = end;
        }

        public CartoonBuffer get(SecondaryStructureElementPart part) {
            switch (part) {
                case START:
                    return startBuffer;
                case CENTER:
                    return centerBuffer;
                case END:
                    return endBuffer;
                default:
                    return null;
            }
        }
    }
    // </editor-fold>
    /**
     * Buffery pre kazdy typ sekundarnej struktury zvlast
     */
    private final Map<SecondaryStructureTypeFamily, BufferBox> buffers
            = new EnumMap<>(SecondaryStructureTypeFamily.class);

    public CartoonStrategy(int batchSize) {
        this.batchSize = -1;
        defaultBatchSize = batchSize;
        atomRadiusScale = 0f;
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);

        registerColorable(StructureColoringGroup.CARTOON, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Generates buffers for rendering. It is private and does not override the
     * generateGeomBuffers method of AbstractRenderingStrategy since we don't
     * want it to be called from the <code>prepareRendering</code> method.
     *
     * @param gl OpenGl gl
     */
    private void generateBuffers(GL2GL3 gl) {
        for (SecondaryStructureTypeFamily type : SecondaryStructureTypeFamily.values()) {
            if (type != SecondaryStructureTypeFamily.UNDEFINED) {
                buffers.put(type, new BufferBox(
                        new CartoonBuffer(batchSize, type, SecondaryStructureElementPart.START),
                        new CartoonBuffer(batchSize, type, SecondaryStructureElementPart.CENTER),
                        new CartoonBuffer(batchSize, type, SecondaryStructureElementPart.END)));
                for (SecondaryStructureElementPart part : SecondaryStructureElementPart.values()) {
                    buffers.get(type).get(part).generateGLBuffers(gl);
                }
            }
        }
    }

    @Override
    public void invalidateGeomBuffers() {
        buffers.clear();
    }

    @Override
    public void setStructure(RenderableStructure renderableStructure) {
        super.setStructure(renderableStructure);
        
        if (!batches.containsKey(structure) || batches.get(structure).isEmpty() || lastProcessedKeyframe != structure.getNearestSnaphotId()) {
            modifiedStructures.add(structure);
            RenderingRefresher.requestRefresh();
        }

        // recolor if needed
        if (renderableStructure.isColorDirty(ColoringGlobalType.STRUCTURE, this)) {
            recolor(structure);
        }
    }

    /**
     * Attaches the proper shaders for cartoon rendering.
     *
     * @param gl OpenGl gl
     * @return 
     */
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
                "/resources/shaders/secondaryStructure.vert",
                "/resources/shaders/secondaryStructure.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    public void recolor(Structure structure) {
        Map<Chain, CartoonBatch> batchesToRecolor = batches.get(structure);
        if (batchesToRecolor == null) {
            return;
        }
        for (Chain chain : batchesToRecolor.keySet()) {
            batchesToRecolor.get(chain).updateColors(chain, colorProfile);
        }
        renderableStructure.setColorDirty(ColoringGlobalType.STRUCTURE, this, false);
    }

    public CartoonBatch getBatch(Structure structure, Chain chain) {
        return batches.get(structure).get(chain);
    }

    @Override
    public void render(GL2GL3 gl) {
        prepareRendering(gl);
        
        if (buffers.isEmpty()) {
            generateBuffers(gl);
        }
        
        // Only the structure being drawn is built. Another marked structure keeps its mark and is built when its own
        // cartoon is first drawn, from its own atoms and from the colouring its cartoon profile carries then.
        if (modifiedStructures.remove(structure)) {
            updateBatches(structure);
        }
        
        // TODO why disabling GL_CULL_FACE?
        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, false);

        int loc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colorBySS");
        boolean colorBySS = colorProfile.getColoringType() == StructureColorController.getDefault().SECONDARY_STRUCTURE_COLORING_TYPE;
        gl.glUniform1i(loc, colorBySS ? 1 : 0);

        loc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        gl.glUniform1i(loc, toon ? 1 : 0);

        if (!Functions.runningDSSP.containsKey(structure)) {
            // get atom positions only once
            List<Vector3f> atomPositions = getCurrentAtomPositions();
        
            for (Chain chain : batches.get(structure).keySet()) {
                activeBatch = batches.get(structure).get(chain);
                if (activeBatch != null) {
                    if (structure.isDynamic()) {
                        activeBatch.updateAtomPositions(chain, atomPositions);
                    }
                    for (SecondaryStructureTypeFamily type : SecondaryStructureTypeFamily.values()) {
                        if (type != SecondaryStructureTypeFamily.UNDEFINED) {
                            for (SecondaryStructureElementPart part : SecondaryStructureElementPart.values()) {
                                // bind cartoon buffer
                                CartoonBuffer buffer = buffers.get(type).get(part);
                                bindBuffer(buffer);
                                
                                activeBatch.setFacetsCount(buffer.getFacetsCount() / batchSize);

                                if (colorBySS) {
                                    int colorLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "ssColor");
                                    Color ssColor = colorProfile.getColor(StructureColorController.getDefault().SECONDARY_STRUCTURE_COLORING_TYPE, type.ordinal() + 1);
                                    gl.glUniform3f(colorLoc, ssColor.getR(), ssColor.getG(), ssColor.getB());
                                }
                                
                                int curvatureLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "curvature");
                                switch (type) {
                                    case HELIX:
                                        gl.glUniform1f(curvatureLoc, 1.0f);
                                        break;
                                    case STRAND:
                                        gl.glUniform1f(curvatureLoc, 0.5f);
                                        break;
                                    case COIL:
                                        gl.glUniform1f(curvatureLoc, 0.7f);
                                        break;
                                }

                                boolean strand = type == SecondaryStructureTypeFamily.STRAND;
                                List<SecondaryStructureElement> elements = chain.getSecondaryStructure(structure.getNearestSnaphotId()).getSecondaryStructureElements();

                                for (int i = elements.size() - 1; i >= 0; i--) {
                                    SecondaryStructureElement elem = elements.get(i);
                                    if (elem.getTypeFamily() == type) {
                                        switch (part) {
                                            case START:
                                                if ((!strand || elem.getStartIndex() != elem.getEndIndex()) && elem != elements.get(0)) {
                                                    renderSingle(gl, elem.getStartIndex(), elem);
                                                }
                                                break;
                                            case CENTER:
                                                int startOffset = 1;
                                                int endOffset = 0;
                                                if (!strand && elem == elements.get(0)) {
                                                    startOffset = 0;
                                                }
                                                if (strand) {
                                                    endOffset = -1;
                                                } else if (elem == elements.get(elements.size() - 1)) {
                                                    endOffset = 1;
                                                }
                                                renderRange(gl, elem.getStartIndex() + startOffset, elem.getEndIndex() + endOffset, elem);
                                                break;
                                            case END:
                                                if (strand || elem != elements.get(elements.size() - 1)) {
                                                    renderSingle(gl, elem.getEndIndex() + (strand ? 0 : 1), elem);
                                                }
                                                break;
                                        }
                                    }
                                }
                                if (!activeBatch.isEmpty()) {
                                    activeBatch.renderBatch(gl);
                                }
                            }
                        }
                    }
                }
            }
        }

        // unbind vertex array
        gl.glBindVertexArray(0);
    }
    
    private void renderSingle(GL2GL3 gl, int position, SecondaryStructureElement elem) {
        renderRange(gl, position, position, elem);
    }
    
    private void renderRange(GL2GL3 gl, int start, int end, SecondaryStructureElement elem) {
        for (int i = start; i <= end; i++) {
            if (activeBatch.isFull()) {
                activeBatch.renderBatch(gl);
            }
            activeBatch.incrementCurrentBatchSize(i, elem);
        }
    }
    
    private void updateBatches(Structure structure) {
        /* 
         * Tu sa strukture prechadza po molekulach, aby bola retaz spojita.
         * Tj. tato trieda si na miesto zoznamu atomov pamata zoznam molekul,
         * do ktorych vybrane atomy patria.
         */
        if (structure.isSecondaryStructureFailed()) {
            return;
        }
        
        boolean ssComputed = true;
        for (Chain chain : structure.getChains()) {
            if (!chain.hasNoAminoAcidResidue() && chain.getSecondaryStructure(structure.getNearestSnaphotId()) == null) {
                ssComputed = false;
                break;
            }
        }
        
        // TODO do not wait as the EDT is blocked
        if (!ssComputed && !structure.isSecondaryStructureFailed()) {
            try {
                Future<Void> future = Functions.computeSecondaryStructure(structure, structure.getNearestSnaphotId());
                // wait for the computation to be finished
                future.get();
            } catch (InterruptedException | ExecutionException ex) {
                // nothing
            }
        }
        
        // wait for secondary structure to be computed
//        while (Functions.runningDSSP.contains(structure)) {
//            // empty wait cycle, wait time is at most few milliseconds
//        }
        
        // get atom positions only once
        List<Vector3f> atomPositions = structure.getCurrentAtomPositions();

        Map<Chain, CartoonBatch> newBatches = new HashMap<>();
        for (Chain chain : structure.getChains()) {
            if (chain.getSecondaryStructure(structure.getNearestSnaphotId()) != null) {
                CartoonBatch batch = new CartoonBatch(batchSize, 0.2f);
                batch.preprocess(chain, atomPositions);
                batch.updateColors(chain, (StructureColorProfile) colorController.getColorProfile(getColoringGroup(), structure));
                newBatches.put(chain, batch);
            }
        }

        batches.put(structure, newBatches);
        lastProcessedKeyframe = structure.getNearestSnaphotId();
    }

    @Override
    public void structureAdded(StructureEvent e) {
        modifiedStructures.add(e.getStructure());
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        modifiedStructures.remove(e.getStructure());
        batches.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        modifiedStructures.add(e.getStructure());
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        modifiedStructures.add(structure);
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        if (!removedElements.isEmpty()) {
            for (Chain chain : structure.getChains()) {
                chain.removeSecondaryStructure(structure.getNearestSnaphotId());
            }
            modifiedStructures.add(structure);
            RenderingRefresher.requestRefresh();
        }
    }
    
}
