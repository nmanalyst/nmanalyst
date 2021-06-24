/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Chain;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author tomas
 */
public abstract class GeneralWaterArrowsStrategy extends StructureRenderingStrategy implements StructureListener, StructureModificationListener {

    protected final Map<Structure, List<CartoonArrowBatch>> batches = new HashMap<>();
//    protected final Map<Structure, Map<Vector3f, CartoonArrowBatch>> batches = new HashMap<>(); 
    protected final Set<Structure> modifiedStructures = new HashSet<>();

    protected final int defaultBatchSize;
    protected CartoonArrowBatch activeBatch;
    protected int batchSize;

    private int lastProcessedKeyframe = -1;

    public static int POSITIONS_PER_ARROW = 100; // How many water positions one arrow consists of, minimum is 5
    List<Color> colorList = new ArrayList<>();

    public GeneralWaterArrowsStrategy(int batchSize) {
        this.batchSize = -1;
        defaultBatchSize = batchSize;
        atomRadiusScale = 0f;

        colorList.add(Color.RED);
        colorList.add(Color.BLUE);
        colorList.add(Color.GREEN);
        colorList.add(Color.BLACK);

        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);

        registerColorable(StructureColoringGroup.CARTOON, ColoringGlobalType.STRUCTURE);
    }

    protected void incrementSingleBatch(GL2GL3 gl, int index, int arrow) {
        incrementBatch(gl, index, index, arrow);
    }

    protected void incrementBatch(GL2GL3 gl, int start, int end, int arrow) {
        for (int i = start; i <= end; i++) {
            if (activeBatch.isFull()) {
                activeBatch.renderBatch(gl);
            }
            activeBatch.incrementCurrentBatchSize(i, arrow);
        }
    }

//    protected void updateBatches(Structure structure) {               
//        Map<WaterMolecule, CartoonArrowBatch> newBatches = new HashMap<>();
//        if (waterTrackingController.getValidWaters() != null) {
//            waterTrackingController.getValidWaters().forEach((water) -> {      
//                CartoonArrowBatch batch = new CartoonArrowBatch(batchSize);
//
//                List<WaterArrowData> allPositions = new ArrayList<>();
//                for (int keyframe = 0; keyframe < WaterTrackingController.KEYFRAME_LIMIT; keyframe++) {
//                    Vector3f position = water.getPosition(keyframe);   
//                    
//                    if (position != null) {           
//                        Color color = getColor(water.getInterval(keyframe));
//                        allPositions.add(new WaterArrowData(position, color));
//                    }
//                }
//
//                batch.preprocess(prepareWaterArrows(allPositions));
//                newBatches.put(water, batch);
//            });
//        }
//        
//        batches.put(structure, newBatches);
//        lastProcessedKeyframe = /*// reduce visual clutter for Freegidizaton project*/0/*update for Freegidization project*/;
//    }
    protected void updateBatches(Structure structure) {
        List<CartoonArrowBatch> newBatches = new ArrayList<>();

        /**
         * *** HERE HARDOCE THE POSITIONS ****
         */
        List<List<Vector3f>> arrows = new ArrayList<>();

        // first arrow
        arrows.add(new ArrayList<>()); // we need several points, minimum is 5 I think
        arrows.get(0).add(new Vector3f(19.8267f, 70.0931f, 76.3878f));
        arrows.get(0).add(new Vector3f(19.7450f, 70.7872f, 75.6501f));
        arrows.get(0).add(new Vector3f(19.6676f, 71.4590f, 74.8912f));
        arrows.get(0).add(new Vector3f(19.5947f, 72.1075f, 74.1114f));
        arrows.get(0).add(new Vector3f(19.5266f, 72.7320f, 73.3127f));
        arrows.get(0).add(new Vector3f(19.4631f, 73.3322f, 72.4949f));
        arrows.get(0).add(new Vector3f(19.4044f, 73.9072f, 71.6585f));
        arrows.get(0).add(new Vector3f(19.3506f, 74.4566f, 70.8055f));
        arrows.get(0).add(new Vector3f(19.3017f, 74.9800f, 69.9358f));
        arrows.get(0).add(new Vector3f(19.2577f, 75.4768f, 69.0504f));
        arrows.get(0).add(new Vector3f(19.2188f, 75.9464f, 68.1502f));
        arrows.get(0).add(new Vector3f(19.1849f, 76.3881f, 67.2356f));
        arrows.get(0).add(new Vector3f(19.1562f, 76.8018f, 66.3086f));
        arrows.get(0).add(new Vector3f(19.1326f, 77.1872f, 65.3692f));
        arrows.get(0).add(new Vector3f(19.1141f, 77.5437f, 64.4185f));
        arrows.get(0).add(new Vector3f(19.1007f, 77.8711f, 63.4575f));
        arrows.get(0).add(new Vector3f(19.0926f, 78.1690f, 62.4871f));
        arrows.get(0).add(new Vector3f(19.0897f, 78.4366f, 61.5078f));
        arrows.get(0).add(new Vector3f(19.0919f, 78.6746f, 60.5217f));
        arrows.get(0).add(new Vector3f(19.0993f, 78.8822f, 59.5288f));
        arrows.get(0).add(new Vector3f(19.1118f, 79.0595f, 58.5303f));
        arrows.get(0).add(new Vector3f(19.1294f, 79.2061f, 57.5271f));
        arrows.get(0).add(new Vector3f(19.1520f, 79.3219f, 56.5204f));
        arrows.get(0).add(new Vector3f(19.1797f, 79.4068f, 55.5109f));
        arrows.get(0).add(new Vector3f(19.2124f, 79.4609f, 54.4998f));
        arrows.get(0).add(new Vector3f(19.2500f, 79.4840f, 53.4879f));
        arrows.get(0).add(new Vector3f(19.2924f, 79.4761f, 52.4764f));
        arrows.get(0).add(new Vector3f(19.3398f, 79.4368f, 51.4658f));
        arrows.get(0).add(new Vector3f(19.3916f, 79.3672f, 50.4579f));
        arrows.get(0).add(new Vector3f(19.4482f, 79.2667f, 49.4530f));
        arrows.get(0).add(new Vector3f(19.5093f, 79.1356f, 48.4522f));
        arrows.get(0).add(new Vector3f(19.5749f, 78.9740f, 47.4566f));
        arrows.get(0).add(new Vector3f(19.6448f, 78.7821f, 46.4669f));
        arrows.get(0).add(new Vector3f(19.7191f, 78.5600f, 45.4842f));
        arrows.get(0).add(new Vector3f(19.7975f, 78.3082f, 44.5095f));
        arrows.get(0).add(new Vector3f(19.8800f, 78.0267f, 43.5435f));
        arrows.get(0).add(new Vector3f(19.9664f, 77.7160f, 42.5873f));
        arrows.get(0).add(new Vector3f(20.0567f, 77.3763f, 41.6417f));
        arrows.get(0).add(new Vector3f(20.1508f, 77.0080f, 40.7076f));
        arrows.get(0).add(new Vector3f(20.2485f, 76.6115f, 39.7859f));
        arrows.get(0).add(new Vector3f(20.3498f, 76.1866f, 38.8775f));
        arrows.get(0).add(new Vector3f(20.4544f, 75.7350f, 37.9832f));
        arrows.get(0).add(new Vector3f(18.8534f, 74.6003f, 38.3694f));

        arrows.add(new ArrayList<>());
        arrows.get(1).add(new Vector3f(75.6218f, -0.6391f, -25.9337f));
        arrows.get(1).add(new Vector3f(75.3712f, 0.3207f, -26.1941f));
        arrows.get(1).add(new Vector3f(75.1123f, 1.2815f, -26.4422f));
        arrows.get(1).add(new Vector3f(74.8403f, 2.2379f, -26.6658f));
        arrows.get(1).add(new Vector3f(74.5576f, 3.1944f, -26.8723f));
        arrows.get(1).add(new Vector3f(74.2648f, 4.1491f, -27.0610f));
        arrows.get(1).add(new Vector3f(73.9639f, 5.1035f, -27.2365f));
        arrows.get(1).add(new Vector3f(73.6511f, 6.0519f, -27.3876f));
        arrows.get(1).add(new Vector3f(73.3303f, 7.0012f, -27.5267f));
        arrows.get(1).add(new Vector3f(72.9978f, 7.9430f, -27.6405f));
        arrows.get(1).add(new Vector3f(72.6573f, 8.8853f, -27.7418f));
        arrows.get(1).add(new Vector3f(72.3077f, 9.8220f, -27.8234f));
        arrows.get(1).add(new Vector3f(71.9482f, 10.7534f, -27.8843f));
        arrows.get(1).add(new Vector3f(71.5778f, 11.6776f, -27.9212f));
        arrows.get(1).add(new Vector3f(71.1998f, 12.6007f, -27.9447f));
        arrows.get(1).add(new Vector3f(70.8154f, 13.5198f, -27.9540f));
        arrows.get(1).add(new Vector3f(70.4246f, 14.4345f, -27.9491f));
        arrows.get(1).add(new Vector3f(70.0242f, 15.3390f, -27.9198f));
        arrows.get(1).add(new Vector3f(69.6148f, 16.2374f, -27.8701f));
        arrows.get(1).add(new Vector3f(69.1972f, 17.1292f, -27.8012f));
        arrows.get(1).add(new Vector3f(68.7736f, 18.0174f, -27.7189f));
        arrows.get(1).add(new Vector3f(68.3417f, 18.8928f, -27.6118f));
        arrows.get(1).add(new Vector3f(67.9035f, 19.7657f, -27.4917f));
        arrows.get(1).add(new Vector3f(67.4578f, 20.6255f, -27.3480f));
        arrows.get(1).add(new Vector3f(67.0060f, 21.4817f, -27.1906f));
        arrows.get(1).add(new Vector3f(66.5485f, 22.3282f, -27.0150f));
        arrows.get(1).add(new Vector3f(66.0850f, 23.1658f, -26.8214f));
        arrows.get(1).add(new Vector3f(65.6146f, 23.9898f, -26.6043f));
        arrows.get(1).add(new Vector3f(65.1387f, 24.8097f, -26.3740f));
        arrows.get(1).add(new Vector3f(64.6581f, 25.6184f, -26.1258f));
        arrows.get(1).add(new Vector3f(64.1724f, 26.4171f, -25.8600f));
        arrows.get(1).add(new Vector3f(63.6818f, 27.2054f, -25.5764f));
        arrows.get(1).add(new Vector3f(63.1860f, 27.9784f, -25.2703f));
        arrows.get(1).add(new Vector3f(62.6854f, 28.7460f, -24.9511f));

        arrows.add(new ArrayList<>());
        arrows.get(2).add(new Vector3f(76.3270f, 34.7594f, 75.8146f));
        arrows.get(2).add(new Vector3f(76.6761f, 33.9199f, 76.2471f));
        arrows.get(2).add(new Vector3f(77.0292f, 33.0736f, 76.6625f));
        arrows.get(2).add(new Vector3f(77.3853f, 32.2221f, 77.0631f));
        arrows.get(2).add(new Vector3f(77.7464f, 31.3615f, 77.4445f));
        arrows.get(2).add(new Vector3f(78.1101f, 30.4973f, 77.8107f));
        arrows.get(2).add(new Vector3f(78.4776f, 29.6263f, 78.1600f));
        arrows.get(2).add(new Vector3f(78.8495f, 28.7477f, 78.4891f));
        arrows.get(2).add(new Vector3f(79.2236f, 27.8662f, 78.8031f));
        arrows.get(2).add(new Vector3f(79.6013f, 26.9788f, 79.0996f));
        arrows.get(2).add(new Vector3f(79.9822f, 26.0865f, 79.3783f));
        arrows.get(2).add(new Vector3f(80.3669f, 25.1878f, 79.6361f));
        arrows.get(2).add(new Vector3f(80.7535f, 24.2873f, 79.8788f));
        arrows.get(2).add(new Vector3f(81.1432f, 23.3818f, 80.1033f));
        arrows.get(2).add(new Vector3f(81.5356f, 22.4725f, 80.3096f));
        arrows.get(2).add(new Vector3f(81.9307f, 21.5597f, 80.4977f));
        arrows.get(2).add(new Vector3f(82.3282f, 20.6437f, 80.6675f));
        arrows.get(2).add(new Vector3f(82.7288f, 19.7231f, 80.8151f));
        arrows.get(2).add(new Vector3f(83.1308f, 18.8023f, 80.9479f));
        arrows.get(2).add(new Vector3f(83.5351f, 17.8782f, 81.0618f));
        arrows.get(2).add(new Vector3f(83.9415f, 16.9519f, 81.1570f));
        arrows.get(2).add(new Vector3f(85.7391f, 17.6925f, 80.6878f));

        arrows.add(new ArrayList<>());
        arrows.get(3).add(new Vector3f(21.1143f, 16.8201f, 43.1155f));
        arrows.get(3).add(new Vector3f(21.2878f, 16.1554f, 43.8380f));
        arrows.get(3).add(new Vector3f(21.4709f, 15.4922f, 44.5596f));
        arrows.get(3).add(new Vector3f(21.6638f, 14.8306f, 45.2801f));
        arrows.get(3).add(new Vector3f(21.8667f, 14.1707f, 45.9995f));
        arrows.get(3).add(new Vector3f(22.0795f, 13.5126f, 46.7178f));
        arrows.get(3).add(new Vector3f(22.3026f, 12.8564f, 47.4346f));
        arrows.get(3).add(new Vector3f(22.5352f, 12.2020f, 48.1503f));
        arrows.get(3).add(new Vector3f(22.7776f, 11.5496f, 48.8647f));
        arrows.get(3).add(new Vector3f(23.0299f, 10.8992f, 49.5776f));
        arrows.get(3).add(new Vector3f(23.2920f, 10.2510f, 50.2890f));
        arrows.get(3).add(new Vector3f(23.5638f, 9.6050f, 50.9989f));
        arrows.get(3).add(new Vector3f(23.8455f, 8.9612f, 51.7072f));
        arrows.get(3).add(new Vector3f(24.1368f, 8.3198f, 52.4138f));
        arrows.get(3).add(new Vector3f(24.4379f, 7.6807f, 53.1187f));
        arrows.get(3).add(new Vector3f(24.7491f, 7.0443f, 53.8218f));
        arrows.get(3).add(new Vector3f(25.0697f, 6.4102f, 54.5231f));
        arrows.get(3).add(new Vector3f(25.3998f, 5.7788f, 55.2226f));
        arrows.get(3).add(new Vector3f(25.7395f, 5.1501f, 55.9201f));
        arrows.get(3).add(new Vector3f(26.0889f, 4.5241f, 56.6156f));
        arrows.get(3).add(new Vector3f(26.4478f, 3.9010f, 57.3091f));
        arrows.get(3).add(new Vector3f(26.8162f, 3.2807f, 58.0004f));
        arrows.get(3).add(new Vector3f(27.1942f, 2.6634f, 58.6895f));
        arrows.get(3).add(new Vector3f(27.5816f, 2.0492f, 59.3765f));
        arrows.get(3).add(new Vector3f(27.9784f, 1.4380f, 60.0611f));
        arrows.get(3).add(new Vector3f(28.3847f, 0.8300f, 60.7434f));
        arrows.get(3).add(new Vector3f(28.8006f, 0.2254f, 61.4232f));
        arrows.get(3).add(new Vector3f(29.2257f, -0.3761f, 62.1006f));
        arrows.get(3).add(new Vector3f(28.7922f, 0.9410f, 63.5419f));

        arrows.forEach((arrow) -> {
            CartoonArrowBatch batch = new CartoonArrowBatch(batchSize);
            List<WaterArrowData> allPositions = new ArrayList<>();
            arrow.forEach((position) -> {
                if (position != null) {
                    allPositions.add(new WaterArrowData(new Vector3f(position.x, position.y, position.z), colorList.get(arrows.indexOf(arrow))));
                }
            });

            batch.preprocess(prepareWaterArrows(allPositions));
            newBatches.add(batch);
        });

        batches.put(structure, newBatches);
        lastProcessedKeyframe = /*// reduce visual clutter for Freegidizaton project*/ 0/*update for Freegidization project*/;
    }

    private Map<Integer, List<WaterArrowData>> prepareWaterArrows(List<WaterArrowData> allPositions) {
        Map<Integer, List<WaterArrowData>> waterArrows = new HashMap<>(); // all arrows of one water molecule, each one with positions of frames      
        int numberOfArrows = allPositions.size() / WaterArrowsCartoonStrategy.POSITIONS_PER_ARROW;
        int remainingPositions = allPositions.size() % WaterArrowsCartoonStrategy.POSITIONS_PER_ARROW;
        boolean remainingArrow = false;
        int startIndex = 0;
        int endIndex;
        List<WaterArrowData> arrowPositions;

        if (remainingPositions > 5) {
            numberOfArrows++;
            remainingArrow = true;
        }

        for (int arrowIndex = 0; arrowIndex < numberOfArrows; arrowIndex++) {
            endIndex = startIndex + WaterArrowsCartoonStrategy.POSITIONS_PER_ARROW;
            if (arrowIndex + 1 == numberOfArrows) {
                if (remainingArrow) {
                    arrowPositions = allPositions.subList(startIndex, startIndex + remainingPositions);
                } else {
                    arrowPositions = allPositions.subList(startIndex, endIndex + remainingPositions);
                }
            } else {
                arrowPositions = allPositions.subList(startIndex, endIndex);
            }
            waterArrows.put(arrowIndex, arrowPositions);
            startIndex = endIndex;
        }
        return waterArrows;
    }

    @Override
    public void structureAdded(StructureEvent e) {
        modifiedStructures.add(e.getStructure());
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        modifiedStructures.remove(e.getStructure());
//        batches.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        modifiedStructures.add(e.getStructure());
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        modifiedStructures.add(structure);
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        if (!removedElements.isEmpty()) {
            for (Chain chain : structure.getChains()) {
                chain.removeSecondaryStructure(/*// reduce visual clutter for Freegidizaton project*/0/*update for Freegidization project*/);
            }
            modifiedStructures.add(structure);
            RenderingRefresher.requestRefresh();
        }
    }

//    protected Color getColor(WaterInterval interval) {
//        Color color = Color.DEFAULT_COLOR;       
//        if (null != interval.getType()) {
//            switch (interval.getType()) {
//                case INSIDE:
//                    color = DefaultColors.LIGAND_INSIDE_PROTEIN;
//                    break;
//                case OUTSIDE:
//                    color = DefaultColors.LIGAND_OUTSIDE_PROTEIN;
//                    break;
//                case ACTIVE:
//                    color = DefaultColors.LIGAND_IN_ACTIVE_SITE;
//                    break;
//                case INVALID_INSIDE:
//                    color = DefaultColors.LIGAND_OUTSIDE_PROTEIN;
//                    break;
//                case TO_ACTIVE:
//                    color = DefaultColors.LIGAND_FROM_SURFACE_TO_ACTIVE_SITE;
//                    break;
//                case FROM_ACTIVE:
//                    color = DefaultColors.LIGAND_FROM_ACTIVE_SITE_TO_SURFACE;
//                    break;
//            }
//        }
//        return color;
//    }
}
