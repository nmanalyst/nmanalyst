/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer.primitive;

import cz.caver.raytracer.Intersection;
import cz.caver.raytracer.Ray;
import cz.caver.raytracer.utils.Vector3D;
import java.util.Objects;

/**
 *
 * @author ferco
 */
public class Triangle implements Primitive{

    //souradnice v prostoru
    private Vector3D vrcholA;
    private Vector3D vrcholB;
    private Vector3D vrcholC;
    private Vector3D normal;
    
    private Material material;
    
    
    //pomocne promenne pro vypocet pruseciku
    
    private double a;
    private double b;
    private double c;
    private double d;
    private double e;
    private double f;

    public Triangle(Vector3D vrcholA, Vector3D vrcholB, Vector3D vrcholC, Material material) {
        this.vrcholA = vrcholA;
        this.vrcholB = vrcholB;
        this.vrcholC = vrcholC;
        this.material = material;        
        
        this.a = vrcholA.getX() - vrcholB.getX();
        this.b = vrcholA.getY() - vrcholB.getY();
        this.c = vrcholA.getZ() - vrcholB.getZ();
        
        this.d = vrcholA.getX() - vrcholC.getX();
        this.e = vrcholA.getY() - vrcholC.getY();
        this.f = vrcholA.getZ() - vrcholC.getZ();
        
        this.normal = this.preCalculateNormal(vrcholA);
        System.out.println(normal);
        
    }
    
    
    
    @Override
    public Intersection findIntersection(Ray ray) {
        
        double g = ray.getDirection().getX();
        double h = ray.getDirection().getY();
        double i = ray.getDirection().getZ();
        
        double j = vrcholA.getX() - ray.getOrigin().getX();
        double k = vrcholA.getY() - ray.getOrigin().getY();
        double l = vrcholA.getZ() - ray.getOrigin().getZ();
        
        
        double beta1 = e*i - h*f;
        double beta2 = g*f - d*i;
        double beta3 = d*h - e*g;
        
        double gama1 = a*k - j*b;
        double gama2 = j*c - a*l;
        double gama3 = b*l - k*c;
        
        double denominator = a*beta1 + b*beta2 + c*beta3;
        
        double beta =   (j*beta1 + k*beta2 + l*beta3)/denominator;
        //System.out.println("beta: " + beta);
        
        if (beta < 0){
            return null;
        }
        
        double gama =   (i*gama1 + h*gama2 + g*gama3)/denominator;
        //System.out.println("gama: " + gama);
        
        if (gama < 0){
            return null;
        }
        
        if (beta + gama > 1.00000000000001){
            return null;
        }
        
        double t =     -(f*gama1 + e*gama2 + d*gama3)/denominator;
        
        if (t<=0){
            return null;
        }
       // System.out.println("t: " + t);
        
        return new Intersection(t, this);
    }

    
    public Vector3D preCalculateNormal(Vector3D point) {
       
        Vector3D normal = (this.vrcholB.minusVector(this.vrcholA)).cross(this.vrcholC.minusVector(this.vrcholA));
        normal.normalize();   
        
        return normal;
    }
    
    @Override
    public Vector3D calculateNormal(Vector3D point) {  
        return this.normal;
    }

    @Override
    public Vector3D getLocation() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public Material getMaterial() {
        return this.material;
    }

    public Vector3D getNormal() {
        return normal;
    }

    public void setNormal(Vector3D normal) {
        this.normal = normal;
    }

    
    @Override
    public int hashCode() {
        int hash = 5;
        hash = 53 * hash + Objects.hashCode(this.vrcholA);
        hash = 53 * hash + Objects.hashCode(this.vrcholB);
        hash = 53 * hash + Objects.hashCode(this.vrcholC);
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
        final Triangle other = (Triangle) obj;
        if (!Objects.equals(this.vrcholA, other.vrcholA)) {
            return false;
        }
        if (!Objects.equals(this.vrcholB, other.vrcholB)) {
            return false;
        }
        if (!Objects.equals(this.vrcholC, other.vrcholC)) {
            return false;
        }
        return true;
    }
    
    
}
