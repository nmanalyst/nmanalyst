package com.caversoft.loader.pdbx;

import com.caversoft.loader.LoaderUtils;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.mmcif.MMCIFStructureLoader;
import com.caversoft.loader.pdbx.impl.AtomSiteType;
import com.caversoft.loader.pdbx.impl.DatablockType;
import com.caversoft.loader.pdbx.impl.PdbxNonpolySchemeType;
import com.caversoft.loader.pdbx.impl.PdbxPolySeqSchemeType;
import com.caversoft.loader.pdbx.impl.PdbxStructOperListType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.symmetry.Symmetry;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.bind.Unmarshaller;
import javax.xml.bind.ValidationEvent;
import javax.xml.bind.ValidationEventHandler;
import javax.xml.bind.util.ValidationEventCollector;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.util.StreamReaderDelegate;

/**
 * PDBX file format loader.
 * <p>
 * TODO extract PDBX/mmCIF common logic to AbstractPDBXMMCIFStructureLoader
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PDBXStructureLoader extends AbstractPDBXMMCIFStructureLoader {

    private static JAXBContext pdbxContext;

    @Override
    protected List<Structure> loadStructureImpl(File file) throws StructureLoaderException {
        // document root: <PDBx:datablock>
        // atoms: <PDBx:atom_siteCategory>.<PDBx:atom_site>
        // residues: <PDBx:pdbx_poly_seq_schemeCategory>.<PDBx:pdbx_poly_seq_scheme>

        BufferedReader reader;
        try {
            reader = LoaderUtils.determineInputReader(file);
        } catch (IOException ex) {
            log.error("Failed to open file " + file.getPath(), ex);
            return Collections.emptyList();
        }

        DatablockType data;
        try {
            if (pdbxContext == null) {
                pdbxContext = JAXBContext.newInstance("com.caversoft.loader.pdbx.impl");
            }

            XMLInputFactory f = XMLInputFactory.newFactory();
            XMLStreamReader xmlReader = f.createXMLStreamReader(reader);
            
            UnknownElementSkippingEventHandler eh = new UnknownElementSkippingEventHandler();
            
            Unmarshaller m = pdbxContext.createUnmarshaller();
            m.setEventHandler(eh);
            
            data = m.unmarshal(new NamespaceRemovingReader(xmlReader), DatablockType.class)
                    .getValue();
            
            // log parsing errors if any and throw
            List<ValidationEvent> errors = Arrays.stream(eh.getEvents())
                    .filter(ve -> ve.getSeverity() >= ValidationEvent.ERROR)
                    .collect(Collectors.toList());
            if (!errors.isEmpty()) {
                String message = errors.stream()
                        .map(e -> e.getMessage())
                        .collect(Collectors.joining("\n"));
                throw new StructureLoaderException("Failed to parse PDBML data " + file + "\n" + message);
            }
        } catch (JAXBException | XMLStreamException ex) {
            throw new StructureLoaderException("Failed to parse PDBML data " + file, ex);
        }
        
        Map<ModelId, Map<String, List<Atom>>> atoms = new LinkedHashMap<>();
        Map<ModelId, List<Vector3f>> atomPositions = new HashMap<>();
        
        // atoms
        AtomSiteType atomSiteCategory = data.getAtomSiteCategory();
        if (atomSiteCategory != null) {
            atomSiteCategory.getAtomSite().forEach(atomSite -> {
                try {
                    Atom atom = new Atom();
                    atom.setSerialNumber(Integer.parseInt(atomSite.getId()));
                    String atomElement = atomSite.getTypeSymbol();

                    String atomName = atomSite.getLabelAtomId();
                    if (atomName == null || atomName.isEmpty()) {
                        atomName = atomElement;
                    }
                    atom.setName(atomName);

                    if (atomElement.length() == 2) {
                        // if atom element consists of two characters, the second one is converted to lower case
                        atomElement = String.format("%c%c",
                                atomElement.charAt(0), Character.toLowerCase(atomElement.charAt(1)));
                    }
                    
                    if (Chemistry.verifyAtomElement(atomElement)) {
                        atom.setElement((byte) Chemistry.getAtomType(atomElement).getAtomicNumber());
                    } else {
                        log.warn("Unknown atom element type in data for atom "
                                + atom.getSerialNumber() + " " + atom.getName() + ". Skipping");
                        return;
                    }
                    
                    // set alternate location
                    String altId = atomSite.getLabelAltId();
                    if (altId != null && !altId.trim().isEmpty()) {
                        atom.setAlternateLocation(altId.charAt(0));
                    }
                    
                    if (atomSite.getOccupancy() != null) {
                        atom.setOccupancy(atomSite.getOccupancy().getValue().floatValue());
                    } else {
                        // TODO set occupancy to 1.0 as default in Atom and remove here
                        atom.setOccupancy(1f);
                    }
                    
                    // set occupancy
                    if (atomSite.getBIsoOrEquiv() != null) {
                        float bFactor = atomSite.getBIsoOrEquiv().getValue().getValue().floatValue();
                        atom.setTemperatureFactor(bFactor);
                    }
                    
                    // TODO move to structure post-processing in version 3.0
                    if (atom.getElement() == Chemistry.getAtomType("C").getAtomicNumber()) {
                        atom.setAlphaCarbon(atom.getName().contains("CA"));
                    }

                    String residueSequenceNum;
                    if (atomSite.getLabelSeqId() != null) {
                        // prefer PDB sequence number due to author sequence number collisions, see 1MHY
                        residueSequenceNum = atomSite.getLabelSeqId().toString();
                    } else if (atomSite.getAuthSeqId() != null) {
                        residueSequenceNum = atomSite.getAuthSeqId().getValue();
                    } else {
                        log.warn("None of label_seq_id, auth_seq_id are present in data for atom "
                                + atom.getSerialNumber() + " " + atom.getName() + ". Skipping");
                        return;
                    }
                    
                    // get PDB model number if present
                    ModelId modelId = DEFAULT_MODEL_ID;
                    if (atomSite.getPdbxPDBModelNum() != null) {
                        modelId = ModelId.of(atomSite.getPdbxPDBModelNum().getValue().intValue());
                    }
                    
                    Vector3f pos = new Vector3f(
                            atomSite.getCartnX().getValue().getValue().floatValue(),
                            atomSite.getCartnY().getValue().getValue().floatValue(),
                            atomSite.getCartnZ().getValue().getValue().floatValue());
                    
                    String residueSequenceIdef = String.format("%s:%s",
                            atomSite.getAuthAsymId(), residueSequenceNum);
                    
                    atomPositions.computeIfAbsent(modelId, k -> new ArrayList<>())
                            .add(pos);
                    
                    atoms.computeIfAbsent(modelId, k -> new HashMap<>())
                            .computeIfAbsent(residueSequenceIdef, k -> new ArrayList<>())
                            .add(atom);
                } catch (NumberFormatException ex) {
                    log.warn(ex);
                }
            });
        } else {
            throw new StructureLoaderException("No atoms found in the file " + file);
        }
        
        Map<ModelId, Structure> structures = new LinkedHashMap<>();
        
        // residues - poly
        PdbxPolySeqSchemeType polySeqSchemeCategory = data.getPdbxPolySeqSchemeCategory();
        if (polySeqSchemeCategory != null) {
            polySeqSchemeCategory.getPdbxPolySeqScheme().forEach(scheme -> {
                String chainIdef = scheme.getPdbStrandId().getValue();

                // create temporary chain
                Chain ch = new Chain();
                ch.setIdentifier(chainIdef);

                Residue r = new Residue();
                r.setChain(ch);
                r.setSequenceNumber(Integer.parseInt(scheme.getPdbSeqNum().getValue()));
                r.setSequenceIdef(String.format("%s:%d", chainIdef, r.getSequenceNumber()));
                String insertionCode = scheme.getPdbInsCode().getValue();
                if (insertionCode != null && insertionCode.length() > 0) {
                    r.setInsertionCode(insertionCode.charAt(0));
                }
                r.setIdentifier(scheme.getMonId());
                
                // check whether there are atoms for residue, positions might not be present in crystal
                addResidueIfAtomsPresent(r, structures, atoms, file);
            });
        } else {
            log.warn("No polymeric residues found in " + file.getPath());
        }

        // residues - non-poly
        PdbxNonpolySchemeType nonpolySchemeCategory = data.getPdbxNonpolySchemeCategory();
        if (nonpolySchemeCategory != null) {
            nonpolySchemeCategory.getPdbxNonpolyScheme().forEach(scheme -> {
                String chainIdef = scheme.getPdbStrandId().getValue();

                // create temporary chain
                Chain ch = new Chain();
                ch.setIdentifier(chainIdef);

                Residue r = new Residue();
                r.setChain(ch);
                r.setSequenceNumber(Integer.parseInt(scheme.getPdbSeqNum().getValue()));
                r.setSequenceIdef(String.format("%s:%d", chainIdef, r.getSequenceNumber()));
                String insertionCode = scheme.getPdbInsCode().getValue();
                if (insertionCode != null && insertionCode.length() > 0) {
                    r.setInsertionCode(insertionCode.charAt(0));
                }
                r.setIdentifier(scheme.getMonId().getValue());
                
                // residue is added to structure
                addResidueIfAtomsPresent(r, structures, atoms, file);
            });
        }

        // symmetries
        PdbxStructOperListType structOperListCategory = data.getPdbxStructOperListCategory();
        if (structOperListCategory != null) {
            List<Symmetry> symmetries = structOperListCategory.getPdbxStructOperList().stream()
                    .filter(so -> MMCIFStructureLoader.identityOrSymmetryOperation(so.getType()))
                    .map(so -> {
                        String id = so.getId();
                        
                        float m11 = so.getMatrix11().getValue().floatValue();
                        float m12 = so.getMatrix12().getValue().floatValue();
                        float m13 = so.getMatrix13().getValue().floatValue();
                        
                        float m21 = so.getMatrix21().getValue().floatValue();
                        float m22 = so.getMatrix22().getValue().floatValue();
                        float m23 = so.getMatrix23().getValue().floatValue();
                                
                        float m31 = so.getMatrix31().getValue().floatValue();
                        float m32 = so.getMatrix32().getValue().floatValue();
                        float m33 = so.getMatrix33().getValue().floatValue();
                        
                        float v1 = so.getVector1().getValue().floatValue();
                        float v2 = so.getVector2().getValue().floatValue();
                        float v3 = so.getVector3().getValue().floatValue();
                        
                        Matrix4f m = new Matrix4f(
                                m11, m12, m13, v1,
                                m21, m22, m23, v2,
                                m31, m32, m33, v3,
                                0f, 0f, 0f, 0f);

                        return new Symmetry(id, m);
                    }).collect(Collectors.toList());
            
            if (!symmetries.isEmpty()) {
                structures.values().forEach(s -> {
                    // add structure's copy of symmetries (Symmetry is immutable)
                    s.setSymmetries(new ArrayList<>(symmetries));
                });
            }
        }
        
        // add atom positions to structures
        structures.forEach((modelId, s) -> {
            // add structure's copy of symmetries (symmetries are immutable)
            s.addSnapshot(atomPositions.get(modelId));
        });

        // TODO remove, see method JavaDoc
        processAtomAlternateLocations(structures.values());
        
        return new ArrayList<>(structures.values());
    }
    
    /**
     * A stream reader delegate which enables to parse a XML as there were no
     * namespaces.
     */
    private static class NamespaceRemovingReader extends StreamReaderDelegate {
        
        public NamespaceRemovingReader(XMLStreamReader reader) {
            super(reader);
        }

        @Override
        public String getNamespaceURI() {
            String uri = super.getNamespaceURI();
            if (uri != null && uri.contains("pdbx")) {
                return null;
            }
            return uri;
        }
        
    }
    
    /**
     * A validation event handler which skips unexpected elements when parsing
     * a XML.
     */
    private static class UnknownElementSkippingEventHandler implements ValidationEventHandler {

        private ValidationEventCollector delegate = new ValidationEventCollector();
        
        @Override
        public boolean handleEvent(ValidationEvent event) {
            if (event.getMessage().toLowerCase().contains("unexpected element")) {
                return true;
            }
            return delegate.handleEvent(event);
        }

        public ValidationEvent[] getEvents() {
            return delegate.getEvents();
        }
        
    }

}
