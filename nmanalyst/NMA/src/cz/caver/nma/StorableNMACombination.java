/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

/**
 *
 * @author Pierre
 */
import com.caversoft.structure.Structure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import java.util.List;
import java.util.stream.Collectors;
import java.awt.Color;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import org.openide.util.Lookup;

/**
 * Storable counterpart of a {@link NMACombination}.
 */
@WorkspaceType(uuid = "a94080b1-b6ce-4aa9-a876-92951df4ee1b", // ensure a unique UUID
        fieldOrder = {"nmaNumbers", "phases", "color"})
public class StorableNMACombination {

    @XStreamAlias("nmaNumbers")
    public List<Integer> nmaNumbers;

    @XStreamAlias("phases")
    public List<Float> phases;

    @XStreamAlias("color")
    public String color; // Store as hex or RGB string

    public StorableNMACombination() {
        // For deserialization
    }

    // Constructor to convert NMACombination to storable form
    public StorableNMACombination(NMACombination nmaCombination) {
        this.nmaNumbers = nmaCombination.getNmaSet().stream()
                .map(NMA::getNumber)
                .collect(Collectors.toList());
        this.phases = new ArrayList<>(nmaCombination.getPhases());
        this.color = convertColorToString(nmaCombination.getColor());
    }

    // Helper method to convert Color to String
    private String convertColorToString(Color color) {
        return String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
    }

    // Method to convert back to NMACombination (pseudo-code, requires actual NMA retrieval logic)
    public NMACombination toNMACombination(LinkedHashSet<NMA> nmas) {
        if(nmas.isEmpty()){
            return null;
        }
        
        Structure nmasStructure = nmas.iterator().next().getStructure();
        
        Color colorObj = convertStringToColor(this.color);
        NMACombination nmaCombination = new NMACombination(
                Lookup.getDefault().lookup(NMAController.class).generateNMACombinationId(), 
                nmasStructure,
                nmas, colorObj);
        nmaCombination.setPhases(new ArrayList<>(this.phases));
        return nmaCombination;
    }

    // Helper method to convert String to Color
    private Color convertStringToColor(String colorStr) {
        return new Color(
                Integer.valueOf(colorStr.substring(1, 3), 16),
                Integer.valueOf(colorStr.substring(3, 5), 16),
                Integer.valueOf(colorStr.substring(5, 7), 16));
    }
}
