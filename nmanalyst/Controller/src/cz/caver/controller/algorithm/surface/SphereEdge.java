package cz.caver.controller.algorithm.surface;

/**
 * Class representing the edge between two atoms.
 */
//hrana - usecka mezi 2 atomy
//TODO: nebude vhodne ukladat informace o rovine sondy apod.?
public class SphereEdge {

    public Sphere[] ends;
    public SphereTriangle[] triangles;
    //public SurfacePatch patch;
    //2 id pro ulozeni do kolekci
    private int minID, maxID, hash;
    private boolean isDegenerated = false;
    //je hrana volna? kvuli jinemu porovnavani volnych hran
    private boolean free = false;

    public SphereEdge(Sphere a, Sphere b) {
        ends = new Sphere[2];
        ends[0] = a;
        ends[1] = b;
        triangles = new SphereTriangle[2];
        setIDs();
    }

    public void setFree(boolean free) {
        this.free = free;
        if (free) {
            triangles[0] = triangles[1] = null;
        }
    }

    public boolean isFree() {
        return free;
    }

    public void setDegenerated(boolean isDegenerated) {
        this.isDegenerated = isDegenerated;
    }

    private void setIDs() {
        minID = Math.min(ends[0].hashCode(), ends[1].hashCode());
        maxID = Math.max(ends[0].hashCode(), ends[1].hashCode());

        hash = 7;
        hash = 31 * hash + minID;
        hash = 31 * hash + maxID;
    }

    //prida trojuhelnik
    public void addTriangle(SphereTriangle t) {
        if (triangles[0] == null) {
            triangles[0] = t;
        } else if (triangles[1] == null && !triangles[0].equals(t)) {
            triangles[1] = t;
        }
    }

    //ma prirazeny oba trojuhelniky
    public boolean fullTriangles() {
        return (triangles[1] != null);
    }

    //nema zadny
    public boolean emptyTriangles() {
        return (triangles[0] == null);
    }

    //zjisti, zda hrana neobsahuje jine trojuhelniky nez a,b
    //TODO: neotestovano
    public boolean canHaveTriangles(SphereTriangle a, SphereTriangle b) {
        if (triangles[0] == null) {
            return true;
        } else if (triangles[1] == null) {
            return triangles[0].equals(a) || triangles[0].equals(b);
        } else if (this.triangles[0].equals(a)
                && this.triangles[1].equals(b)) {
            return true;
        } else if (this.triangles[0].equals(b)
                && this.triangles[1].equals(a)) {
            return true;
        }
        return false;
    }

    //zjisti, zda hrana obsahuje trojuhelnik
    public boolean hasTriangle(SphereTriangle t) {
        if (triangles[0] == null) {
            return false;
        }
        if (triangles[0].equals(t)) {
            return true;
        }
        if (triangles[1] == null) {
            return false;
        }
        if (triangles[1].equals(t)) {
            return true;
        }
        return false;
    }

    //maji hrany stejne vrcholy?
    public boolean sameEnds(SphereEdge e) {
        return minID == e.minID && maxID == e.maxID;
    }

    //vymeni trojuhelnik za trojuhelnik
    public void replaceTriangle(SphereTriangle oldTriangle, SphereTriangle newTriangle) {
        if (triangles[0] != null && triangles[0].equals(oldTriangle)) {
            triangles[0] = newTriangle;
        } else if (triangles[1] != null && triangles[1].equals(oldTriangle)) {
            triangles[1] = newTriangle;
        }
        if (triangles[0] == null && triangles[1] != null) {
            triangles[0] = triangles[1];
            triangles[1] = null;
        } else if (triangles[0] == null || triangles[0].equals(triangles[1])) {
            setFree(true);
        }
    }

    //vrati druhy trojuhelnik nez ten zadany
    public SphereTriangle otherTriangle(SphereTriangle triangle) {
        if (triangles[0] != null && triangles[0].equals(triangle)) {
            return triangles[1];
        } else if (triangles[1] != null && triangles[1].equals(triangle)) {
            return triangles[0];
        }
        return null;
    }

    @Override
    public int hashCode() {
        return hash;
    }

    //pokud nemaji stejne trojuhelniky, nejsou stejne
    //pokud nektera hrana nema vsechny trojuhelniky, hrany jsou stejne...
    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final SphereEdge other = (SphereEdge) obj;
        if (this.hash != other.hash) {
            return false;
        }
        if (this.minID != other.minID) {
            return false;
        }
        if (this.maxID != other.maxID) {
            return false;
        }
        if (this.free && other.free) {
            return true;
        }
        if (!this.fullTriangles() || !other.fullTriangles()) {
            //TODO: jeste zrejme vylepsit...
            if (!this.emptyTriangles() && other.fullTriangles()) {
                if (this.triangles[0].equals(other.triangles[0]) || this.triangles[0].equals(other.triangles[1])) {
                    return true;
                } else {
                    return false;
                }
            } else if (!other.emptyTriangles() && this.fullTriangles()) {
                if (other.triangles[0].equals(this.triangles[0]) || other.triangles[0].equals(this.triangles[1])) {
                    return true;
                } else {
                    return false;
                }
            }

            //return true;
            return false;
        }
        if (this.triangles[0].equals(other.triangles[0])
                && this.triangles[1].equals(other.triangles[1])) {
            return true;
        }
        if (this.triangles[0].equals(other.triangles[1])
                && this.triangles[1].equals(other.triangles[0])) {
            return true;
        }
        return false;
    }

    @Override
    public String toString() {
        return String.valueOf(minID) + ' ' + String.valueOf(maxID);
    }
}
