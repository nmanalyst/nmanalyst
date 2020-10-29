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
public class Sphere implements Primitive{

    //deklarace promennych
    private Vector3D location;
    private double radius;
    private double squareRadius;
    private Material material;
    private Vector3D originToCenter;
    private double squareOtC;
    private double epsilon = 0.0000000000000003;
    
    
    /**
     *Konsturktor, vytvori kouli na dane lokaci, daneho polomeru a materialu
     *@param location   umisteni koule
     *@param radius     polomer koule     
     */
    public Sphere(Vector3D location, double radius, Material material){

        this.location = location;
        this.material = material;
        this.radius = radius;
        this.squareRadius = radius*radius;           
        //System.out.println(squareRadius + location.toString() + originToCenter.toString() + squareOtC);
        ;
        
    }
    
    
    @Override
    public Intersection findIntersection(Ray ray) {
        
//       
//        //sestroj vektor z pocatku paprsku do stredu koule
//        
       this.originToCenter = this.location.minusVector(ray.getOrigin());
//
//        //vypocitej velikost vektoru originToCenter originToCenter na 2
        this.squareOtC = this.originToCenter.dot(this.originToCenter);
//
//        // 1. podminka, pokud je oTc2 mensi jak polomer koule, pocatek lezi v kouli, prusecik neexistuje
//       
//        
        if(this.squareOtC<=this.squareRadius){
            return null;
        }

      
        // vypocitej vzdalenost pocatku paprsku (O) od pruseciku (M) kolmice paprsku prochajici stredem koule a paprskem
        double tOM = this.originToCenter.dot(ray.getDirection());
       
        // 2. podminka, pokud je tca<0 paprsek smeruje od koule a prusecik neexistuje
        if (tOM <0){
            return null;
        }      

        //vypocitej vzdalenost pruseciku (P) od kolmice paprsku prochajici stredem koule (M)
        double tPM = this.squareRadius - this.squareOtC + tOM*tOM;
       // System.out.println("tPM: " + tPM);
        // pokud je tPM < 0, paprsek kouli minul a prusecik neexistuje
        if (tPM <0){
            return null;
        }
        
        

        // pokud je tPM >= 0, paprsek kouli trefil. Vzpocitame vzdalenost pruseciku od pocatku paprsku
        double t = tOM - Math.sqrt(tPM);
        
        if(t<=0){
            return null;
        }
     
        //vytvor novy prusecik
        Intersection intersection = new Intersection(t, this);
        
        
        
        return intersection;
    }

   

    @Override
     /**
     * metoda pro vypocet normaly z daneho bodu na kouli
     * @param point
     * @return normal
     */
     public Vector3D calculateNormal(Vector3D point){

        //vypocet jednotlivych slozek normaly
        double a = (point.getX() - this.location.getX()) / this.radius;
        double b =(point.getY() - this.location.getY()) / this.radius;
        double c =(point.getZ() - this.location.getZ()) / this.radius;

        //vrat vektor predstavujici normalu
        Vector3D normal = new Vector3D(a,b,c);
        normal.normalize();
        return normal;
    }

    @Override
    public Vector3D getLocation() {
        return location;
    }

    @Override
    public Material getMaterial() {
        return this.material;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 43 * hash + Objects.hashCode(this.location);
        hash = 43 * hash + (int) (Double.doubleToLongBits(this.radius) ^ (Double.doubleToLongBits(this.radius) >>> 32));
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
        final Sphere other = (Sphere) obj;
        if (!Objects.equals(this.location, other.location)) {
            return false;
        }
        if (Double.doubleToLongBits(this.radius) != Double.doubleToLongBits(other.radius)) {
            return false;
        }
        return true;
    }
    
    
}
