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
public class Cylinder implements Primitive{
    
    private Vector3D position;
    private double radius;
    private double length;
    private Material material;
    private double squareRadius;
    private double yMax;
    private double yMin;

    public Vector3D getPosition() {
        return position;
    }

    public void setPosition(Vector3D position) {
        this.position = position;
    }

    public double getRadius() {
        return radius;
    }

    public void setRadius(double radius) {
        this.radius = radius;
    }

    public double getLength() {
        return length;
    }

    public void setLength(double length) {
        this.length = length;
    }

    public Cylinder(Vector3D position, double radius, double length, Material material) {
        this.position = position;
        this.radius = radius;
        this.length = length;
        this.material = material;
        this.squareRadius = radius * radius;
        this.yMax = position.getY() + length/2;
        this.yMin = position.getY() - length/2;
    }

    @Override
    public int hashCode() {
        int hash = 3;
        hash = 17 * hash + Objects.hashCode(this.position);
        hash = 17 * hash + (int) (Double.doubleToLongBits(this.radius) ^ (Double.doubleToLongBits(this.radius) >>> 32));
        hash = 17 * hash + (int) (Double.doubleToLongBits(this.length) ^ (Double.doubleToLongBits(this.length) >>> 32));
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
        final Cylinder other = (Cylinder) obj;
        if (!Objects.equals(this.position, other.position)) {
            return false;
        }
        if (Double.doubleToLongBits(this.radius) != Double.doubleToLongBits(other.radius)) {
            return false;
        }
        if (Double.doubleToLongBits(this.length) != Double.doubleToLongBits(other.length)) {
            return false;
        }
        return true;
    }
    
    

    @Override
    public Intersection findIntersection(Ray ray) {
       
        
        double a = Math.pow(ray.getDirection().getX(),2) + Math.pow(ray.getDirection().getZ(),2);
        double b = 2 * (ray.getOrigin().getX() * ray.getDirection().getX() + ray.getOrigin().getZ()*ray.getDirection().getZ());
        double c = Math.pow(ray.getOrigin().getX(),2) + Math.pow(ray.getOrigin().getZ(),2) - this.squareRadius;
        
        //vypocet diskriminantu
        double t = b*b -4* a * c;

        //pokud je diskriminant zaporny, rovnice nema reseni a paprsek minul kouli
        if (t < 0){
            return null;
        }

        //pokud je diskriminant 0 existuje prave jedno reseni a tudiz i jen jeden prusecik
        if (t == 0){
            //vypocitej prusecik
            double s = (- b) / (2 * a) ;   
            
            if (s<=0){
                return null;
            }
            double y = ray.getOrigin().getY() + s * ray.getDirection().getY();
            
            if (this.yMin < y && y < this.yMax){                
                return new Intersection(s, this);
            }
            return null;
        }

        //pokud je diskriminant vetsi jak 0 mame dve reseni, staci nam vsak pocitat to reseni
        //ktere je blize pocatku paprsku to znamena to s minus
        if (t > 0){
            //vypocitej blizsi prusecik
            
            double s;
            
            double s1 = (- b - Math.sqrt(t)) / (2 * a) ; 
            
            if (s1<=0){
                return null;
            }
            
            double y1 = ray.getOrigin().getY() + s1 * ray.getDirection().getY();
            
           // double s2 = (- b + Math.sqrt(t)) / (2 * a) ;
            
           // if (s2<=0){
           //     return null;
           // }
           // double y2 = ray.getOrigin().getY() + s2 * ray.getDirection().getY();
            
            if (this.yMin < y1 && y1 < this.yMax){
                s = s1;
                
               // if (this.yMin < y2 && y2 < this.yMax){
                    
                 //   if(y2<=y1){
                 //       s = s2;
                 //   }
                }    
                
            //} else {
              //  if (this.yMin < y2 && y2 < this.yMax){                   
               //         s = s2;                     
               //     }
                else {
                return null;
            //}
            }
            
            
            //vytvor nove intersection
            return new Intersection(s, this);
        }
        return null;     
        
    }

    @Override
    public Vector3D calculateNormal(Vector3D point) {
        
        return new Vector3D(point.getX()/this.radius, 0, point.getZ()/this.radius);
    }

    @Override
    public Vector3D getLocation() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public Material getMaterial() {
        return this.material;
    }
    
}
