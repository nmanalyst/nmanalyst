package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.utilities.ValencesHelper;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.buffer.ColoredGeomBuffer;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.buffer.DoubleBondBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.filter.StructureFilterListener;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for line (including double bond) visualization.
 *
 * @author Matúš
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NonBatchedLineStrategy extends StructureRenderingStrategy implements
        StructureListener, StructureModificationListener, StructureFilterListener {

    /**
     * Meshes with interpolated color
     */
    private Map<Structure, GeomBuffer> buffersSingleBondInt = new HashMap<>();
    private Map<Structure, GeomBuffer> buffersMultiBondInt = new HashMap<>();
    /**
     * Meshes without interpolated color
     */
    private Map<Structure, GeomBuffer> buffersSingleBondNoInt = new HashMap<>();
    private Map<Structure, GeomBuffer> buffersMultiBondNoInt = new HashMap<>();
    private Map<Structure, Float> prevFrames = new HashMap<>();
    private boolean interpolated;
    private boolean showMultiBond;
    private GeomBuffer geomBufferMultiBond;
    private Configuration configuration = null;
    private boolean lastValencesFlag = false;

    public NonBatchedLineStrategy(int doubleBondBatchSize) {
        employNormals = false;
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);

        filterManager.addFilterListener(this);
        
        configuration = Lookup.getDefault().lookup(Configuration.class);

        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    @Override
    public void setStructure(RenderableStructure renderableStructure) {
        super.setStructure(renderableStructure);
        SettingsController sc = Lookup.getDefault().lookup(SettingsController.class);
        interpolated = sc.isInterpolatedBondsVisualizationEnabled();
        showMultiBond = sc.isMultipleBondsVisualizationEnabled();
        if (interpolated) {
            if (!buffersSingleBondInt.containsKey(structure) || RenderingOptionsPanelController.getShowValences() != lastValencesFlag) {
                int si = 0;
                int mi = 0;
                Mesh meshSingleBonds = new Mesh(true);
                Mesh meshMultiBonds = new Mesh(true);
                
                // get filtered bonds
                Map<Chain, Set<Bond>> bonds = getFilteredBonds();

                for (Set<Bond> ch : bonds.values()) {
                    for (Bond b : ch) {
                        boolean valences = false, singleBond = true;
                        if (RenderingOptionsPanelController.getShowValences()) {
                            valences = ValencesHelper.isAdditionalValencePresent(b);
                        }

                        if (valences || b.getArity() >= 2) {
                            singleBond = false;
                        }

                        Mesh mesh = singleBond ? meshSingleBonds : meshMultiBonds;

                        Vector3f p1 = b.getFirstAtom().getPosition();
                        Vector3f p2 = b.getSecondAtom().getPosition();

                        if (p1 == null || p2 == null) {
                            continue;
                        }

                        Vertex start = new Vertex(p1);
                        Vertex end = new Vertex(p2);
                        if (singleBond) {
                            Face line = new Face(si, si + 1, 0);
                            // add to mesh
                            mesh.addVertex(start);
                            mesh.addVertex(end);
                            mesh.addFace(line);
                            // increment
                            si += 2;
                        } else {
                            // direction
                            Vector3f dir = new Vector3f(p2.x - p1.x, p2.y - p1.y, p2.z - p1.z);
                            dir.normalize();
                            // double bond width
                            Vector3f width = new Vector3f();
                            width.cross(dir, new Vector3f(0, 0, -1));
                            width.normalize();
                            width.scale(DoubleBondBuffer.WIDTH);
                            // compute fork
                            dir.scale(DoubleBondBuffer.FORK_SCALE);
                            // middle vertices
                            Vertex tl = new Vertex((p1.x + width.x) + dir.x, (p1.y + width.y) + dir.y, (p1.z + width.z) + dir.z);
                            Vertex tr = new Vertex((p2.x + width.x) - dir.x, (p2.y + width.y) - dir.y, (p2.z + width.z) - dir.z);
                            Vertex bl = new Vertex((p1.x - width.x) + dir.x, (p1.y - width.y) + dir.y, (p1.z - width.z) + dir.z);
                            Vertex br = new Vertex((p2.x - width.x) - dir.x, (p2.y - width.y) - dir.y, (p2.z - width.z) - dir.z);
                            // add to mesh
                            mesh.addVertex(start);
                            mesh.addVertex(tl);
                            mesh.addVertex(tr);
                            mesh.addVertex(end);
                            mesh.addVertex(br);
                            mesh.addVertex(bl);
                            for (int i = 0; i < 5; i++) {
                                mesh.addFace(new Face(mi + i, mi + i + 1, 0));
                            }
                            mesh.addFace(new Face(mi + 5, mi, 0));
                            // increment
                            mi += 6;
                        }

                    }
                }
                buffersSingleBondInt.put(structure, new ColoredGeomBuffer(meshSingleBonds));
                buffersMultiBondInt.put(structure, new ColoredGeomBuffer(meshMultiBonds));
                recolor(structure);
            }
            geomBuffer = buffersSingleBondInt.get(structure);
            geomBufferMultiBond = buffersMultiBondInt.get(structure);
        } else {
            if (!buffersSingleBondNoInt.containsKey(structure) || RenderingOptionsPanelController.getShowValences() != lastValencesFlag) {
                int si = 0;
                int mi = 0;
                Mesh meshSingleBonds = new Mesh(true);
                Mesh meshMultiBonds = new Mesh(true);
                
                // get filtered bonds
                Map<Chain, Set<Bond>> bonds = getFilteredBonds();

                for (Set<Bond> ch : bonds.values()) {
                    for (Bond b : ch) {
                        boolean valences = false, singleBond = true;
                        if (RenderingOptionsPanelController.getShowValences()) {
                            valences = ValencesHelper.isAdditionalValencePresent(b);
                        }

                        if (valences || b.getArity() >= 2) {
                            singleBond = false;
                        }

                        Mesh mesh = singleBond ? meshSingleBonds : meshMultiBonds;

                        Vector3f p1 = b.getFirstAtom().getPosition();
                        Vector3f p2 = b.getSecondAtom().getPosition();

                        if (p1 == null || p2 == null) {
                            continue;
                        }

                        Vertex start = new Vertex(p1);
                        Vertex end = new Vertex(p2);
                        if (singleBond) {
                            Vector3f ctr = new Vector3f(start.getPosition());
                            ctr.add(end.getPosition());
                            ctr.scale(0.5f);
                            Vertex center = new Vertex(ctr);
                            mesh.addVertex(start);
                            mesh.addVertex(center);
                            mesh.addVertex(center);
                            mesh.addVertex(end);
                            Face first = new Face(si, si + 1, si);
                            Face second = new Face(si + 2, si + 3, 0);
                            mesh.addFace(first);
                            mesh.addFace(second);
                            si += 4;
                        } else {
                            // direction
                            Vector3f dir = new Vector3f(p2.x - p1.x, p2.y - p1.y, p2.z - p1.z);
                            float center = dir.length() / 2; // store middle distance
                            dir.normalize();
                            // double bond width
                            Vector3f width = new Vector3f();
                            width.cross(dir, new Vector3f(0, 0, -1));
                            width.normalize();
                            width.scale(DoubleBondBuffer.WIDTH);
                            // compute fork
                            dir.normalize();
                            dir.scale(DoubleBondBuffer.FORK_SCALE);
                            // fork vertices
                            Vertex tl = new Vertex((p1.x + width.x) + dir.x, (p1.y + width.y) + dir.y, (p1.z + width.z) + dir.z);
                            Vertex tr = new Vertex((p2.x + width.x) - dir.x, (p2.y + width.y) - dir.y, (p2.z + width.z) - dir.z);
                            Vertex bl = new Vertex((p1.x - width.x) + dir.x, (p1.y - width.y) + dir.y, (p1.z - width.z) + dir.z);
                            Vertex br = new Vertex((p2.x - width.x) - dir.x, (p2.y - width.y) - dir.y, (p2.z - width.z) - dir.z);
                            // compute middle
                            dir.normalize();
                            dir.scale(center);
                            Vertex tm = new Vertex((p1.x + width.x) + dir.x, (p1.y + width.y) + dir.y, (p1.z + width.z) + dir.z);
                            Vertex bm = new Vertex((p1.x - width.x) + dir.x, (p1.y - width.y) + dir.y, (p1.z - width.z) + dir.z);
                            // add to mesh
                            mesh.addVertex(start);
                            mesh.addVertex(tl);
                            mesh.addVertex(tm);
                            mesh.addVertex(tm);
                            mesh.addVertex(tr);
                            mesh.addVertex(end);
                            mesh.addVertex(br);
                            mesh.addVertex(bm);
                            mesh.addVertex(bm);
                            mesh.addVertex(bl);
                            for (int i = 0; i < 9; i++) {
                                mesh.addFace(new Face(mi + i, mi + i + 1, 0));
                            }
                            mesh.addFace(new Face(mi + 9, mi, 0));
                            // increment
                            mi += 10;
                        }

                    }
                }
                buffersSingleBondNoInt.put(structure, new ColoredGeomBuffer(meshSingleBonds));
                buffersMultiBondNoInt.put(structure, new ColoredGeomBuffer(meshMultiBonds));
                recolor(structure);
            }
            geomBuffer = buffersSingleBondNoInt.get(structure);
            geomBufferMultiBond = buffersMultiBondNoInt.get(structure);
        }

        lastValencesFlag = RenderingOptionsPanelController.getShowValences();

        if (!prevFrames.containsKey(structure)) {
            prevFrames.put(structure, -1f);
        }
        // recolor if needed
        if (renderableStructure.isColorDirty(ColoringGlobalType.STRUCTURE, this)) {
            recolor(structure);
        }
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/uLine.vert",
                "/resources/shaders/uLine.frag");
        
        return pg.getDebugProgram(gl, "uLines");
    }

    public void recolor(Structure structure) {
        ColoredGeomBuffer bufferSingleBond = (ColoredGeomBuffer) (interpolated ? buffersSingleBondInt.get(structure) : buffersSingleBondNoInt.get(structure));
        ColoredGeomBuffer bufferMultiBond = (ColoredGeomBuffer) (interpolated ? buffersMultiBondInt.get(structure) : buffersMultiBondNoInt.get(structure));
        if (bufferSingleBond == null || bufferMultiBond == null) {
            // the buffers are not computed yet
            return;
        }

        // get filtered bonds
        Map<Chain, Set<Bond>> bonds = getFilteredBonds();
        
        List<Color> colorsSingleBond = new ArrayList<>();
        List<Color> colorsMultiBond = new ArrayList<>();
        for (Set<Bond> ch : bonds.values()) {
            for (Bond b : ch) {
                boolean valences = false, singleBond = true;
                if (RenderingOptionsPanelController.getShowValences()) {
                    valences = ValencesHelper.isAdditionalValencePresent(b);
                }

                if (valences || b.getArity() >= 2) {
                    singleBond = false;
                }

                List<Color> colors = singleBond ? colorsSingleBond : colorsMultiBond;
                Color color1 = getAtomColor(b.getFirstAtom());
                Color color2 = getAtomColor(b.getSecondAtom());
                if (singleBond) {
                    if (interpolated) {
                        colors.add(color1); // start
                        colors.add(color2); // end
                    } else {
                        colors.add(color1); // start
                        colors.add(color1); // middle
                        colors.add(color2); // middle
                        colors.add(color2); // end
                    }
                } else {
                    if (interpolated) {
                        colors.add(color1); // start
                        colors.add(color1); // tr
                        colors.add(color2); // tl
                        colors.add(color2); // end
                        colors.add(color2); // bl
                        colors.add(color1); // br
                    } else {
                        colors.add(color1); // start
                        colors.add(color1); // tr
                        colors.add(color1); // tm
                        colors.add(color2); // tm
                        colors.add(color2); // tl
                        colors.add(color2); // end
                        colors.add(color2); // bl
                        colors.add(color2); // bm
                        colors.add(color1); // bm
                        colors.add(color1); // br
                    }
                }
            }
        }
        bufferSingleBond.setColors(colorsSingleBond);
        bufferMultiBond.setColors(colorsMultiBond);
        renderableStructure.setColorDirty(ColoringGlobalType.STRUCTURE, this, false);
    }

    protected void updatePositions() {
        List<Vertex> verticesSingleBond = new ArrayList<>();
        List<Vertex> verticesMultiBond = new ArrayList<>();
        
        // get interpolated atom positions
        List<Vector3f> atomPositions = getCurrentAtomPositions();
        // get valences visualization setting
        boolean showValences = RenderingOptionsPanelController.getShowValences();
        
        // dalo by sa ist aj priamo po atomoch ale nezarucovalo by to
        // rovnake poradie
        Map<Chain, Set<Bond>> bonds = getFilteredBonds();
        for (Set<Bond> ch : bonds.values()) {
            for (Bond b : ch) {
                boolean singleBond = b.getArity() <= 1;

                if (showValences) {
                    if (ValencesHelper.isAdditionalValencePresent(b)) {
                        singleBond = false;
                    }
                }

                List<Vertex> vertices = singleBond ? verticesSingleBond : verticesMultiBond;
//                Vertex start = new Vertex(bond.getFirstAtom().getPosition());
//                Vertex end = new Vertex(bond.getSecondAtom().getPosition());
                Vertex start = new Vertex(atomPositions.get(b.getFirstAtom().getId()));
                Vertex end = new Vertex(atomPositions.get(b.getSecondAtom().getId()));
                if (interpolated) {
                    if (singleBond) {
                        vertices.add(start);
                        vertices.add(end);
                    } else {
                        // direction
                        Vector3f dir = new Vector3f(end.x - start.x, end.y - start.y, end.z - start.z);
                        dir.normalize();
                        // double bond width
                        Vector3f width = new Vector3f();
                        width.cross(dir, new Vector3f(0, 0, -1));
                        width.normalize();
                        width.scale(DoubleBondBuffer.WIDTH);
                        // compute fork
                        dir.scale(DoubleBondBuffer.FORK_SCALE);
                        // middle vertices
                        Vertex tl = new Vertex((start.x + width.x) + dir.x, (start.y + width.y) + dir.y, (start.z + width.z) + dir.z);
                        Vertex tr = new Vertex((end.x + width.x) - dir.x, (end.y + width.y) - dir.y, (end.z + width.z) - dir.z);
                        Vertex bl = new Vertex((start.x - width.x) + dir.x, (start.y - width.y) + dir.y, (start.z - width.z) + dir.z);
                        Vertex br = new Vertex((end.x - width.x) - dir.x, (end.y - width.y) - dir.y, (end.z - width.z) - dir.z);
                        // add to mesh
                        vertices.add(start);
                        vertices.add(tl);
                        vertices.add(tr);
                        vertices.add(end);
                        vertices.add(br);
                        vertices.add(bl);
                    }
                } else {
                    if (singleBond) {
                        Vector3f ctr = new Vector3f(start.getPosition());
                        ctr.add(end.getPosition());
                        ctr.scale(0.5f);
                        Vertex center = new Vertex(ctr);
                        vertices.add(start);
                        vertices.add(center);
                        vertices.add(center);
                        vertices.add(end);
                    } else {
                        // direction
                        Vector3f dir = new Vector3f(end.x - start.x, end.y - start.y, end.z - start.z);
                        float center = dir.length() / 2; // store middle distance
                        dir.normalize();
                        // double bond width
                        Vector3f width = new Vector3f();
                        width.cross(dir, new Vector3f(0, 0, -1));
                        width.normalize();
                        width.scale(DoubleBondBuffer.WIDTH);
                        // compute fork
                        dir.normalize();
                        dir.scale(DoubleBondBuffer.FORK_SCALE);
                        // fork vertices
                        Vertex tl = new Vertex((start.x + width.x) + dir.x, (start.y + width.y) + dir.y, (start.z + width.z) + dir.z);
                        Vertex tr = new Vertex((end.x + width.x) - dir.x, (end.y + width.y) - dir.y, (end.z + width.z) - dir.z);
                        Vertex bl = new Vertex((start.x - width.x) + dir.x, (start.y - width.y) + dir.y, (start.z - width.z) + dir.z);
                        Vertex br = new Vertex((end.x - width.x) - dir.x, (end.y - width.y) - dir.y, (end.z - width.z) - dir.z);
                        // compute middle
                        dir.normalize();
                        dir.scale(center);
                        Vertex tm = new Vertex((start.x + width.x) + dir.x, (start.y + width.y) + dir.y, (start.z + width.z) + dir.z);
                        Vertex bm = new Vertex((start.x - width.x) + dir.x, (start.y - width.y) + dir.y, (start.z - width.z) + dir.z);
                        // add to mesh
                        vertices.add(start);
                        vertices.add(tl);
                        vertices.add(tm);
                        vertices.add(tm);
                        vertices.add(tr);
                        vertices.add(end);
                        vertices.add(br);
                        vertices.add(bm);
                        vertices.add(bm);
                        vertices.add(bl);
                    }
                }
            }
        }
        ((DefaultGeomBuffer) geomBuffer).updateVertices(verticesSingleBond, false);
        ((DefaultGeomBuffer) geomBufferMultiBond).updateVertices(verticesMultiBond, false);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer.generateGLBuffers(gl);
        geomBufferMultiBond.generateGLBuffers(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        if (structure.isDynamic() && prevFrames.get(structure) != structure.getCurrentFrame()) {
            updatePositions();
            prevFrames.put(structure, structure.getCurrentFrame());
        }

        if (configuration == null) {
            gl.glLineWidth(1.5f);
        } else {
            gl.glLineWidth(RenderingOptionsPanelController.getLineWidthParam());
        }
        
        prepareRendering(gl, geomBuffer);
        gl.glDrawElements(GL.GL_LINES, geomBuffer.getFacetsCount() * 2, GL.GL_UNSIGNED_INT, 0);

        if (showMultiBond) {
            prepareRendering(gl, geomBufferMultiBond);
            gl.glDrawElements(GL.GL_LINES, geomBufferMultiBond.getFacetsCount() * 2, GL.GL_UNSIGNED_INT, 0);
        }

        geomBuffer.unbind();
    }

    private void removeStructure(Structure structure) {
        List<GeomBuffer> removed = new ArrayList<>();
        removed.add(buffersSingleBondInt.remove(structure));
        removed.add(buffersMultiBondInt.remove(structure));
        removed.add(buffersSingleBondNoInt.remove(structure));
        removed.add(buffersMultiBondNoInt.remove(structure));
        for (GeomBuffer buffer : removed) {
            if (buffer != null) {
                buffer.invalidateGLBuffers();
            }
        }
    }

    @Override
    public void invalidateGeomBuffers() {
        super.invalidateGeomBuffers();
        for (GeomBuffer buffer : buffersSingleBondInt.values()) {
            buffer.invalidateGLBuffers();
        }
        for (GeomBuffer buffer : buffersMultiBondInt.values()) {
            buffer.invalidateGLBuffers();
        }
        for (GeomBuffer buffer : buffersSingleBondNoInt.values()) {
            buffer.invalidateGLBuffers();
        }
        for (GeomBuffer buffer : buffersMultiBondNoInt.values()) {
            buffer.invalidateGLBuffers();
        }
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        removeStructure(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        removeStructure(e.getStructure());
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        removeStructure(structure);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        if (!removedElements.isEmpty()) {
            removeStructure(structure);
        }
    }

    @Override
    public void structureFiltersChanged(Structure structure) {
        removeStructure(structure);
    }
    
}
