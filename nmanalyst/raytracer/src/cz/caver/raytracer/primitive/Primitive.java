/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */

package cz.caver.raytracer.primitive;

import cz.caver.raytracer.Intersection;
import cz.caver.raytracer.Ray;
import cz.caver.raytracer.utils.Vector3D;

/**
 *
 * @author ferco
 * interface znazoenujici obecny objekt ve svete. Umozni tak na vsech objektech
 * pracovat s potrebnymi metodami
 */
public interface Primitive {

    Intersection findIntersection(Ray ray); 
    Vector3D calculateNormal(Vector3D point);
    Vector3D getLocation();
    Material getMaterial();
    boolean equals(Object obj);
   

}
