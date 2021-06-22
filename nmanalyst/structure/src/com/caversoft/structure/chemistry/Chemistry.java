package com.caversoft.structure.chemistry;

import com.caversoft.log.Log;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.secondary.SecondaryStructureType;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.openide.modules.Modules;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Represents set of known data about chemical elements, residues, chains and
 * sites.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public final class Chemistry {

    private static Log log = new Log(Chemistry.class);

    private static final String RESOURCES = "/"
            + Modules.getDefault().ownerOf(Chemistry.class).getCodeNameBase().replace('.', '/')
            + "/resources/chemistry/";

    /**
     * Atom types.
     */
    private static Map<String, AtomType> atomTypesByIdentifier;
    private static Map<Integer, AtomType> atomTypesByAtomicNumber;
    /**
     * Residue types.
     */
    private static Map<String, ResidueType> residueTypesByIdentifier;
    private static Map<Integer, ResidueType> residueTypesById;
    /**
     * Secondary structure types.
     */
    private static Map<String, SecondaryStructureType> secondaryStructureTypesIdentifierMap;
    private static Map<Integer, SecondaryStructureType> secondaryStructureTypesIdMap;
    /**
     * Elements' VDW radii. Indices correspond to atomic numbers.
     */
    private static float[] atomElementVDWRadii;
    /**
     * Elements' covalent radii. Indices correspond to atomic numbers.
     */
    private static float[] atomElementCovalentRadii;
    /**
     * Residue partial charges standard N-terminus (chain start).
     */
    private static Map<String, Float> NTerminus;
    /**
     * Residue partial charges standard C-terminus (chain end).
     */
    private static Map<String, Float> CTerminus;
    /**
     * Residue hydrogen bonds angles.
     */
    private static Map<String, Float> hydrogenBondAngles;
    /**
     * Residue chi angle counts.
     */
    private static Map<String, Integer> chiAngleCounts;
    /**
     * Residue multiple bonds.
     */
    private static Map<Integer, List<String[]>> multipleBonds;

    static {
        atomTypesByIdentifier = new HashMap<>();
        atomTypesByAtomicNumber = new HashMap<>();
        residueTypesByIdentifier = new HashMap<>();
        residueTypesById = new HashMap<>();
        secondaryStructureTypesIdentifierMap = new HashMap<>();
        secondaryStructureTypesIdMap = new HashMap<>();

        NTerminus = new HashMap<>();
        CTerminus = new HashMap<>();

        hydrogenBondAngles = new HashMap<>();
        chiAngleCounts = new HashMap<>();
        multipleBonds = new HashMap<>();

        // all data model elemets' data is loaded from xml files, arrays and containers are prepared
        loadData();
        loadAtomRadii();
    }

    private static void loadData() {
        // variables for atom element parsing purpose
        byte atomicNumber = 0;
        float covalentRadius = 0, vdwRadius = 0;
        String atomIdentifier = null, atomName = null;
        float r, g, b;
        float electronegativity = 0;
        byte valenceElectrons = 0;

        // variables for parsing residue types
        int residueId = 0;
        ResidueType.Type residueType = ResidueType.Type.AMINO_ACID_BASE_20;
        int aminoAcidId;
        String residueIdentifier = null, residueName = null;
        String residueShortcut = "X";
        float residueHydropathy = 0, residueHydrophobicity = 0;
        String residueDonors = "", residueAcceptors = "";
        ResidueType.Charge residueCharge = ResidueType.Charge.NEUTRAL;

        // variables for parsing secondary structure types
        int ssId = 0;
        String ssIdentifier = null;

        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        try {
            // using factory to get an instance of document builder
            DocumentBuilder db = dbf.newDocumentBuilder();
            // parse documents using builder to get DOM representation of the XML files
            Document atomTypesDocument = db.parse(resourceAsStream("atomTypes.xml"));
            Document atomCovalentRadiiDocument = db.parse(resourceAsStream("atomCovalentRadii.xml"));
            Document atomVDWRadiiDocument = db.parse(resourceAsStream("atomVDWRadii.xml"));
            Document residueTypesDocument = db.parse(resourceAsStream("residueTypes.xml"));
            Document ssTypesDocument = db.parse(resourceAsStream("secondaryStructureTypes.xml"));
            Document residuePartialChargesDocument = db.parse(resourceAsStream("residuePartialCharges.xml"));
            Document forceFieldBondAnglesDocument = db.parse(resourceAsStream("forceFieldBondAngles.xml"));
            Document multipleBondsDocument = db.parse(resourceAsStream("aminoAcidBonds.xml"));
            Document chiAngleCountsDocument = db.parse(resourceAsStream("dihedralChiAngles.xml"));
            // get the documents' root element
            Element elementTypesRoot = atomTypesDocument.getDocumentElement();
            Element elementCovalentRadiiRoot = atomCovalentRadiiDocument.getDocumentElement();
            Element elementVDWRadiiRoot = atomVDWRadiiDocument.getDocumentElement();
            Element residueTypesRoot = residueTypesDocument.getDocumentElement();
            Element ssTypesRoot = ssTypesDocument.getDocumentElement();
            Element residuePartialChargesRoot = residuePartialChargesDocument.getDocumentElement();
            Element forceFieldBondAnglesRoot = forceFieldBondAnglesDocument.getDocumentElement();
            Element multipleBondsRoot = multipleBondsDocument.getDocumentElement();
            Element chiAngleCountsRoot = chiAngleCountsDocument.getDocumentElement();
            // create nodelists of given elements
            NodeList elementTypesNodeList = elementTypesRoot.getElementsByTagName("atom");
            NodeList elementCovalentRadiiNodeList = elementCovalentRadiiRoot.getElementsByTagName("covalent");
            NodeList elementVDWRadiiNodeList = elementVDWRadiiRoot.getElementsByTagName("vdw");
            NodeList residueTypesNodeList = residueTypesRoot.getElementsByTagName("residue");
            NodeList ssTypesNodeList = ssTypesRoot.getElementsByTagName("ss");
            NodeList residuePartialChargesNodeList = residuePartialChargesRoot.getElementsByTagName("residue");
            NodeList NTerminusPartialChargesNodeList = residuePartialChargesRoot.getElementsByTagName("nterminus");
            NodeList CTerminusPartialChargesNodeList = residuePartialChargesRoot.getElementsByTagName("cterminus");
            NodeList forceFieldBondAnglesNodeList = forceFieldBondAnglesRoot.getElementsByTagName("angle");
            NodeList multipleBondsNodeList = multipleBondsRoot.getElementsByTagName("aminoAcid");
            NodeList chiAngleCountsNodeList = chiAngleCountsRoot.getElementsByTagName("chi");

            if ((elementTypesNodeList != null && elementTypesNodeList.getLength() > 0)
                    && (elementCovalentRadiiNodeList != null && elementCovalentRadiiNodeList.getLength() > 0)
                    && (elementVDWRadiiNodeList != null && elementVDWRadiiNodeList.getLength() > 0)
                    && (residueTypesNodeList != null && residueTypesNodeList.getLength() > 0)
                    && (ssTypesNodeList != null && ssTypesNodeList.getLength() > 0)
                    && (residuePartialChargesNodeList != null && residuePartialChargesNodeList.getLength() > 0)
                    && (forceFieldBondAnglesNodeList != null && forceFieldBondAnglesNodeList.getLength() > 0)
                    && (multipleBondsNodeList != null && multipleBondsNodeList.getLength() > 0)
                    && (chiAngleCountsNodeList != null && chiAngleCountsNodeList.getLength() > 0)) {
                for (int i = 0; i < elementTypesNodeList.getLength(); i++) {
                    // get single elements
                    Element el1 = (Element) elementTypesNodeList.item(i);
                    Element el2 = (Element) elementCovalentRadiiNodeList.item(i);
                    Element el3 = (Element) elementVDWRadiiNodeList.item(i);

                    // get atom elements' attributes
                    if (el1.getNodeName().equals("atom")) {
                        atomIdentifier = el1.getAttribute("identifier");
                        atomName = el1.getAttribute("name");
                        atomicNumber = Byte.parseByte(el1.getAttribute("number"));
                        electronegativity = Float.parseFloat(el1.getAttribute("electronegativity"));
                        valenceElectrons = Byte.parseByte(el1.getAttribute("valenceElectrons"));

                    }
                    if (el2.getNodeName().equals("covalent")) {
                        covalentRadius = Float.parseFloat(el2.getAttribute("radius"));
                    }
                    if (el3.getNodeName().equals("vdw")) {
                        vdwRadius = Float.parseFloat(el3.getAttribute("radius"));
                    }
                    // create new element type and add it to collection
                    AtomType aet = new AtomType(atomicNumber, atomIdentifier, atomName, vdwRadius, covalentRadius, electronegativity, valenceElectrons);
                    addAtomType(aet);
                }

                for (int i = 0; i < residueTypesNodeList.getLength(); i++) {
                    Element el1 = (Element) residueTypesNodeList.item(i);
                    if (el1.getNodeName().equals("residue")) {
                        residueId = Integer.parseInt(el1.getAttribute("id"));
                        residueType = parseResidueType(el1);
                        residueIdentifier = el1.getAttribute("identifier");
                        residueShortcut = el1.getAttribute("shortcut");
                        residueName = el1.getAttribute("name");
                        residueHydropathy = Float.parseFloat(el1.getAttribute("hydropathy"));
                        residueHydrophobicity = Float.parseFloat(el1.getAttribute("hydrophobicity"));
                        residueDonors = el1.getAttribute("donors");
                        residueAcceptors = el1.getAttribute("acceptors");
                        residueCharge = parseResidueCharge(el1);
                    }

                    List<String> residueDonorsList = Collections.emptyList();
                    List<String> residueAcceptorsList = Collections.emptyList();
                    if (!residueDonors.isEmpty()) {
                        residueDonorsList = Arrays.asList(residueDonors.split(","));
                    }
                    if (!residueAcceptors.isEmpty()) {
                        residueAcceptorsList = Arrays.asList(residueAcceptors.split(","));
                    }

                    // create new residue type and add it to collection
                    ResidueType rt = new ResidueType(residueId, residueType, residueIdentifier, residueShortcut, residueName,
                            residueHydropathy, residueHydrophobicity, residueDonorsList, residueAcceptorsList, residueCharge);
                    residueTypesByIdentifier.put(residueIdentifier, rt);
                    residueTypesById.put(residueId, rt);
                }

                for (int i = 0; i < residuePartialChargesNodeList.getLength(); i++) {
                    Element residue = (Element) residuePartialChargesNodeList.item(i);
                    Map<String, Float> partialCharges = new HashMap<>();
                    NodeList residueAtomChargesNodeList = residue.getElementsByTagName("atom");
                    for (int j = 0; j < residueAtomChargesNodeList.getLength(); j++) {
                        Element atom = (Element) residueAtomChargesNodeList.item(j);
                        partialCharges.put(atom.getAttribute("name"), Float.parseFloat(atom.getAttribute("charge")));
                    }
                    getResidueType(residue.getAttribute("identifier")).setPartialCharges(partialCharges);
                }

                Element nterm = (Element) NTerminusPartialChargesNodeList.item(0);
                NodeList ntermAtomNodeList = nterm.getElementsByTagName("atom");
                for (int i = 0; i < ntermAtomNodeList.getLength(); i++) {
                    Element atom = (Element) ntermAtomNodeList.item(i);
                    NTerminus.put(atom.getAttribute("name"), Float.parseFloat(atom.getAttribute("charge")));
                }

                Element cterm = (Element) CTerminusPartialChargesNodeList.item(0);
                NodeList ctermAtomNodeList = cterm.getElementsByTagName("atom");
                for (int i = 0; i < ctermAtomNodeList.getLength(); i++) {
                    Element atom = (Element) ctermAtomNodeList.item(i);
                    CTerminus.put(atom.getAttribute("name"), Float.parseFloat(atom.getAttribute("charge")));
                }

                for (int i = 0; i < forceFieldBondAnglesNodeList.getLength(); i++) {
                    Element angle = (Element) forceFieldBondAnglesNodeList.item(i);
                    hydrogenBondAngles.put(angle.getAttribute("location"), Float.parseFloat(angle.getAttribute("angle")));
                }

                for (int i = 0; i < chiAngleCountsNodeList.getLength(); i++) {
                    Element count = (Element) chiAngleCountsNodeList.item(i);
                    chiAngleCounts.put(count.getAttribute("residue"), Integer.parseInt(count.getAttribute("count")));
                }

                for (int i = 0; i < ssTypesNodeList.getLength(); i++) {
                    Element el1 = (Element) ssTypesNodeList.item(i);
                    if (el1.getNodeName().equals("ss")) {
                        ssId = Integer.parseInt(el1.getAttribute("id"));
                        ssIdentifier = el1.getAttribute("name");
                    }
                    SecondaryStructureType sst = new SecondaryStructureType(ssId, ssIdentifier);
                    secondaryStructureTypesIdentifierMap.put(ssIdentifier, sst);
                    secondaryStructureTypesIdMap.put(ssId, sst);
                }

                for (int i = 0; i < multipleBondsNodeList.getLength(); i++) {
                    List<String[]> bonds = new LinkedList<>();
                    Element aminoAcid = (Element) multipleBondsNodeList.item(i);
                    aminoAcidId = Integer.parseInt(aminoAcid.getAttribute("id"));
                    NodeList aminoAcidsNodeList = aminoAcid.getElementsByTagName("bond");
                    for (int j = 0; j < aminoAcidsNodeList.getLength(); j++) {
                        Element bond = (Element) aminoAcidsNodeList.item(j);
                        NodeList bondsNodeList = bond.getElementsByTagName("atom");
                        Element atom1 = (Element) bondsNodeList.item(0);
                        Element atom2 = (Element) bondsNodeList.item(1);
                        String[] bondingAtoms = {atom1.getAttribute("name"), atom2.getAttribute("name"), bond.getAttribute("arity")};
                        bonds.add(bondingAtoms);
                    }
                    multipleBonds.put(aminoAcidId, bonds);
                }
            }
        } catch (ParserConfigurationException | SAXException | IOException ex) {
            log.error(ex);
        }
    }

    private static InputStream resourceAsStream(String name) {
        return Chemistry.class.getResourceAsStream(RESOURCES + name);
    }

    private static ResidueType.Type parseResidueType(Element residueType) {
        String type = residueType.getAttribute("type");
        switch (type) {
            case "aa_20":
                return ResidueType.Type.AMINO_ACID_BASE_20;
            case "aa_ext":
                return ResidueType.Type.AMINO_ACID_EXTRA;
            case "nb":
                return ResidueType.Type.NUCLEOBASE;
            case "sol":
                return ResidueType.Type.SOLVENT;
            case "lig":
                return ResidueType.Type.LIGAND;
            default:
                log.warn("Found uknown residue type: " + type + ". Residue will be considered as ligand");
                return ResidueType.Type.LIGAND;
        }
    }

    private static ResidueType.Charge parseResidueCharge(Element residueType) {
        if (residueType.hasAttribute("charge")) {
            String charge = residueType.getAttribute("charge");
            switch (charge) {
                case "+":
                    return ResidueType.Charge.POSITIVE;
                case "-":
                    return ResidueType.Charge.NEGATIVE;
                default:
                    log.warn("Found uknown charge: " + charge + ". Residue will be considered as ligand");
                    return ResidueType.Charge.NEUTRAL;
            }
        } else {
            return ResidueType.Charge.NEUTRAL;
        }
    }

    /**
     * Arrays of atom VDW and covalent radii are prepared.
     */
    private static void loadAtomRadii() {
        // index of the item in array corresponds to its atomic number
        atomElementVDWRadii = new float[atomTypesByAtomicNumber.keySet().size() + 1];
        // so the first position in atomicRadii is unused
        for (byte b = 1; b < atomElementVDWRadii.length; b++) {
            atomElementVDWRadii[b] = getAtomType(b).getVDWRadius();
        }
        // index of the item in array corresponds to its atomic number
        atomElementCovalentRadii = new float[atomTypesByAtomicNumber.keySet().size() + 1];
        // so the first position in atomicRadii is unused
        for (byte b = 1; b < atomElementCovalentRadii.length; b++) {
            atomElementCovalentRadii[b] = getAtomType(b).getCovalentRadius();
        }
    }

    /**
     * Returns atom's element VDW radius.
     *
     * @param atom atom
     *
     * @return VDW radius of given atom's element
     */
    public static float getElementVDWRadius(Atom atom) {
        if (atom.getCustomRadius() == null) {
            return atomElementVDWRadii[atom.getElement()];
        } else {
            return atom.getCustomRadius();
        }
    }

    /**
     * Returns atom's element covalent radus.
     *
     * @param atom
     *
     * @return covalent radius of given atom's element.
     */
    public static float getElementCovalentRadius(Atom atom) {
        return atomElementCovalentRadii[atom.getElement()];
    }

    /**
     * Returns all known atom element identifiers.
     *
     * @return known atom element identifiers
     */
    public static Set<String> getElementIdentifiers() {
        return atomTypesByIdentifier.keySet();
    }

    /**
     * Adds a new atom element type to the maps.
     *
     * @param atomElementType added atom element type
     */
    public static void addAtomType(AtomType atomElementType) {
        atomTypesByIdentifier.put(atomElementType.getIdentifier(), atomElementType);
        atomTypesByAtomicNumber.put(atomElementType.getAtomicNumber(), atomElementType);
    }

    /**
     * Gets atom element type based on given atom element identifier.
     *
     * @param atomElementIdentifier element identifier (1-2 letters)
     * @return atom element type
     */
    public static AtomType getAtomType(String atomElementIdentifier) {
        return atomTypesByIdentifier.get(atomElementIdentifier);
    }

    /**
     * Gets a single element type based on given atomic number.
     *
     * @param atomAtomicNumber unique atomic number from periodic table of
     * elements
     * @return element type
     */
    public static AtomType getAtomType(int atomAtomicNumber) {
        return atomTypesByAtomicNumber.get(atomAtomicNumber);
    }

    /**
     * Verifies, if atom element of given identifier exists.
     *
     * @param elementIdentifier identifier of an atom element (1-2 characters)
     * @return true if such an atom element exist, false otherwise
     */
    public static boolean verifyAtomElement(String elementIdentifier) {
        return atomTypesByIdentifier.containsKey(elementIdentifier);
    }

    /**
     * Gets a single residue type based on given residue name.
     *
     * @param residueIdef residue identifier, usually 1-3 letters
     * @return residue type
     */
    public static ResidueType getResidueType(String residueIdef) {
        return residueTypesByIdentifier.get(residueIdef);
    }

    /**
     * Gets a single residue type based on given residue type id.
     *
     * @param residueTypeId
     * @return residue type
     */
    public static ResidueType getResidueType(int residueTypeId) {
        return residueTypesById.get(residueTypeId);
    }

    /**
     * Verifies, if residue of given identifier exists.
     *
     * @param residueIdentifier identifier of a residue (3 characters)
     * @return true if such a residue exist, false otherwise
     */
    public static boolean verifyResidue(String residueIdentifier) {
        return residueTypesByIdentifier.containsKey(residueIdentifier);
    }

    /**
     * Returns all known residue types.
     *
     * @return
     */
    public static Collection<ResidueType> getResidueTypes() {
        return residueTypesById.values();
    }

    /**
     * Returns number of known residues.
     *
     * @return number of known residues.
     */
    public static int getKnownResiduesCount() {
        return residueTypesByIdentifier.size();
    }

    public static Map<Integer, SecondaryStructureType> getSecondaryStructureTypes() {
        return secondaryStructureTypesIdMap;
    }

    /**
     * Gets a single secondary structure type based on given name.
     *
     * @param secondaryStructureIdentifier
     * @return residue type
     */
    public static SecondaryStructureType getSecondaryStructureType(String secondaryStructureIdentifier) {
        return secondaryStructureTypesIdentifierMap.get(secondaryStructureIdentifier);
    }

    /**
     * Gets a single secondary structure type based on given id.
     *
     * @param secondaryStructureId
     * @return residue type
     */
    public static SecondaryStructureType getSecondaryStructureType(int secondaryStructureId) {
        return secondaryStructureTypesIdMap.get(secondaryStructureId);
    }

    public static Map<String, Float> getNTerminus() {
        return NTerminus;
    }

    public static Map<String, Float> getCTerminus() {
        return CTerminus;
    }

    public static Map<String, Float> getHBondsAngles() {
        return hydrogenBondAngles;
    }

    public static Map<String, Integer> getChiAnglesCount() {
        return chiAngleCounts;
    }

    public static Map<Integer, List<String[]>> getMultipleBonds() {
        return multipleBonds;
    }

    public static List<String[]> getMultipleBonds(int residueId) {
        return multipleBonds.get(residueId);
    }

}
