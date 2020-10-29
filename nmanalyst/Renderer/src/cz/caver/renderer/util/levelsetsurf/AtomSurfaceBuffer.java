package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.color.Color;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.AtomColoringManager;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.WeightedAtomList;
import com.caversoft.structure.color.strategy.StructureSurfaceColoringStrategy;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.controller.selection.color.SelectionColorProfile;
import cz.caver.controller.selection.color.SelectionSurfaceColoringStrategy;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.vecmath.Vector3f;

/**
 * This class is a customization of {@link ColoredVertexBuffer} which speeds up
 * coloring using processing in a batch.
 * 
 * @author Matúš
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class AtomSurfaceBuffer extends ColoredVertexBuffer {

    private List<WeightedAtomList> coloringInfo;

    public AtomSurfaceBuffer(Mesh mesh) {
        super(mesh);
    }

    @Override
    public void update(Mesh mesh) {
        coloringInfo = null;
        super.generateFromMesh(mesh);
        invalidateGLBuffers();
    }

    private void prepareColoring(Structure structure) {
        if (coloringInfo == null) {
            coloringInfo = AtomColoringManager.getDefault().generateColoringInfo(structure, vertices);
        }
    }
    
    public void setColors(Structure structure, StructureColorProfile colorProfile) {
        prepareColoring(structure);
        
        List<Color> colors;
        
        ColoringStrategy cs = colorProfile.getColoringStrategy();
        if (cs instanceof StructureSurfaceColoringStrategy) {
            StructureSurfaceColoringStrategy sscs = (StructureSurfaceColoringStrategy) cs;
            colors = sscs.getColors(vertices, this, structure, colorProfile);
        } else {
            // interpolate atom colors
            colors = new ArrayList<>();
            interpolateAtomColors(colorProfile::getColor, colors);
        }
        
        super.setColors(colors);
    }

    public void setColors(StructureSelection selection, SelectionColorProfile colorProfile) {
        prepareColoring(selection.getStructure());
        
        List<Color> colors;
        
        ColoringStrategy cs = colorProfile.getColoringStrategy();
        if (cs instanceof SelectionSurfaceColoringStrategy) {
            SelectionSurfaceColoringStrategy sscs = (SelectionSurfaceColoringStrategy) cs;
            colors = sscs.getColors(vertices, this, selection, colorProfile);
        } else {
            // interpolate atom colors
            colors = new ArrayList<>();
            GlobalSelection gs = selection.getGlobalSelection();
            interpolateAtomColors(a -> colorProfile.getColor(gs, a), colors);
        }
        
        super.setColors(colors);
    }
    
    // TODO this is adapter, move to, e.g., AtomElementSurfaceColoringAdapter or
    // directly to AbstractAtomColoringStrategy
    private void interpolateAtomColors(Function<Atom, Color> colorFn, List<Color> colors) {
        for (WeightedAtomList wal : coloringInfo) {
            Vector3f color = new Vector3f();
            
            if (wal != null) {
                for (int i = 0; i < wal.size(); i++) {
                    Color atomColor = colorFn.apply(wal.getAtom(i));
                    float w = wal.getNormalizedWeight(i);
                    color.x += w * atomColor.getR();
                    color.y += w * atomColor.getG();
                    color.z += w * atomColor.getB();
                }
            }
            
            colors.add(new Color(color));
        }
    }
    
}
