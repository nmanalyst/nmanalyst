/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.asymmetric.search;

import com.caversoft.structure.primary.Atom;
import java.lang.ProcessBuilder.Redirect.Type;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SearchResult {

    private Atom atom;
    // index of tunnel sphere that was used during the computation
    protected int sphereIndex;
    protected int area;
    protected float distance;

    public SearchResult(Atom atom, int sphereIndex, int area, float distance) {
        this.atom = atom;
        this.sphereIndex = sphereIndex;
        this.area = area;
        this.distance = distance;
    }

    public Atom getAtom() {
        return atom;
    }

    public int getSphereIndex() {
        return sphereIndex;
    }

    public int getArea() {
        return area;
    }

    public float getDepth() {
        return distance;
    }

    public void setDistance(float distance) {
        this.distance = distance;
    }

    public void incrementArea() {
        area++;
    }
}
