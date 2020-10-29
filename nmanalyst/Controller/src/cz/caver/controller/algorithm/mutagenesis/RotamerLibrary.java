package cz.caver.controller.algorithm.mutagenesis;

import java.util.ArrayList;
import java.util.EnumMap;

/**
 * Class representing Rotamer library.
 * 
 * @author Sovik Stepan <author09@nmanalyst.invalid>
 */
public class RotamerLibrary {
    
    /**
     * Type of library.
     */
    private RotamerLibraryType libraryType;
    /**
     * Name of library: dependency[author'year].
     */
    private String libraryName;
    /**
     * Rotamer library.
     */
    private EnumMap<RotamerType, ArrayList<Rotamer>> library;
    
    public RotamerLibrary(String nameOfLibrary, RotamerLibraryType rotamerLibraryType) {
        this.libraryName = nameOfLibrary;
        this.libraryType = rotamerLibraryType;
        library = new EnumMap<>(RotamerType.class);
    }

    /**
     * @return True if library is backbone dependent, false otherwise
     */
    public boolean isBackboneDependent() {
        return libraryType == RotamerLibraryType.BACKBONE_DEPENDENT;
    }
    
    public String getNameOfLibrary() {
        return libraryName;
    }
       
    /**
     * Inserts rotamer to library.
     * 
     * @param rotamer Rotamer to insert to library
     */
    public void insertRotamer(Rotamer rotamer) {
        if (!library.containsKey(rotamer.getRotamerType())) {
            library.put(rotamer.getRotamerType(), new ArrayList<Rotamer>());
        } else {
            library.get(rotamer.getRotamerType()).add(rotamer);
        }
    }
    
    /**
     * Gets all rotamers of specified rotamer type from library.
     * 
     * @param rotamerType Given rotamer type (eg. PHE, TYR etc.)
     * @return All rotamers from library for given rotamer type
     */
    public ArrayList<Rotamer> getRotamersOf(RotamerType rotamerType) {
        return library.get(rotamerType);
    }
    
    /**
     * @param rotamerType Given rotamer type
     * @return True if library contains given rotamer type, false otherwise
     */
    public boolean contains(RotamerType rotamerType) {
        return library.containsKey(rotamerType);
    }
}
