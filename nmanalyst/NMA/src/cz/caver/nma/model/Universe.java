/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.tertiary.AtomPositions;
import cz.caver.nma.NMAController;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Guest
 *
 * Universe class adapted from MMTK. It is supposedly a base abstract class that
 * defines properties common to all kind of universes. To create universe
 * objects, use one of its subclasses.
 */
public class Universe {

    protected String name = "";
    protected ArrayList<Object> _environment = new ArrayList<>();
    protected int numberOfPoints = 0;
    protected Collection<Structure> _objects_structure;
    protected List<Atom> atoms;
    protected int np = 0;
    protected AtomPositions ap = null;
    private final NMAController nmaController;

    public Universe() throws IncompleteDataException {
        this.atoms = new ArrayList<>();
//        this.configuration = new Configuration(this, new ArrayList<>());
        this._objects_structure = new ArrayList<>();
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

//    public Configuration configuration() throws IncompleteDataException {
//        if ( this.configuration.getDataArray().isEmpty()) {
//            int np = this.numberOfAtoms();
//            List<Vector3f> coordinates = new ArrayList<>(np);
//            IntStream.range(0, np).forEach(
//                n -> {
//                    coordinates.add(new Vector3f());
//                }
//            );
//            Map<Integer, Atom> index_map = new HashMap<>();
//            ArrayList<Atom> redef = new ArrayList<>(np);
//            ArrayList<Integer> free_indices = new ArrayList<>();
//            List<Atom> atom_list = this.atomList();
//            atom_list.stream().forEach((Atom o) -> {
//                if ((atom_list.indexOf(o) == -1) || (atom_list.indexOf(o) >= np)){
//                    redef.add(o);
//                }
//                else {
//                    if (index_map.get(atom_list.indexOf(o)) != null) {
//                        index_map.put(atom_list.indexOf(o), o);
//                    }
//                    else {
//                        redef.add(o);
//                    }
//                }
//            });
//            for (int i=0; i < np; i++) {
//                if (index_map.get(i) == null) {
//                    free_indices.add(i);
//                }
//            }
//            assert free_indices.size() == redef.size(): "free_indices "
//                    + "and redef have different sizes";
//            Iterator<Atom> it1 = redef.iterator();
//            Iterator<Integer> it2 = free_indices.iterator();
//            while(it1.hasNext() && it2.hasNext()) {
//               redef.set((int)it2.next(), redef.get(redef.indexOf(it1.next())));
//            }
//            // At this point a.index runs from 0 to np-1 in the universe.
//            atom_list.stream().forEach((Atom a) -> {
//                if (a.getPosition() == null) {
//                    try {
//                       coordinates.set(a.getSerialNumber(), 
//                               a.getFirstSnapshotPosition());
//                    }
//                    catch (Exception ex) {
//                        System.err.println(ex.getMessage());
//                        coordinates.set(a.getSerialNumber(),new Vector3f());
//                    }
//                } else {
//                        coordinates.set(a.getSerialNumber(), 
//                               a.getPosition());
//                }
//                a.setPosition(coordinates.get(a.getSerialNumber()));
//            });
//            // Define configuration object
//            this.configuration = new Configuration(this, coordinates);
//        }
//        return this.configuration;
//    }
    public List<Vector3f> configuration() {
        if (!this._objects_structure.isEmpty()) {
            this._objects_structure.forEach((structure) -> {
                this.ap = structure.getAtomPositions();
            });
            List<Vector3f> positions = new ArrayList<>(ap.getSnapshot(nmaController.getActiveInitialStructureSnapshotIdByStruct(nmaController.getSelectedStructure())));
            return positions;
        } else {
            List<Vector3f> positions = new ArrayList<>();
            return positions;
        }
    }

    public int numberOfAtoms() {
        int sum = this._objects_structure.stream().mapToInt(Structure::getAtomCount).sum();
        return sum;
    }

    public int getNumberOfPoints() {
        return numberOfPoints;
    }

    public List<Atom> atomList() {
        if (this.atoms.isEmpty()) {
//            this.atoms = Arrays.asList(this.objects);
            List<List<Atom>> listStructAtom = new ArrayList<>();
            this._objects_structure.forEach((Structure st) -> {
                listStructAtom.add(st.getAtoms());
            });
            this.atoms = listStructAtom.stream().flatMap(List::stream).collect(Collectors.toList());
            return this.atoms;
        }
        return this.atoms;
    }

//    public Configuration getConfiguration() {
//        return this.configuration;
//    }
    public AtomPositions getAtomPositions() {
        return this.ap;
    }

    public void addObject(Collection<Structure> structs) {
        structs.forEach((structure) -> {
            this._objects_structure.add(structure);
        });
    }

    public void addObject(Structure struct) {
        this._objects_structure.add(struct);
    }

}
