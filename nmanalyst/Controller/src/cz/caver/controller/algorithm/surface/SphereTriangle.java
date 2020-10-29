package cz.caver.controller.algorithm.surface;

/**
 * Class representing a triangle with vertices in atoms.
 */
//trojuhelnik s atomy ve vrcholech
public class SphereTriangle {

    public Sphere[] vertices;
    public SphereEdge[] edges;
    public Sphere probe;
    //public SurfacePatch patch;
    //normala trojuhelniku
    public float[] normal;
    //pro rovinu trojuhelnika
    public float planeD;
    //serazene ID vrcholu, hashcode
    private int minID, midID, maxID, hash;
    //orientace - rozliseni 2 trojuhelniku se stejnymi vrcholy
    private boolean orientation;

    //spoleha na dobrou orientaci hran
    public SphereTriangle(SphereEdge a, SphereEdge b, SphereEdge c, Sphere probe) {
        edges = new SphereEdge[3];
        edges[0] = a;
        edges[1] = b;
        edges[2] = c;
        vertices = new Sphere[3];
        vertices[0] = edges[0].ends[0];
        vertices[1] = edges[0].ends[1];
        vertices[2] = edges[1].ends[1];
        //resi vsechny mozne orientace
        if (vertices[2].equals(vertices[1])) {
            vertices[2] = edges[1].ends[0];
        } else if (vertices[2].equals(vertices[0])) {
            vertices[0] = edges[0].ends[1];
            vertices[1] = edges[0].ends[0];
            vertices[2] = edges[1].ends[0];
        } else if (!vertices[1].equals(edges[1].ends[0])) {
            vertices[0] = edges[0].ends[1];
            vertices[1] = edges[0].ends[0];
        }

        this.probe = probe;

        setIDs();
        setNormalAndOrientation();
    }

    private void setNormalAndOrientation() {
        Sphere a = null, b = null, c = null;

        for (int i = 0; i < 3; i++) {
            if (vertices[i].hashCode() == minID) {
                a = vertices[i];
            }
            if (vertices[i].hashCode() == midID) {
                b = vertices[i];
            }
            if (vertices[i].hashCode() == maxID) {
                c = vertices[i];
            }
        }

        normal = SurfaceLibrary.uncheckedCrossProduct(
                b.getVectorFrom(a),
                c.getVectorFrom(a));
        SurfaceLibrary.uncheckedNormalizeModify(normal);
        float d = SurfaceLibrary.uncheckedGetPlaneD(normal,
                a.getPositionArray());
        orientation = true;
        if (SurfaceLibrary.uncheckedGetPlaneD(normal,
                probe.getPositionArray()) > d) {
            normal = SurfaceLibrary.uncheckedNegate(normal);
            orientation = false;
        }
        if (orientation) {
            ++hash;
        }
        planeD = SurfaceLibrary.uncheckedGetPlaneD(normal, vertices[0].getPositionArray());
    }

    //true pokud 2 trojuhelniky stejne az na orientaci
    public boolean sameVertices(SphereTriangle secondTriangle) {
        return minID == secondTriangle.minID && midID == secondTriangle.midID && maxID == secondTriangle.maxID;
    }

    //pokud alespon 2 vrcholy stejne
    public boolean same2Vertices(SphereTriangle secondTriangle) {
        //lze vyradit minid == maxid - urcite nemaji 2 sousedy
        if (maxID <= secondTriangle.minID || minID >= secondTriangle.maxID) {
            return false;
        }
        int count = 0;
        if (minID == secondTriangle.minID) {
            count++;
        }
        if (minID == secondTriangle.midID) {
            count++;
        }
        if (midID == secondTriangle.minID) {
            count++;
        }
        if (midID == secondTriangle.midID) {
            count++;
        }
        if (midID == secondTriangle.maxID) {
            count++;
        }
        if (maxID == secondTriangle.midID) {
            count++;
        }
        if (maxID == secondTriangle.maxID) {
            count++;
        }
        return count > 1;
    }

    public boolean isNeighbor(SphereTriangle secondTriangle) {
        for (SphereEdge e : edges) {
            if (secondTriangle.equals(e.triangles[0]) || secondTriangle.equals(e.triangles[1])) {
                return true;
            }
        }
        return false;
    }

    private void setIDs() {
        minID = Math.min(vertices[0].hashCode(), vertices[1].hashCode());
        minID = Math.min(vertices[2].hashCode(), minID);
        maxID = Math.max(vertices[0].hashCode(), vertices[1].hashCode());
        maxID = Math.max(vertices[2].hashCode(), maxID);

        for (Sphere v : vertices) {
            if (v.hashCode() < maxID && v.hashCode() > minID) {
                midID = v.hashCode();
            }
        }

        hash = 7;
        hash = 31 * hash + minID;
        hash = 31 * hash + midID;
        hash = 31 * hash + maxID;
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final SphereTriangle other = (SphereTriangle) obj;
        if (this.hash != other.hash) {
            return false;
        }
        if (this.minID != other.minID) {
            return false;
        }
        if (this.midID != other.midID) {
            return false;
        }
        if (this.maxID != other.maxID) {
            return false;
        }
        if (this.orientation != other.orientation) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return String.valueOf(minID) + ' ' + String.valueOf(midID)
                + ' ' + String.valueOf(maxID);
    }
}
