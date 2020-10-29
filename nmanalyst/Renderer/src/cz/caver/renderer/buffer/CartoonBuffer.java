package cz.caver.renderer.buffer;

import cz.caver.controller.settings.SettingsController;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.secondary.SecondaryStructureElementPart;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import cz.caver.renderer.util.ObjLoader;
import java.util.EnumMap;
import org.openide.util.Lookup;

/**
 * Extension of <code>AbstractGeomBuffers</code> for cartoons.
 */
public class CartoonBuffer extends BatchedGeomBuffer {

    // <editor-fold defaultstate="collapsed" desc="private class ModelBox...">
    private class ModelBox {

        private EnumMap<SecondaryStructureElementPart, Mesh> models =
                new EnumMap<>(SecondaryStructureElementPart.class);

        public void put(SecondaryStructureElementPart part, Mesh mesh) {
            models.put(part, mesh);
        }

        public Mesh get(SecondaryStructureElementPart part) {
            return models.get(part);
        }
    }
    // </editor-fold>
    private static EnumMap<SecondaryStructureTypeFamily, ModelBox> models;

    /**
     * Creates cartoonBuffer filled by structures defined by type parameter. 
     * Geometry of chosen structure will be loaded from corresponding .obj file.
     * 
     * @param batchSize Size of the batch
     * @param type Type of structure to be generated
     * @param part
     */
    public CartoonBuffer(int batchSize, SecondaryStructureTypeFamily type, SecondaryStructureElementPart part) {
        super(batchSize);

        if (models == null) {
            generateModels();
        }

        generateBatch(models.get(type).get(part));
    }

    private void generateModels() {
        models = new EnumMap<>(SecondaryStructureTypeFamily.class);
        
        ObjLoader arrowLoader = new ObjLoader("/resources/obj/arrow.obj");
        ObjLoader ribbonLoader = new ObjLoader("/resources/obj/ribbon.obj");
        ObjLoader coilLoader = new ObjLoader("/resources/obj/coil.obj");
        Mesh arrow = arrowLoader.load();
        Mesh ribbon = ribbonLoader.load();
        Mesh coil = coilLoader.load();

        for (SecondaryStructureTypeFamily type : SecondaryStructureTypeFamily.values()) {
            if(type != SecondaryStructureTypeFamily.UNDEFINED) {
                models.put(type, new ModelBox());
                for (SecondaryStructureElementPart part : SecondaryStructureElementPart.values()) {
                    Mesh mesh = null;

                    switch (type) {
                        case STRAND:
                            if (part == SecondaryStructureElementPart.END) {
                                mesh = new Mesh(arrow);
                            } else {
                                mesh = new Mesh(ribbon);
                            }
                            break;
                        case HELIX:
                            mesh = new Mesh(ribbon);
                            break;

                        case COIL:
                            mesh = new Mesh(coil);
                            break;
                    }
                    
                    SettingsController settings = Lookup.getDefault().lookup(SettingsController.class);

                    // uprava modelov
                    if (type == SecondaryStructureTypeFamily.HELIX) {
                        for (Vertex v : mesh.getVertices()) {
                            v.y *= settings.getCartoonHelixWidth();
                        }
                    }
                    if (type == SecondaryStructureTypeFamily.STRAND) {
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
                    }

                    // starty a konce maju len polovicnu dlzku (okrem strand)
                    if (part == SecondaryStructureElementPart.START && type != SecondaryStructureTypeFamily.STRAND) {
                        for (Vertex v : mesh.getVertices()) {
                            v.x -= 1.0f;
                            v.x /= 2.0f;
                        }
                    }

                    if (part == SecondaryStructureElementPart.END && type != SecondaryStructureTypeFamily.STRAND) {
                        for (Vertex v : mesh.getVertices()) {
                            v.x += 1.0f;
                            v.x /= 2.0f;
                        }
                    }

                    models.get(type).put(part, mesh);
                }
            }
        }
    }
}
