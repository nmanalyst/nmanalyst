package com.caversoft.caverapi.caver2.importexport;

import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.caver2.triangulations.Tetrahedron;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Class represents export into the .obj file format. Such files may be viewed
 * via external 3D graphics modeler SW.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class OBJExporter extends Exporter {
    
    private int written = 0;            // number of written vertices
    private int primitivesCount = 0;    // number of exported primitives
    private static String _sep = " "; // "\\ "
    private int slices = 4;
    private String material = "mat";
    
    /**
     * 
     * @param filename
     * @throws FileNotFoundException 
     */
    public OBJExporter(String filename) throws FileNotFoundException {
        super(filename);
    }
    
    /**
     * Sets the material of the primitive.
     * @param material 
     */
    public void setMaterial(String material) {
        this.material = material;
    }

    /**
     * Number of slices of a sphere. Some kind of LOD parameter.
     * @param slices 
     */
    public void setSlices(int slices) {
        this.slices = slices;
    }
        
   
    
    /**
     * Exports static channels from the result obtained using 
     * ChannelComputation.compute() method.
     * @param res 
     */
    public void exportStaticTunnel(TunnelResult res) {
        for (int i = 0; i < res.getTunnelCount(); i++) {
            Tunnel group = res.getTunnel(i);
            
        }
    }
    
    /**
     * Exports static channel.
     * @param channel Channel being exported.
     */
    public void exportStaticTunnel(TunnelSnapshot channel) {        
        for (int a = 0; a < channel.getSphereCount(); a++) {
            Vector4f sphere = channel.getSphere(a);                
            exportSphere(new Vector3f(sphere.x, sphere.y, sphere.z), sphere.w, slices );
        }                
    }
    
    /**
     * Exports all atoms from the molecule.
     * @param m Molecule being exported.
     */
    public void exportMolecule(Chain m) {
        for (Atom a : m.getAtoms()) { 
            exportSphere(a.getPosition(), 1.4f, slices);
        }
    }
    
    /**
     * Exports tetrahedra.
     * @param list List of tetrahedra.
     * @param m Molecule from which all tetrahedra were computed.
     */
    public void exportTetra(List<Tetrahedron> list, Chain m)
    {
        for (int i = 0; i < list.size(); i++) {
            Tetrahedron t = list.get(i);


        stream.println("#");
        stream.println("# object tetra" + primitivesCount);
        stream.println("#");
        stream.println();

        for(int j = 0; j < 4; j++ )
        {
            Atom a = m.getAtom(t.getVertex(j));

            stream.println("v " + a.getPosition().x + " " + a.getPosition().y + " " + a.getPosition().z);
        }

        stream.println();

        int i1 = written + 1;
        int i2 = written + 2;
        int i3 = written + 3;
        int i4 = written + 4;

        stream.println("g tetra" + primitivesCount);

        if(i < list.size() - 1) {
            Tetrahedron tt = list.get(i+1);

            if(!isSharedFace(tt, t.getVertex(0), t.getVertex(1), t.getVertex(2)))
                stream.println("f " + i1 + _sep + i2 + _sep + i3 + _sep);

            if(!isSharedFace(tt, t.getVertex(2), t.getVertex(2), t.getVertex(3)))
                stream.println("f " + i3 + _sep + i2 + _sep + i4 + _sep);

            if(!isSharedFace(tt, t.getVertex(3), t.getVertex(1), t.getVertex(0)))
                stream.println("f " + i4 + _sep + i2 + _sep + i1 + _sep);

            if(!isSharedFace(tt, t.getVertex(0), t.getVertex(2), t.getVertex(3)))
                stream.println("f " + i1 + _sep + i3 + _sep + i4 + _sep);

        }else {
            stream.println("f " + i1 + _sep + i2 + _sep + i3 + _sep);
            stream.println("f " + i3 + _sep + i2 + _sep + i4 + _sep);
            stream.println("f " + i4 + _sep + i2 + _sep + i1 + _sep);
            stream.println("f " + i1 + _sep + i3 + _sep + i4 + _sep);
        }

        stream.println();

        written += 4;

        primitivesCount++;


        }
        //exportTetra(list.get(i), m);
    }

    /**
     * 
     * @param tetra
     * @param v1
     * @param v2
     * @param v3
     * @return 
     */
    private boolean isSharedFace(Tetrahedron tetra, int v1, int v2, int v3)
    {
        return tetra.containsVertex(v1) && tetra.containsVertex(v2) && tetra.containsVertex(v3);
    }
    
    /**
     * 
     * @param v1
     * @param v2
     * @return 
     */
    private float distance(Vector3f v1, Vector3f v2) {
        return (float)Math.sqrt(v1.x * v2.x + v1.y * v2.y + v1.z * v2.z);
    }
    
    /**
     * 
     * @param v
     * @return 
     */
    private float size(Vector3f v) {
        return distance(v, v);
    }
    
    /**
     * 
     * @param v
     * @return 
     */
    private Vector3f normalize(Vector3f v) {
        Vector3f res = new Vector3f();
        
        float size = size(v);
        res.x = (v.x / size);
        res.y = (v.y / size);
        res.z = (v.z / size);
        
        return res;
    }
    
    /**
     * 
     * @param v1
     * @param v2
     * @return 
     */
    private Vector3f minus(Vector3f v1, Vector3f v2) {
        return new Vector3f(v1.x - v2.x, v1.y - v2.y, v1.z - v2.z);
    }
    
    /**
     * 
     * @param v1
     * @param v2
     * @return 
     */
    private float dot(Vector3f v1, Vector3f v2) {
        return 0;
    }
    
    /**
     * 
     * @param v1
     * @param v2
     * @return 
     */
    private Vector3f cross(Vector3f v1, Vector3f v2) {
        return new Vector3f();
    }
    
    /**
     * 
     * @param start
     * @param end
     */
    public void exportLine(Vector3f start, Vector3f end)
    {
        exportLine(start, end, 6, 0.1f, false);
    }

    /**
     * 
     * @param start
     * @param end
     * @param sides
     * @param radius
     */
    public void exportLine(Vector3f start, Vector3f end, int sides, float radius, boolean cap)
    {
        exportLine(start, end, sides, radius, radius, cap);
    }

    /**
     *
     * @param start
     * @param end
     * @param sides
     * @param startRadius
     * @param endRadius
     * @param cap
     */
    public void exportLine(Vector3f start, Vector3f end, int sides, float startRadius, float endRadius, boolean cap)
    {
        stream.println("#");
        stream.println("# object cylinder" + primitivesCount);
        stream.println("#");
        stream.println();

        float[] sine = new float[sides];
        float[] cosine = new float[sides];

        for (int i = 0; i < sides; i++)
        {
            sine[i] = (float)Math.sin(i * 2.0 * Math.PI/sides);
            cosine[i] = (float)Math.cos(i * 2.0 * Math.PI/sides);
        }

        Vector3f[] vert = new Vector3f[2 * sides + (cap ? 2 : 0)];
        List<int[]> index = new ArrayList<int[]>();

        float dist = distance(start, end);

        if(cap)
        {
            vert[2*sides] = new Vector3f(0.0f, 0.0f, 0.0f);
            vert[2*sides+1] = new Vector3f(0.0f, dist, 0.0f);
        }

        // nageneruji vrcholy
        for (int i = 0; i < sides; i++)
        {
            vert[i] = new Vector3f(startRadius * cosine[i], 0.0f, startRadius *sine[i]);
            vert[i + sides] = new Vector3f(endRadius * cosine[i], dist, endRadius *sine[i]);

            if(cap)
            {
                // spodni podstava
                int[] p1 = new int[3];
                p1[0] = (i+1) % sides;
                p1[1] = 2*sides;
                p1[2] = i;
                index.add(p1);

                // horni podstava
                int[] p2 = new int[3];
                p2[0] = (i + sides);
                p2[1] = 2*sides + 1;
                p2[2] = (i + 1) % sides + sides;
                index.add(p2);
            }

            // steny
            int[] s = new int[4];
            s[0] = i;
            s[1] = i + sides;
            s[2] = (i + 1) % sides + sides;
            s[3] = (i + 1) % sides;
            index.add(s);
        }

        // orotuji vrcholy
        Vector3f dirActual = minus(end, start);
        Vector3f dirCone = new Vector3f(0.f,1.f,0.f);

        Vector3f norm1 = normalize(dirActual);
        Vector3f norm2 = normalize(dirCone); 

        float dirdot = dot(norm1,norm2);
        float angle = (float) Math.acos(dirdot) ;
        //float angleDeg = angle / 3.14f * 180;

        Vector3f rotAxis = cross(dirActual,dirCone);
        rotAxis.normalize();

        float x = rotAxis.x;
        float y = rotAxis.y;
        float z = rotAxis.z;

        float c = (float)Math.cos(angle);
        float s = (float)Math.sin(angle);

        float C = 1-c;

        float xs = x*s;
        float ys = y*s;
        float zs = z*s;
        float xC = x*C;
        float yC = y*C;
        float zC = z*C;
        float xyC = x*yC;
        float yzC = y*zC;
        float zxC = z*xC;

        float mat00 = x*xC+c;
        float mat01 = xyC-zs;
        float mat02 = zxC+ys;

        float mat10 = xyC+zs;
        float mat11 = y*yC+c;
        float mat12 = yzC-xs;

        float mat20 = zxC-ys;
        float mat21 = yzC+xs;
        float mat22 = z*zC+c;


        try{
            for(int i = 0; i < vert.length; i++)
            {
                Vector3f v = vert[i];
                if(Math.abs(angle) > 0.01)
                    v = multByMatrix(mat00, mat01, mat02, mat10, mat11, mat12, mat20, mat21, mat22);

                v.add(start);

                stream.println("v " + v.x + " " + v.y + " " + v.z);
            }


            stream.println();

            stream.println("g cylinder" + primitivesCount);

            int baseWritten = written;

            for(int[] a : index)
            {
                int i1 = baseWritten + (a[0] + 1);
                int i2 = baseWritten + (a[1] + 1);
                int i3 = baseWritten + (a[2] + 1);

                if(a.length == 3)
                {
                    stream.println("f " + i1 + " " + i2 + " " + i3);
                }
                else{
                    int i4 = baseWritten + (a[3] + 1);

                    stream.println("f " + i1 + " " + i2 + " " + i3 + " " + i4);
                }


            }

            written += 2 * sides + (cap ? 2 : 0);

            stream.println();

            primitivesCount++;

        }catch(Exception e)
        {
            System.out.println("cylinder: " + e.toString());
        }
    }
    
    /**
     * 
     * @param sphere
     * @param slices
     * @param material 
     */
    private void exportSphere(Vector3f position, float radius, int slices)
    {
        List<int[]> indices = new ArrayList<int[]>();
        Vector3f[] vertices = new Vector3f[(slices - 2) * slices + 2];
        
        int i,j;
	double r,x,y,z;

        // vegeneruji vrcholy
        for (i = 1; i < (slices-1); i++)
	{
            for (j = 0; j < slices; j++)
            {
                y = 1.0f - (double)i / (slices - 1) * 2.0;
                r = Math.sin (Math.acos(y));  //radius of the row
                x = r * Math.sin((double)j / ((double)slices) * Math.PI * 2.0);

                z = r * Math.cos((double)j / ((double)slices) * Math.PI * 2.0);

                vertices[(i-1)*slices+j] = new Vector3f((float)x, (float)y, (float)z);
            }
	}

        // vrchni a spodni vrcholy
	vertices[(slices - 2) * slices] = new Vector3f(0.0f, 1.0f, 0.0f);
	vertices[(slices - 2) * slices + 1] = new Vector3f(0.0f, -1.0f, 0.0f);

        for(i = 0; i < vertices.length; i++) {
            vertices[i] = new Vector3f(vertices[i].x * radius + position.x,
                                       vertices[i].y * radius + position.y,
                                       vertices[i].z * radius + position.z);
            //vertices[i].add(center);
        }
        
        // vybuduji polygony
        for (i = 1; i < (slices-2); i++)
	{
            for (j = 0; j < (slices-1); j++)
            {
                int[] buff = new int[4];
                buff[0] = (i-1) * slices + j;
                buff[1] = (i) * slices + j;
                buff[2] = (i) * slices + j + 1;
                buff[3] = (i-1) * slices + j + 1;

                indices.add(buff);
            }

            
            int[] buff = new int[4];
            buff[0] = (i) * slices + j;
            buff[1] = (i) * slices;
            buff[2] = (i-1) * slices;
            buff[3] = (i-1) * slices + slices - 1;

            indices.add(buff);
	}

        //The triangles to the highest and deepest vertices:
	for (j = 0; j < (slices - 1); j++)
	{
            int[] buff = new int[3];
            buff[0] = j;
            buff[1] = j + 1;
            buff[2] = (slices - 2) * slices;

            indices.add(buff);
	}

        int[] buff = new int[3];
        buff[0] = j;
        buff[1] = 0;
        buff[2] = (slices - 2) * slices;

        indices.add(buff);

	for (j = 0; j < (slices - 1); j++)
	{
            buff = new int[3];
            buff[0] = (slices - 3) * slices + j;
            buff[1] = (slices - 2) * slices + 1;
            buff[2] = (slices - 3) * slices + j + 1;

            indices.add(buff);
	}

        buff = new int[3];
        buff[0] = (slices - 3) * slices + j;
        buff[1] = (slices - 2) * slices + 1;
        buff[2] = (slices - 3) * slices;

        indices.add(buff);

        // vypisu vrcholy
        stream.println("#");
        stream.println("# object sphere" + primitivesCount);
        stream.println("#");
        stream.println();

        if (!material.equalsIgnoreCase(""))
            stream.println("usemtl " + material);

        for(i = 0; i < vertices.length; i++)
            stream.println("v " + vertices[i].x + " " + vertices[i].y + " " + vertices[i].z);

        stream.println();
        stream.println("g sphere" + primitivesCount);

        // vypisu indexy
        for(i = 0; i < indices.size(); i++)
        {
            int[] ar = indices.get(i);

            stream.print("f ");
            for(j = 0; j < ar.length; j++)
            {
                stream.print((written + ar[j] + 1) + " ");
            }
            stream.println();
            //p.println("f " + (written + indices.get(i) + 1) + " " + (written + indices.get(i + 1) + 1) + " " + (written + indices.get(i + 2) + 1));
        }

        written += vertices.length;

        stream.println();

        primitivesCount++;
    }

    /**
     * 
     */
    public void exportSphere(Vector3f center)
    {
        exportSphere(center, 0.2f, 8);
    }
    
    /**
     * 
     * @param mat00
     * @param mat01
     * @param mat02
     * @param mat10
     * @param mat11
     * @param mat12
     * @param mat20
     * @param mat21
     * @param mat22
     * @return 
     */
    private Vector3f multByMatrix(float mat00, float mat01, float mat02, float mat10, float mat11, float mat12, float mat20, float mat21, float mat22) {
        return new Vector3f();
    }
    
    /**
     *
     * @param ref
     * @param base
     * @param size
     */
    public void exportBox(Vector3f ref, float size)
    {
        stream.println("#");
        stream.println("# object box" + primitivesCount);
        stream.println("#");
        stream.println();

        float base = written;
        
        float x = ref.x;
        float y = ref.y;
        float z = ref.z;

        float di = size / 2; // posun od vrcholu je o polovinu delky hrany

        // spodek
        float v1x = x+di;
        float v1y = y-di;
        float v1z = z-di;

        float v2x = x-di;
        float v2y = y-di;
        float v2z = z-di;

        float v3x = x-di;
        float v3y = y-di;
        float v3z = z+di;

        float v4x = x+di;
        float v4y = y-di;
        float v4z = z+di;

        // vrsek
        float u1x = x+di;
        float u1y = y+di;
        float u1z = z-di;

        float u2x = x-di;
        float u2y = y+di;
        float u2z = z-di;

        float u3x = x-di;
        float u3y = y+di;
        float u3z = z+di;

        float u4x = x+di;
        float u4y = y+di;
        float u4z = z+di;


        // vrcholy boxiku
        stream.println("v " + v1x + " "+ v1y + " "+ v1z );
        stream.println("v " + v2x + " "+ v2y + " "+ v2z );
        stream.println("v " + v3x + " "+ v3y + " "+ v3z );
        stream.println("v " + v4x + " "+ v4y + " "+ v4z );
        stream.println("v " + u1x + " "+ u1y + " "+ u1z );
        stream.println("v " + u2x + " "+ u2y + " "+ u2z );
        stream.println("v " + u3x + " "+ u3y + " "+ u3z );
        stream.println("v " + u4x + " "+ u4y + " "+ u4z );


        stream.println("g box" + primitivesCount);

//        System.out.println("f " + (base+1) + "// " + (base+2) + "// " + (base+3) + "// " + (base+4) + "// ");
//        System.out.println("f " + (base+5) + "// " + (base+8) + "// " + (base+7) + "// " + (base+6) + "// ");
//
//        System.out.println("f " + (base+2) + "// " + (base+1) + "// " + (base+5) + "// " + (base+6) + "// ");
//        System.out.println("f " + (base+3) + "// " + (base+2) + "// " + (base+6) + "// " + (base+7) + "// ");
//        System.out.println("f " + (base+4) + "// " + (base+3) + "// " + (base+7) + "// " + (base+8) + "// ");
//        System.out.println("f " + (base+1) + "// " + (base+4) + "// " + (base+8) + "// " + (base+5) + "// ");

        stream.println("f " + (base+4) + _sep + (base+3) + _sep + (base+2) + _sep + (base+1) + _sep);
        stream.println("f " + (base+6) + _sep + (base+7) + _sep + (base+8) + _sep + (base+5) + _sep);

        stream.println("f " + (base+6) + _sep + (base+5) + _sep + (base+1) + _sep + (base+2) + _sep);
        stream.println("f " + (base+7) + _sep + (base+6) + _sep + (base+2) + _sep + (base+3) + _sep);
        stream.println("f " + (base+8) + _sep + (base+7) + _sep + (base+3) + _sep + (base+4) + _sep);
        stream.println("f " + (base+5) + _sep + (base+8) + _sep + (base+4) + _sep + (base+1) + _sep);

        primitivesCount++;
   }
}
