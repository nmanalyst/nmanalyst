package cz.caver.controller.algorithm.loopsubdivision;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.core.math.geometry.utilities.MeshUtilities;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 */
public class LoopSubdivision {

    public List<Vertex> vertices;
    public List<Face> faces;

    private int destLevel  = -1;

    private boolean includeColoringInfo;

    public LoopSubdivision() {
        this(false);
        vertices = new ArrayList<Vertex>();
        faces = new ArrayList<Face>();
    }
    
    public LoopSubdivision(boolean coloringInfo)
    {
        this.includeColoringInfo = coloringInfo;
        vertices = new ArrayList<Vertex>();
        faces = new ArrayList<Face>();
    }

    public LoopSubdivision(List<Vertex> vertices, List<Face> faces, boolean includeColoringInfo) {
        this.vertices = vertices;
        this.faces = faces;
        this.includeColoringInfo = includeColoringInfo;
    }

    /**
     * Applies subdivision of given level on given mesh.
     * 
     * @param mesh Mesh to be processed. (this parameter will be modyfied by this
     * method, there is no return value)
     * @param level Number of steps of the subdivision
     * @param includeColoringInfo True if you are using AtomColoredVertices
     */
    public static void SubdivideMesh(Mesh mesh, int level, boolean includeColoringInfo) {
        if (mesh.getFaces().get(0).neighbours == null || mesh.getFaces().get(0).neighbours[0] == -1) {
            MeshUtilities.fillNeighbours(mesh);
        }
        LoopSubdivision sbd = new LoopSubdivision(mesh.getVertices(), mesh.getFaces(), includeColoringInfo);
        sbd.FireSubdivision(level);
        MeshUtilities.generateNormals(mesh);
    }

    public void FireSubdivision(int _level)
    {
        destLevel = _level-1;
        for(int i=0; i<_level; i++)
        {
            Subdivide(i);
//            Mesh mesh = new Mesh();
//            mesh.setVertices(vertices);
//            mesh.setFaces(faces);
//            mesh = MeshUtilities.removeThinPolygons(mesh,0.05f);
//            this.vertices.clear();
//            vertices.addAll(mesh.getVertices());
//            this.faces.clear();
//            faces.addAll(mesh.getFaces());
//            MeshUtilities.checkNeighbours(mesh);
        }
    }

    /**
     * Every triangle splits into four new indexed as:
     *
     *       * *---*---* *
     *      /3\ \2/1\0/ /3\
     *     *---* *---* *---*
     *    /0\1/2\ \3/ /0\1/2\
     *   *---*---* * *---*---*
     *             *
     *   *---*---* * *---*---*
     *    \2/1\0/ /3\ \2/1\0/
     *     *---* *---* *---*
     *      \3/ /0\1/2\ \3/
     *       * *---*---* *
     *
     *
     *        *v2
     *       /3\
     *   v20*---*v12
     *     /0\1/2\
     *    *---*---*
     *    v0  v01 v1
     *
     *      *
     *   n2/ \n1
     *    *---*
     *     n0
     */
    
    private Vertex createVertex()
    {
        return includeColoringInfo ? new AtomColoredVertex() : new Vertex();
    }

    private void Subdivide(int _actLevel)
    {
        int fsize = faces.size();
        int vsize = vertices.size();
        List<Vertex> newVertices = new ArrayList<Vertex>();
        List<Face> newFaces = new ArrayList<Face>();

        ArrayList<ArrayList<Integer>> vertNeightbours = new ArrayList<ArrayList<Integer>>(vsize);
        for(int i =0;i<vsize;i++)
        {
            vertNeightbours.add(new ArrayList<Integer>(10));
        }

        this.ShittyCloneVertex(newVertices, vertices);

        //vypocitma susedov
        for(int i =0;i<fsize;i++)
        {
            Face f = faces.get(i);
            if(!this.DuplicityCheck(vertNeightbours.get(f.vertices[0]),f.vertices[1]))
                vertNeightbours.get(f.vertices[0]).add(f.vertices[1]);

            if(!this.DuplicityCheck(vertNeightbours.get(f.vertices[0]),f.vertices[2]))
                vertNeightbours.get(f.vertices[0]).add(f.vertices[2]);

            if(!this.DuplicityCheck(vertNeightbours.get(f.vertices[1]),f.vertices[0]))
                vertNeightbours.get(f.vertices[1]).add(f.vertices[0]);

            if(!this.DuplicityCheck(vertNeightbours.get(f.vertices[1]),f.vertices[2]))
                vertNeightbours.get(f.vertices[1]).add(f.vertices[2]);

            if(!this.DuplicityCheck(vertNeightbours.get(f.vertices[2]),f.vertices[0]))
                vertNeightbours.get(f.vertices[2]).add(f.vertices[0]);

            if(!this.DuplicityCheck(vertNeightbours.get(f.vertices[2]),f.vertices[0]))
                vertNeightbours.get(f.vertices[2]).add(f.vertices[1]);


           
        }

        //vypocitame nove vertexy, z povodnych
        float N;
        float S;
        Vector3f sum = new Vector3f();
        for(int i =0;i<vsize;i++)
        {
             N = vertNeightbours.get(i).size();
            if(N == 3)
                S = 0.1875f;
            else
                S = (float) ((1f / N) * ((0.625f) - Math.pow((0.375f) + 0.25f * Math.cos((2f * Math.PI) / N), 2)));

            this.getSum(vertNeightbours.get(i), sum);

            //v newvert mame kopie, prepiseme ich, nech indexy mozu ostat zachovane
            Vertex newOne = newVertices.get(i);
            newOne.x = (1f-N*S)* vertices.get(i).x + S*sum.x;
            newOne.y = (1f-N*S)* vertices.get(i).y + S*sum.y;
            newOne.z = (1f-N*S)* vertices.get(i).z + S*sum.z;
        }

        int IDedge[] = new int[]{-1, -1, -1};

        for(int i =0;i<fsize;i++)
        {
            Face f = faces.get(i);
            
            for (int edge = 0; edge<3; edge++) {
                int neighb = f.neighbours[edge];
                if (neighb < 0) {
                    continue;
                }
                Face _f1 = faces.get(neighb);
                int edge_next = (edge+1)%3;
                int ID1 = this.getOppositeVertID(_f1, f.vertices[edge], f.vertices[edge_next]);//zobereme opposite zo suseda
                int ID2 = this.getOppositeVertID(f, f.vertices[edge], f.vertices[edge_next]);//zoberem opposite zo seba
                //int ID2 = f.vertices[(edge+2)%3];
                
                Vertex A = vertices.get(f.vertices[edge]);
                Vertex B = vertices.get(f.vertices[edge_next]);
                Vertex C = vertices.get(ID1);
                Vertex D = vertices.get(ID2);

                Vertex newOne = createVertex();

                if(neighb < i)//teda uz bol spracovany v tomto loope
                {
                    //IDedge0 = this.getVertexID(newOne,newVertices);
                    int tmpID = this.getSharedEdgeID(faces, f.vertices[edge], f.vertices[edge_next], neighb);
                    if(tmpID == 0)
                        IDedge[edge] = newFaces.get(4*neighb+1).vertices[0] ;
                    else if(tmpID == 1)
                        IDedge[edge] = newFaces.get(4*neighb+2).vertices[0] ;
                    else if(tmpID == 2)
                        IDedge[edge] = newFaces.get(4*neighb+0).vertices[2] ;

                }
                else{
                    IDedge[edge]=-1;
                    newOne.x = (0.375f)*(A.x+B.x) + (0.125f)*(C.x+D.x);
                    newOne.y = (0.375f)*(A.y+B.y) + (0.125f)*(C.y+D.y);
                    newOne.z = (0.375f)*(A.z+B.z) + (0.125f)*(C.z+D.z);
                    //TODO
                    newOne.c0 = (A.c0 + B.c0) * 0.5f;
                    newOne.c1 = (A.c1 + B.c1) * 0.5f;
                    newOne.c2 = (A.c2 + B.c2) * 0.5f;
                    
                    if (includeColoringInfo)
                    {
                        AtomColoredVertex atomColoredVertex = (AtomColoredVertex) newOne;
                        atomColoredVertex.interpolateWeights((AtomColoredVertex)A, (AtomColoredVertex)B, .5f);
                    }
                }
                if(IDedge[edge] == -1)
                {
                    newVertices.add(newOne);
                    IDedge[edge] = newVertices.size()-1;
                }
            }
            
            //edge0
//                Face _f1 = faces.get(f.neighbours[0]);
//                int ID1 = this.getOppositeVertID(_f1, f.vertices[0], f.vertices[1]);//zobereme opposite zo suseda
//                int ID2 = this.getOppositeVertID(f, f.vertices[0], f.vertices[1]);//zoberem opposite zo seba
//
//                Vertex A = vertices.get(f.vertices[0]);
//                Vertex B = vertices.get(f.vertices[1]);
//                Vertex C = vertices.get(ID1);
//                Vertex D = vertices.get(ID2);
//
//                Vertex newOne = createVertex();
//
//                if(f.neighbours[0] < i)//teda uz bol spracovany v tomto loope
//                {
//                    //IDedge0 = this.getVertexID(newOne,newVertices);
//                    int tmpID = this.getSharedEdgeID(faces, f.vertices[0], f.vertices[1], f.neighbours[0]);
//                    if(tmpID == 0)
//                        IDedge0 = newFaces.get(4*f.neighbours[0]+1).vertices[0] ;
//                    else if(tmpID == 1)
//                        IDedge0 = newFaces.get(4*f.neighbours[0]+2).vertices[0] ;
//                    else if(tmpID == 2)
//                        IDedge0 = newFaces.get(4*f.neighbours[0]+0).vertices[2] ;
//
//                }
//                else{
//                    IDedge0=-1;
//                    newOne.x = (0.375f)*(A.x+B.x) + (0.125f)*(C.x+D.x);
//                    newOne.y = (0.375f)*(A.y+B.y) + (0.125f)*(C.y+D.y);
//                    newOne.z = (0.375f)*(A.z+B.z) + (0.125f)*(C.z+D.z);
//                    //TODO
//                    newOne.c0 = (A.c0 + B.c0) * 0.5f;
//                    newOne.c1 = (A.c1 + B.c1) * 0.5f;
//                    newOne.c2 = (A.c2 + B.c2) * 0.5f;
//                    //newOne.id
//                }
//                if(IDedge0 == -1)
//                {
//                    newVertices.add(newOne);
//                    IDedge0 = newVertices.size()-1;
//                }
//
//            //edge1
//                _f1 = faces.get(f.neighbours[1]);
//                ID1 = this.getOppositeVertID(_f1, f.vertices[1], f.vertices[2]);//zobereme opposite zo suseda
//                ID2 = this.getOppositeVertID(f, f.vertices[1], f.vertices[2]);//zoberem opposite zo seba
//
//                A = vertices.get(f.vertices[1]);
//                B = vertices.get(f.vertices[2]);
//                C = vertices.get(ID1);
//                D = vertices.get(ID2);
//
//
//                if(f.neighbours[1] < i)//teda uz bol spracovany v tomto loope
//                {
//                    //IDedge0 = this.getVertexID(newOne,newVertices);
//                    int tmpID = this.getSharedEdgeID(faces, f.vertices[1], f.vertices[2], f.neighbours[1]);
//                    if(tmpID == 0)
//                        IDedge1 = newFaces.get(4*f.neighbours[1]+1).vertices[0] ;
//                    else if(tmpID == 1)
//                        IDedge1 = newFaces.get(4*f.neighbours[1]+2).vertices[0] ;
//                    else if(tmpID == 2)
//                        IDedge1 = newFaces.get(4*f.neighbours[1]+0).vertices[2] ;
//                }
//                else{
//                    newOne = createVertex();
//                    IDedge1=-1;
//                    newOne.x = (0.375f)*(A.x+B.x) + (0.125f)*(C.x+D.x);
//                    newOne.y = (0.375f)*(A.y+B.y) + (0.125f)*(C.y+D.y);
//                    newOne.z = (0.375f)*(A.z+B.z) + (0.125f)*(C.z+D.z);
//
//                    //TODO
//                    newOne.c0 = (A.c0 + B.c0) * 0.5f;
//                    newOne.c1 = (A.c1 + B.c1) * 0.5f;
//                    newOne.c2 = (A.c2 + B.c2) * 0.5f;
//                }
//                if(IDedge1 == -1)
//                {
//                    newVertices.add(newOne);
//                    IDedge1 = newVertices.size()-1;
//                }
//
//            //edge2
//                _f1 = faces.get(f.neighbours[2]);
//                ID1 = this.getOppositeVertID(_f1, f.vertices[2], f.vertices[0]);//zobereme opposite zo suseda
//                ID2 = this.getOppositeVertID(f, f.vertices[2], f.vertices[0]);//zoberem opposite zo seba
//
//                A = vertices.get(f.vertices[2]);
//                B = vertices.get(f.vertices[0]);
//                C = vertices.get(ID1);
//                D = vertices.get(ID2);
//
//                if(f.neighbours[2] < i)//teda uz bol spracovany v tomto loope
//                {
//                    //IDedge0 = this.getVertexID(newOne,newVertices);
//                    int tmpID = this.getSharedEdgeID(faces, f.vertices[2], f.vertices[0], f.neighbours[2]);
//                    if(tmpID == 0)
//                        IDedge2 = newFaces.get(4*f.neighbours[2]+1).vertices[0] ;
//                    else if(tmpID == 1)
//                        IDedge2 = newFaces.get(4*f.neighbours[2]+2).vertices[0] ;
//                    else if(tmpID == 2)
//                        IDedge2 = newFaces.get(4*f.neighbours[2]+0).vertices[2] ;
//                }
//                else{
//                    newOne = createVertex();
//                    IDedge2=-1;
//                    newOne.x = (0.375f)*(A.x+B.x) + (0.125f)*(C.x+D.x);
//                    newOne.y = (0.375f)*(A.y+B.y) + (0.125f)*(C.y+D.y);
//                    newOne.z = (0.375f)*(A.z+B.z) + (0.125f)*(C.z+D.z);
//                    //TODO
//                    newOne.c0 = (A.c0 + B.c0) * 0.5f;
//                    newOne.c1 = (A.c1 + B.c1) * 0.5f;
//                    newOne.c2 = (A.c2 + B.c2) * 0.5f;
//                }
//                if(IDedge2 == -1)
//                {
//                    newVertices.add(newOne);
//                    IDedge2 = newVertices.size()-1;
//                }

          //konecne pridame nove facy
                newFaces.add(new Face(f.vertices[0],IDedge[0],IDedge[2],-1,-1,-1));
                newFaces.add(new Face(IDedge[0],f.vertices[1],IDedge[1],-1,-1,-1));
                newFaces.add(new Face(IDedge[1],f.vertices[2],IDedge[2],-1,-1,-1));
                newFaces.add(new Face(IDedge[0],IDedge[1],IDedge[2],-1,-1,-1));


        }



        this.ShittyCloneVertex(vertices, newVertices);
        this.ShittyCloneFace(faces, newFaces);

        this.GenerateAdjacencyInfo(faces,_actLevel == destLevel);

//        for(int i =0;i<faces.size();i++)//_subdivision.faces.size()
//        {
//            if(faces.get(i).neighbour[0] == -1 || faces.get(i).neighbour[1] == -1 || faces.get(i).neighbour[2] == -1)
//            {
//                System.out.println(i + "->" + faces.get(i).neighbour[0] + ";" + faces.get(i).neighbour[1] + ";" + faces.get(i).neighbour[2]);
//            }
//        }

    }

    public void GenerateAdjacencyInfo(List<Face> _faces,boolean _calcNormals)
    {//optimalizovat
        Vector3f tmp1 = new Vector3f();
        Vector3f tmp2 = new Vector3f();
        Vector3f norm = new Vector3f();

        int fsize = _faces.size();
        if (_calcNormals) {
            for(int i =0;i<fsize ;i++) {
                Face f1 = _faces.get(i);
                tmp1.sub(vertices.get(f1.vertices[0]).getPosition(),vertices.get(f1.vertices[1]).getPosition());
                tmp2.sub(vertices.get(f1.vertices[0]).getPosition(),vertices.get(f1.vertices[2]).getPosition());
                norm.cross(tmp1, tmp2);
                norm.normalize();

                vertices.get(f1.vertices[0]).nx += norm.x;
                vertices.get(f1.vertices[1]).nx += norm.x;
                vertices.get(f1.vertices[2]).nx += norm.x;

                vertices.get(f1.vertices[0]).ny += norm.y;
                vertices.get(f1.vertices[1]).ny += norm.y;
                vertices.get(f1.vertices[2]).ny += norm.y;

                vertices.get(f1.vertices[0]).nz += norm.z;
                vertices.get(f1.vertices[1]).nz += norm.z;
                vertices.get(f1.vertices[2]).nz += norm.z;
            }
            Vertex tmp;
            int vsize = vertices.size();
            for(int i =0;i< vsize;i++)
            {
                tmp = vertices.get(i);
                norm.x = tmp.nx;
                norm.y = tmp.ny;
                norm.z = tmp.nz;

                norm.normalize();

                tmp.nx = norm.x;
                tmp.ny = norm.y;
                tmp.nz = norm.z;
            }
        } else {
            for(int i =0;i<fsize ;i++) {
                Face f1 = _faces.get(i);
                if(!(f1.neighbours[0] == -1 || f1.neighbours[1] == -1 || f1.neighbours[2] == -1))continue;

                for(int j=0;j<fsize;j++)
                {
                    if(i==j)continue;

                    Face f2 = _faces.get(j);
                    if(this.IsSharingEdge(f2, f1.vertices[0], f1.vertices[1]))
                    {
                        f1.neighbours[0] = j;
                    }else if(this.IsSharingEdge(f2, f1.vertices[1], f1.vertices[2]))
                    {
                        f1.neighbours[1] = j;
                    }else    if(this.IsSharingEdge(f2, f1.vertices[0], f1.vertices[2]))
                    {
                        f1.neighbours[2] = j;
                    }
                }
            }
        }
    }

    private boolean IsSharingEdge(Face _f,int _id1,int _id2)
    {
//        boolean oneOK = false,twoOK = false;
//        for(int i =0;i<3;i++)
//        {
//            if(_f.v[i] == _id1) //if(vertices.get(_f.v[i]).IsSameEx(vertices.get(_id1), 0.0001f))
//               oneOK=true;
//
//            if(_f.v[i] == _id2) //if(vertices.get(_f.v[i]).IsSameEx(vertices.get(_id2), 0.0001f))
//                twoOK=true;
//        }
//        return (oneOK && twoOK);
        boolean oneOK = (_f.vertices[0] == _id1);
        oneOK = oneOK ||(_f.vertices[1] == _id1);
        oneOK = oneOK ||(_f.vertices[2] == _id1);
        boolean twoOK = (_f.vertices[0] == _id2);
        twoOK = twoOK ||(_f.vertices[1] == _id2);
        twoOK = twoOK ||(_f.vertices[2] == _id2);
        return oneOK && twoOK;
    }

    private void getSum(ArrayList<Integer> _neights,Vector3f _out)
    {
        _out.x=0;_out.y=0;_out.z=0;
        for(int i =0;i<_neights.size();i++)
        {
            Vertex v = vertices.get(_neights.get(i));
            _out.x += v.x;
            _out.y += v.y;
            _out.z += v.z;
        }
    }

    private int getOppositeVertID(Face _f,int id1,int id2)
    {
        boolean results[] = {false,false,false};

        if(_f.vertices[0] == id1)results[0]=true;
        if(_f.vertices[1] == id1)results[1]=true;
        if(_f.vertices[2] == id1)results[2]=true;

        if(_f.vertices[0] == id2)results[0]=true;
        if(_f.vertices[1] == id2)results[1]=true;
        if(_f.vertices[2] == id2)results[2]=true;

        for(int i =0;i<3;i++)
        {
            if(results[i] == false)
                return _f.vertices[i];
        }

        return -1;
    }
    private boolean DuplicityCheck(ArrayList<Integer> _dest, int _number)
    {
        for(int i =0;i<_dest.size();i++)
        {
            if(_dest.get(i) == _number)
            {
                return true;
            }
        }
        return false;
    }

    private void ShittyCloneFace(List<Face> dest,List<Face>src)
    {
        dest.clear();
        //dest.setSize(src.size());

        for(int i =0;i<src.size();i++)
        {
            Face f = src.get(i);
            dest.add(new Face(f.vertices[0],f.vertices[1],f.vertices[2],f.neighbours[0],f.neighbours[1],f.neighbours[2]));
        }
    }
    private void ShittyCloneVertex(List<Vertex> dest,List<Vertex>src)
    {
        dest.clear();
        //dest.setSize(src.size());
        Vertex tmp;
        for(int i =0;i<src.size();i++)
        {
            Vertex f = src.get(i);
            tmp = includeColoringInfo ? new AtomColoredVertex((AtomColoredVertex)f) : new Vertex(f);
            tmp.c0 = f.c0;
            tmp.c1 = f.c1;
            tmp.c2 = f.c2;
            dest.add(tmp);
        }
    }

    public int getVertexID(Vertex _one)
    {
        for(int i =0;i<vertices.size();i++)
        {
            Vertex v = vertices.get(i);
            if(_one.isSameEx(v))
            {
                return i;
            }
        }
        return -1;
    }

    public int getVertexID(Vertex _one,List<Vertex> _newVertices)
    {
        for(int i =0;i<_newVertices.size();i++)
        {
            Vertex v = _newVertices.get(i);
            if(_one.isSameEx(v))
            {
                return i;
            }
        }
        return -1;
    }

    private int getSharedEdgeID(List<Face> _originalFaces, int edge1ID,int edge2ID, int neightbourID)
    {
        //for(int i = 0;i<3;i++)
        //{
            Face f = _originalFaces.get(neightbourID);
            //if(f.v[0] == _vertexID )
        Vertex one = vertices.get(f.vertices[0]);
        Vertex two = vertices.get(f.vertices[1]);
        Vertex three = vertices.get(f.vertices[2]);
        int oneRes = -1,twoRes = -1;
        if(f.vertices[0] == edge1ID)oneRes = 0;
        if(f.vertices[1] == edge1ID)oneRes = 1;
        if(f.vertices[2] == edge1ID) oneRes = 2;

        if(f.vertices[0] == edge2ID)twoRes = 0;
        if(f.vertices[1] == edge2ID)twoRes = 1;
        if(f.vertices[2] == edge2ID) twoRes = 2;

        if((oneRes == 0 && twoRes == 1) || (oneRes == 1 && twoRes ==0))
        {//edgePoint[3*i+j] = vertices.size()-1;
            return 0;
        }
        else if((oneRes == 1 && twoRes == 2) || (oneRes == 2 && twoRes ==1))
        {//edgePoint[3*i+j] = vertices.size()-1;
            return 1;
        }
        else if((oneRes == 2 && twoRes == 0) || (oneRes == 0 && twoRes ==2))
        {//edgePoint[3*i+j] = vertices.size()-1;
            return 2;
        }

        return -1;
        //}
    }
}
