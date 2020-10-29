package cz.caver.renderer.strategy.deprecated;

import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * 
 * @author Filip Volner <author12@nmanalyst.invalid>
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class BindingSiteSurfaceStrategy extends StructureRenderingStrategy implements StructureListener {

    Map<Structure, List<SphereSurfaceStrategy>> surfaces = new HashMap<>();

    int subdivision;
    int smoothness;
    float probeSize;

    public BindingSiteSurfaceStrategy(int subdivision, int smoothness, float probeSize) {
        this.subdivision = subdivision;
        this.smoothness = smoothness;
        this.probeSize = probeSize;
        
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        structureController.addStructureListener(this);
    }

    @Override
    public void setStructure(RenderableStructure renderableStructure) {
        this.structure = renderableStructure.getStructure();

        if (this.surfaces.containsKey(structure)) {
            return;
        }
        List<SphereSurfaceStrategy> structureSurfaces = getSurfaceStrategiesForSites();

        if (structureSurfaces.isEmpty()) {
            return;
        }
        if (surfaces.containsKey(structure)) {
            List<SphereSurfaceStrategy> s = surfaces.get(structure);
            s = structureSurfaces;
        } else {
            surfaces.put(structure, structureSurfaces);
        }
    }

    private List<SphereSurfaceStrategy> getSurfaceStrategiesForSites() {
        List<SphereSurfaceStrategy> structureSurfaces = new ArrayList<>();
        SiteController sc = Lookup.getDefault().lookup(SiteController.class);
        for (Site site : sc.getSites(this.structure)) {
            SphereSurfaceStrategy surfaceStrategyForSite = getSurfaceStrategyForSite(site);
            if(surfaceStrategyForSite != null) {
                structureSurfaces.add(surfaceStrategyForSite);
            }
        }
        return structureSurfaces;
    }
    
    

    private SphereSurfaceStrategy getSurfaceStrategyForSite(Site site) {
        List<Vector4f> pointsList;
        if (site.getSource() != SiteSource.FPOCKET) {
            return null;
        }

        pointsList = getPointsForSite(site);

        if (pointsList.isEmpty()) {
            return null;
        }

        SphereSurfaceStrategy sphereSurfaceStrategy = new SphereSurfaceStrategy(subdivision, smoothness, probeSize);
        sphereSurfaceStrategy.computeSurface(pointsList);

        return sphereSurfaceStrategy;
    }
    
    private List<Vector4f> getPointsForSite(Site site) {
        List<Vector4f> pointsList = new ArrayList<>();
        pointsList.addAll(getPointsForAtoms(site.getAtoms()));
        for (Residue residue : site.getResidues()) {
            pointsList.addAll(getPointsForAtoms(residue.getAtoms()));
        }
        return pointsList;
    }

    private List<Vector4f> getPointsForAtoms(List<Atom> atoms) {
        List<Vector4f> pointsList = new ArrayList<>();
        for (Atom atom : atoms) {
            Vector3f atomPosition = atom.getPosition();
            pointsList.add(new Vector4f(atomPosition.x, atomPosition.y, atomPosition.z, atom.getType().getVDWRadius()));
        }
        return pointsList;
    }

    @Override
    public void render(GL2GL3 gl) {
        if(!surfaces.containsKey(structure)) {
            return;
        }
        
        for (SphereSurfaceStrategy s : surfaces.get(structure)) {
            s.render(gl);
        }
    }

    @Override
    public void structureAdded(StructureEvent e) {
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        this.surfaces.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        this.surfaces.remove(e.getStructure());
    }
}
