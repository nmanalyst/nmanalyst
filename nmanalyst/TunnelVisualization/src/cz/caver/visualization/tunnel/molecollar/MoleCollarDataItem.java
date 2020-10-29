package cz.caver.visualization.tunnel.molecollar;

import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.visualization.tunnel.aam.AnimoAminoMinerController;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataItem;
import cz.caver.visualization.tunnel.data.AAMMCDataItem;
import java.util.List;
import java.util.Set;
import javax.vecmath.Point2d;
import org.poly2tri.Poly2Tri;
import org.poly2tri.geometry.polygon.Polygon;
import org.poly2tri.geometry.polygon.PolygonPoint;
import org.poly2tri.triangulation.delaunay.DelaunayTriangle;
import cz.caver.visualization.dataitem.interfaces.IAreaDataItem;
import cz.caver.visualization.newAPI.properties.PropertyID;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;

/**
 * The MoleCollar data item, i.e., a representation of a closed curve surrounded
 * by residues.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MoleCollarDataItem extends AAMMCDataItem implements IAreaDataItem {

    /**
     * The list of points defining this contour.
     */
    private final List<Point2d> points;
    /**
     * The contour's area.
     */
    private final double area;
    /**
     * The precomputed radius of an excircle of the contour positioned in [0,0].
     */
    private final float excircleRadius;
    /**
     * The precomputed radius of an incircle of the contour positioned in [0,0].
     */
    private final float incircleRadius;
    /**
     * The set of residues surrounding the tunnel.
     */
    private final Set<TunnelLiningResidueDataItem> residues;

    /**
     * Constructs a new MoleCollar data item from given values.
     *
     * @param tunnel the corresponding tunnel representation
     * @param points the list of points defining the shape of the contour
     * @param radius the precomputed bounding radius of the new contour
     * @param keyframe the corresponding keyframe
     * @param residues the surrounding residues
     * @exception IllegalArgumentException if {@code points} is {@code null}
     * @exception IllegalArgumentException if {@code tunnel} is {@code null}
     * @exception IllegalArgumentException if {@code residues} is {@code null}
     */
    public MoleCollarDataItem(Tunnel tunnel, List<Point2d> points, float incircleRadius, float excircleRadius, int keyframe, Set<TunnelLiningResidueDataItem> residues) throws IllegalArgumentException {
        super(tunnel, keyframe, PropertyID.TIME, PropertyID.AREA);
        this.points = CodeUtils.requireNonNull(points, "points");
        this.excircleRadius = excircleRadius;
        this.incircleRadius = incircleRadius;
        this.residues = CodeUtils.requireNonNull(residues, "residues");

        // Computes the contour area using constrained DT
        PolygonPoint[] polypoints = new PolygonPoint[points.size()];
        int i = 0;
        for (Point2d point : points) {
            polypoints[i] = new PolygonPoint(point.x, point.y);
            i++;
        }
        Polygon poly = new Polygon(polypoints);
        Poly2Tri.triangulate(poly);

        double areal = 0.0;
        for (DelaunayTriangle t : poly.getTriangles()) {
            areal += t.area();
        }
        this.area = areal;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<TunnelLiningResidueDataItem> getResidues() {
        return residues;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getArea() {
        return area;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Tunnel getTunnel() {
        return tunnel;
    }

    /**
     * Returns a radius of an excircle of this contour.
     *
     * @return the radius of an excircle of this contour
     */
    public float getExcircleRadius() {
        return excircleRadius;
    }

    /**
     * Returns a radius of an incircle of this contour.
     *
     * @return the radius of na incircle of this contour
     */
    public float getIncircleRadius() {
        return incircleRadius;
    }

    /**
     * Returns a list of points defining the shape of this contour.
     *
     * @return the list of points defining the shape of this contour.
     */
    public List<Point2d> getPoints() {
        return points;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When this data item is selected or unselected the corresponding data item
     * im AnimoAminoMiner will be also selected or unselected, respectively.
     */
    @Override
    protected void onSelectionChanged() {
        GenericProperty property = PropertyController_OLD.getDefault().getProperty(PropertyID.TIME);
        if (isSelected()) {
            AnimoAminoMinerController.getDefault().getFirstDataset().selectDataItems(property, getPropertyValue(property));
        } else {
            AnimoAminoMinerController.getDefault().getFirstDataset().deselectDataItems(property, getPropertyValue(property));
        }
    }

}
