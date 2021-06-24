/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import cz.caver.controller.settings.SettingsController;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.secondary.SecondaryStructureElementPart;
import cz.caver.renderer.buffer.BatchedGeomBuffer;
import cz.caver.renderer.util.ObjLoader;
import java.util.EnumMap;
import org.openide.util.Lookup;

/**
 *
 * @author tomas
 */
public class WaterArrowBuffer extends BatchedGeomBuffer {

    private EnumMap<SecondaryStructureElementPart, Mesh> models;

    public WaterArrowBuffer(int batchSize, SecondaryStructureElementPart part) {
        super(batchSize);

        if (models == null) {
            generateModels();
        }

        generateBatch(models.get(part));
    }

    private void generateModels() {
        models = new EnumMap<>(SecondaryStructureElementPart.class);

        ObjLoader arrowLoader = new ObjLoader("/resources/obj/arrow.obj");
        ObjLoader ribbonLoader = new ObjLoader("/resources/obj/ribbon.obj");
        Mesh arrow = arrowLoader.load();
        Mesh ribbon = ribbonLoader.load();

        for (SecondaryStructureElementPart part : SecondaryStructureElementPart.values()) {
            Mesh mesh;

            if (part == SecondaryStructureElementPart.END) {
                mesh = new Mesh(arrow);
            } else {
                mesh = new Mesh(ribbon);
            }

            SettingsController settings = Lookup.getDefault().lookup(SettingsController.class);

            for (Vertex v : mesh.getVertices()) {
                v.y *= settings.getCartoonStrandWidth();
                float tmp;
                tmp = v.y;
                v.y = v.z;
                v.z = tmp;
                tmp = v.ny;
                v.ny = v.nz;
                v.nz = tmp;
            }
            models.put(part, mesh);
        }
    }
}
