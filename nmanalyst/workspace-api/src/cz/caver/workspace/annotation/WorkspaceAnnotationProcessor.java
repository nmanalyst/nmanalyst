package cz.caver.workspace.annotation;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceMigration.SchemaMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.SchemaMigrationKind;
import cz.caver.workspace.annotation.WorkspaceMigration.TypeMigration;
import cz.caver.workspace.annotation.WorkspaceMigration.TypeMigrationKind;
import cz.caver.workspace.migration.MigrationConstants;
import cz.caver.workspace.xml.DeadTypeNode;
import cz.caver.workspace.xml.FieldNode;
import cz.caver.workspace.xml.MemberNode;
import cz.caver.workspace.xml.WorkspaceRoot;
import cz.caver.workspace.xml.MigrationNode;
import cz.caver.workspace.xml.SchemaMigrationNode;
import cz.caver.workspace.xml.SchemaMigrationNode.TypeAddedNode;
import cz.caver.workspace.xml.SchemaMigrationNode.TypeNameChangedNode;
import cz.caver.workspace.xml.TypeMigrationNode;
import cz.caver.workspace.xml.TypeMigrationNode.FieldAddedNode;
import cz.caver.workspace.xml.TypeMigrationNode.FieldTypeChangedNode;
import cz.caver.workspace.xml.TypeNode;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.Diagnostic.Kind;
import javax.tools.FileObject;
import javax.tools.StandardLocation;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.bind.Marshaller;
import javax.xml.transform.stream.StreamSource;
import org.openide.util.Exceptions;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.TopComponent;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = Processor.class)
@SupportedAnnotationTypes({
    "cz.caver.workspace.annotation.WorkspaceType",
    "cz.caver.workspace.annotation.WorkspaceDeadType",
    "cz.caver.workspace.annotation.WorkspaceMember",
    "cz.caver.workspace.annotation.WorkspaceMigration",
})
@SupportedSourceVersion(SourceVersion.RELEASE_8)
public class WorkspaceAnnotationProcessor extends AbstractProcessor {
    
    private static final String[] MIGRATION_PARAM_TYPES = {
        "com.thoughtworks.xstream.io.HierarchicalStreamReader",
        "com.thoughtworks.xstream.io.HierarchicalStreamWriter",
        "cz.caver.workspace.migration.MigrationContext"
    };
    
    private Map<UUID, TypeNode> types = new HashMap<>();
    private Map<UUID, DeadTypeNode> deadTypes = new HashMap<>();
    private Map<UUID, MemberNode> members = new HashMap<>();
    private Map<UUID, Map<Calendar, MigrationNode>> migrations = new HashMap<>();
    
    private List<TypeMirror> migrationParamTypes = new ArrayList<>();
    
    @Override
    public synchronized void init(ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        types.clear();
        deadTypes.clear();
        migrations.clear();
        members.clear();
        // Prepare parameter types of migration for comparisson
        Elements elementUtils = processingEnv.getElementUtils();
        for (String paramType : MIGRATION_PARAM_TYPES) {
            TypeElement type = elementUtils.getTypeElement(paramType);
            if (type != null) {
                // Classes from MIGRATION_PARAM_TYPES could not be accessible from current module
                migrationParamTypes.add(type.asType());
            }
        }
        // Load previously compiled workspace
        try {
            loadPreviousResource(MigrationConstants.GENERATED_WORKSPACE);
        } catch (IOException ex) {
            // Resource may not exist
        }
    }
    
    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.errorRaised()) {
            return false;
        }
        if (roundEnv.processingOver()) {
            /*if (validateWorkspace() == false) {
                return false;
            }*/
            try {
                return generateResource(MigrationConstants.GENERATED_WORKSPACE);
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
                processingEnv.getMessager().printMessage(Kind.ERROR, ex.getMessage());
                return false;
            }
        } else {
            return processImpl(annotations, roundEnv);
        }
    }
    
    private void loadPreviousResource(String path) throws IOException {
        FileObject file = processingEnv.getFiler().getResource(
                StandardLocation.CLASS_OUTPUT, "", path);
        
        try (InputStream is = file.openInputStream()) {
            int count = 0;
            while (count < "workspace".length()) {
                if (is.read() == -1) {
                    // File cannot contain workspace tag, probably empty
                    return;
                }
                count++;
            }
        }
        
        try {
            WorkspaceRoot previous;
            try (InputStream is = file.openInputStream()) {
                // Customized loader must be passed to JAXB
                JAXBContext jaxb = JAXBContext.newInstance(
                        "cz.caver.workspace.xml",
                        new HiddenJAXBPropertiesCL(getClass().getClassLoader()));
                
                previous = jaxb.createUnmarshaller()
                        .unmarshal(new StreamSource(is), WorkspaceRoot.class)
                        .getValue();
            }
            for (TypeNode object : previous.getTypes()) {
                types.put(object.getUUID(), object);
            }
            for (DeadTypeNode type : previous.getDeadTypes()) {
                deadTypes.put(type.getUUID(), type);
            }
            for (MigrationNode migration : previous.getMigrations()) {
                // TODO workspace migrations
                Map<Calendar, MigrationNode> typeMigrations = migrations.get(migration.getTypeUUID());
                if (typeMigrations == null) {
                    typeMigrations = new HashMap<>();
                    migrations.put(migration.getTypeUUID(), typeMigrations);
                }
                // JAXB deserializes the timestamp so that it is not equal to timestamp
                // instatiated here while the time in millis is identical
                Calendar timestamp = Calendar.getInstance();
                timestamp.setTimeInMillis(migration.getTimestamp().getTimeInMillis());
                typeMigrations.put(timestamp, migration);
            }
            for (MemberNode member : previous.getMembers()) {
                members.put(member.getUUID(), member);
            }
        } catch (JAXBException ex) {
            Exceptions.printStackTrace(ex);
            processingEnv.getMessager().printMessage(Kind.ERROR, ex.getMessage());
        }
    }
    
    private boolean generateResource(String path) throws IOException {
        FileObject file = processingEnv.getFiler().createResource(
                StandardLocation.CLASS_OUTPUT, "", path);
        
        Calendar timestamp;
        List<MigrationNode> allMigrations = new ArrayList<>();
        for (Map<Calendar, MigrationNode> typeMigrations : migrations.values()) {
            allMigrations.addAll(typeMigrations.values());
        }
        
        if (allMigrations.size() > 0) {
            Collections.sort(allMigrations, new Comparator<MigrationNode>() {
                @Override
                public int compare(MigrationNode o1, MigrationNode o2) {
                    return o1.getTimestamp().compareTo(o2.getTimestamp());
                }
            });
            int lastIndex = allMigrations.size() - 1;
            timestamp = allMigrations.get(lastIndex).getTimestamp();
        } else {
            timestamp = MigrationConstants.getDefaultWorkspaceTimestamp();
        }
        
        WorkspaceRoot workspace = new WorkspaceRoot(timestamp, new HashSet<>(types.values()),
                new HashSet<>(deadTypes.values()), allMigrations, new HashSet<>(members.values()));
        
        try {
            try (OutputStream os = file.openOutputStream()) {
                // Customized loader must be passed to JAXB
                JAXBContext jaxb = JAXBContext.newInstance(
                        "cz.caver.workspace.xml",
                        new HiddenJAXBPropertiesCL(getClass().getClassLoader()));
                
                Marshaller m = jaxb.createMarshaller();
                m.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, true);
                m.marshal(workspace, os);
            }
        } catch (JAXBException ex) {
            Exceptions.printStackTrace(ex);
            processingEnv.getMessager().printMessage(Kind.ERROR, ex.getMessage());
            return false;
        }
        
        return true;
    }

    private boolean processImpl(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        for (Element element : roundEnv.getElementsAnnotatedWith(WorkspaceType.class)) {
            processType((TypeElement) element);
        }
        for (Element element : roundEnv.getElementsAnnotatedWith(WorkspaceDeadType.class)) {
            processDeadType(element);
        }
        for (Element element : roundEnv.getElementsAnnotatedWith(WorkspaceMigration.class)) {
            if (element.getKind() == ElementKind.METHOD) {
                processMigration((ExecutableElement) element);
            }
        }
        for (Element element : roundEnv.getElementsAnnotatedWith(WorkspaceMember.class)) {
            if (element.getKind() == ElementKind.CLASS) {
                processMember((TypeElement) element);
            }
        }
        return true;
    }
    
    private void processType(TypeElement type) {
        WorkspaceType info = type.getAnnotation(WorkspaceType.class);
        String typeName = processingEnv.getElementUtils().getBinaryName(type).toString();
        // Validate UUID
        UUID uuid = parseUUID(info.uuid(), type);
        if (uuid == null) {
            return;
        }
        // Check whether to register
        boolean register = true;
        // Validate aliases
        Set<VariableElement> serializableFields = Collections.emptySet();
        if (type.getKind() == ElementKind.ENUM) {
            for (Element element : type.getEnclosedElements()) {
                if (element.getKind() == ElementKind.ENUM_CONSTANT) {
                    register &= validateAlias(element, typeName);
                }
            }
        } else {
            serializableFields = getSerializableFields(type);
            for (VariableElement field : serializableFields) {
                register &= validateAlias(field, typeName);
            }
        }
        // Validate field order (omit root and enums)
        if (uuid.equals(MigrationConstants.WORKSPACE_ROOT_UUID) == false
                && type.getKind() != ElementKind.ENUM) {
            Set<String> serializableFieldNames = getNames(serializableFields);
            Set<String> orderedFieldNames = new HashSet<>(Arrays.asList(info.fieldOrder()));
            for (String fieldName : orderedFieldNames) {
                if (serializableFieldNames.contains(fieldName) == false) {
                    processingEnv.getMessager().printMessage(Kind.ERROR, "Field " + typeName + "." + fieldName
                            + " does not exist");
                    register = false;
                }
            }
            for (String fieldName : serializableFieldNames) {
                if (orderedFieldNames.contains(fieldName) == false) {
                    processingEnv.getMessager().printMessage(Kind.ERROR, "Field order for " + typeName + "."
                            + fieldName + " is undefined");
                    register = false;
                }
            }
        }
        // Name is alias, type name otherwise
        String alias = typeName;
        XStreamAlias xsa = type.getAnnotation(XStreamAlias.class);
        if (xsa != null) {
            alias = xsa.value();
        }
        // Register valid object
        if (register) {
            TypeNode typeNode = new TypeNode(uuid, alias, typeName, info.fieldOrder());
            types.put(uuid, typeNode);
            processingEnv.getMessager().printMessage(Kind.NOTE, "Registered workspace type " + typeName);
        }
    }
    
    private void processDeadType(Element element) {
        WorkspaceDeadType info = element.getAnnotation(WorkspaceDeadType.class);
        // Validate UUID
        UUID uuid = parseUUID(info.uuid(), element);
        if (uuid == null) {
            return;
        }
        DeadTypeNode type = new DeadTypeNode(uuid);
        deadTypes.put(uuid, type);
        processingEnv.getMessager().printMessage(Kind.NOTE, "Registered dead type " + uuid);
    }
    
    private void processMigration(ExecutableElement method) {
        WorkspaceMigration info = method.getAnnotation(WorkspaceMigration.class);
        String className = processingEnv.getElementUtils()
                .getBinaryName((TypeElement) method.getEnclosingElement()).toString();
        String methodName = method.getSimpleName().toString();
        // Validate UUID
        // TODO allow workspace migrations typeUUID == ""
        UUID typeUUID = parseUUID(info.typeUUID(), method);
        if (typeUUID == null) {
            return;
        }
        // Check whether to register
        boolean register = true;
        // Check whether object exists
        TypeNode object = types.get(typeUUID);
        if (object == null) {
            processingEnv.getMessager().printMessage(Kind.ERROR, "Object with UUID " + typeUUID
                    + " does not exists in workspace");
            register = false;
        }
        // Check method signature
        List<? extends VariableElement> parameters = method.getParameters();
        if (parameters.size() != migrationParamTypes.size()) {
            processingEnv.getMessager().printMessage(Kind.ERROR, "Migration method " + method + " must be static and must have parameters "
                    + MIGRATION_PARAM_TYPES[0] + ", " + MIGRATION_PARAM_TYPES[1] + ", " + MIGRATION_PARAM_TYPES[2]);
            register = false;
        } else {
            boolean validParamTypes = true;
            Types typeUtils = processingEnv.getTypeUtils();
            for (int index = 0; index < migrationParamTypes.size(); index++) {
                TypeMirror paramType = parameters.get(index).asType();
                if (typeUtils.isSameType(paramType, migrationParamTypes.get(index)) == false) {
                    validParamTypes = false;
                }
            }
            if (validParamTypes == false) {
                processingEnv.getMessager().printMessage(Kind.ERROR, "Migration method " + method + " must be static and must have parameters "
                        + MIGRATION_PARAM_TYPES[0] + ", " + MIGRATION_PARAM_TYPES[1] + ", " + MIGRATION_PARAM_TYPES[2]);
                register = false;
            }
        }
        Calendar timestamp = Calendar.getInstance();
        DateFormat dateFormat = new SimpleDateFormat("d.M.yyyy");
        DateFormat dateTimeFormat = new SimpleDateFormat("d.M.yyyy HH:mm");
        try {
            try {
                Date dateTime = dateTimeFormat.parse(info.timestamp());
                timestamp.setTime(dateTime);
            } catch (ParseException ex) {
                Date date = dateFormat.parse(info.timestamp());
                timestamp.setTime(date);
            }
        } catch (ParseException ex) {
            processingEnv.getMessager().printMessage(Kind.ERROR, "Migration " + method + " annotated with bad formatted timestamp. "
                    + "Use formats d.M.yyyy or d.M.yyyy HH:mm");
            return;
        }
        // Process schema migrations
        Set<SchemaMigrationNode> schemaMigrations = processSchemaMigrations(info);
        // Process type migrations
        Set<TypeMigrationNode> typeMigrations = processTypeMigrations(info);
        // Register valid migration
        Map<Calendar, MigrationNode> migrationsForType = migrations.get(typeUUID);
        if (migrationsForType == null) {
            migrationsForType = new HashMap<>();
            migrations.put(typeUUID, migrationsForType);
        }
        if (register) {
            MigrationNode migration = new MigrationNode(timestamp, className, methodName, typeUUID,
                    schemaMigrations, typeMigrations);
            migrationsForType.put(timestamp, migration);
            processingEnv.getMessager().printMessage(Kind.NOTE, "Registered workspace migration " + method);
        }
    }
    
    private Set<SchemaMigrationNode> processSchemaMigrations(WorkspaceMigration annotation) {
        Set<SchemaMigrationNode> schemaMigrations = new HashSet<>();
        for (SchemaMigration migration : annotation.schemaMigrations()) {
            // Validate UUID
            // TODO warning
            UUID typeUUID = parseUUID(migration.typeUUID(), migration);
            if (typeUUID == null) {
                continue;
            }
            // Get type mirror for migrated value
            if (migration.kind() == SchemaMigrationKind.TYPE_ADDED) {
                if (migration.fieldAliases().length != migration.fieldTypes().length) {
                    processingEnv.getMessager().printMessage(Kind.ERROR, "Arrays fieldAliases and fieldTypes must be "
                            + "of same length in schema migration for type " + typeUUID);
                    continue;
                }
                List<FieldNode> fields = new ArrayList<>();
                for (int i = 0; i < migration.fieldAliases().length; i++) {
                    fields.add(new FieldNode(migration.fieldAliases()[i], migration.fieldTypes()[i]));
                }
                schemaMigrations.add(new TypeAddedNode(typeUUID, fields));
            } else if (migration.kind() == SchemaMigrationKind.TYPE_NAME_CHANGED) {
                if (migration.type().isEmpty()) {
                    processingEnv.getMessager().printMessage(Kind.ERROR, "Type name can not be empty for type " + typeUUID);
                    continue;
                }
                schemaMigrations.add(new TypeNameChangedNode(typeUUID, migration.type()));
            } else {
                processingEnv.getMessager().printMessage(Kind.WARNING, "Schema migration kind "
                        + migration.kind() + " not supported");
            }
        }
        return schemaMigrations;
    }
    
    private Set<TypeMigrationNode> processTypeMigrations(WorkspaceMigration annotation) {
        Set<TypeMigrationNode> typeMigrations = new HashSet<>();
        for (TypeMigration migration : annotation.typeMigrations()) {
            // Validate UUID
            // TODO warning
            UUID typeUUID = parseUUID(migration.typeUUID(), migration);
            if (typeUUID == null) {
                continue;
            }
            // Get type mirror for migrated value
            if (migration.kind() == TypeMigrationKind.FIELD_ADDED) {
                typeMigrations.add(new FieldAddedNode(typeUUID, migration.fieldAlias(), migration.fieldType(),
                        migration.fieldIndex()));
//            } else if (migration.kind() == TypeMigrationKind.FIELD_ORDER_CHANGED) {
//                // Not used. see cz.caver.workspace.example.FieldOrder
//                typeMigrations.add(new FieldOrderChangedNode(typeUUID, migration.fieldOrder()));
            } else if (migration.kind() == TypeMigrationKind.FIELD_TYPE_CHANGED) {
                typeMigrations.add(new FieldTypeChangedNode(typeUUID, migration.fieldAlias(), migration.fieldType()));
            } else {
                processingEnv.getMessager().printMessage(Kind.WARNING, "Schema migration kind "
                        + migration.kind() + " not supported");
            }
        }
        return typeMigrations;
    }
    
    private void processMember(TypeElement type) {
        WorkspaceMember info = type.getAnnotation(WorkspaceMember.class);
        String className = processingEnv.getElementUtils().getBinaryName(type).toString();
        // Validate UUID
        UUID uuid = parseUUID(info.uuid(), type);
        if (uuid == null) {
            return;
        }
        // Get type mirrors of dependencies
        /*
        AnnotationMirror annotation = getAnnotation(type.getAnnotationMirrors(), WorkspaceMember.class);
        AnnotationValue value = getAnnotationValue(annotation, "dependecies");
        List<? extends AnnotationValue> dependencies = (List<? extends AnnotationValue>) value.getValue();
        */
        MemberNode member = new MemberNode(uuid, className, info.priority(), info.dependecies());
        // May not be ServiceProvider but TopComponent - store component ID if necessary
        TopComponent.Description description = type.getAnnotation(TopComponent.Description.class);
        if (description != null) {
            member.setTopComponentId(description.preferredID());
        }
        // Register member
        members.put(uuid, member);
        processingEnv.getMessager().printMessage(Kind.NOTE, "Registered workspace member " + className);
    }

    /*
    private boolean validateWorkspace() {
        boolean valid = true;
        for (TypeNode object : types.values()) {
            valid &= canBeMigratedToCurrentVersion(object);
        }
        return valid;
    }
    
    private boolean canBeMigratedToCurrentVersion(TypeNode object) {
        Map<Integer, MigrationNode> objectMigrations = migrations.get(object.getUUID());
        int version = object.getVersion();
        if (objectMigrations == null || objectMigrations.isEmpty()) {
            return version == 0;
        }
        // Check whether migrations from all old versions exist
        boolean canBeMigrated = true;
        for (int from = 0; from < version; from++) {
            if (objectMigrations.containsKey(from) == false) {
                processingEnv.getMessager().printMessage(Kind.ERROR, "Object " + object.getType()
                        + " can not be migrated from version " + from);
                canBeMigrated = false;
            }
        }
        return canBeMigrated;
    }
    */
    
    private boolean validateAlias(Element element, String enclosingTypeName) {
        XStreamAlias alias = element.getAnnotation(XStreamAlias.class);
        if (alias == null) {
            processingEnv.getMessager().printMessage(Kind.ERROR, "Alias for field " + enclosingTypeName + "."
                        + element.getSimpleName() + " is undefined. Use XStreamAlias annotation");
            return false;
        } else {
            return true;
        }
    }
    
    private Set<VariableElement> getSerializableFields(TypeElement type) {
        Set<VariableElement> result = new HashSet<>();
        while (type != null) {
            List<VariableElement> fieldElements = ElementFilter.fieldsIn(type.getEnclosedElements());
            for (VariableElement element : fieldElements) {
                Set<Modifier> modifiers = element.getModifiers();
                if (modifiers.contains(Modifier.STATIC) || modifiers.contains(Modifier.TRANSIENT)) {
                    continue;
                }
                result.add(element);
            }
            TypeMirror superClassType = type.getSuperclass();
            if (superClassType.getKind() == TypeKind.DECLARED) {
                type = (TypeElement) processingEnv.getTypeUtils().asElement(superClassType);
            } else {
                type = null;
            }
        }
        return result;
    }
    
    private Set<String> getNames(Set<? extends Element> elements) {
        Set<String> names = new HashSet<>();
        for (Element element : elements) {
            names.add(element.getSimpleName().toString());
        }
        return names;
    }
    
    private UUID parseUUID(String uuid, Object associated) {
        try {
            return UUID.fromString(uuid);
        } catch (IllegalArgumentException ex) {
            processingEnv.getMessager().printMessage(Kind.ERROR, "Invalid UUID associated with " + associated);
            return null;
        }
    }
    
    /*
    private AnnotationMirror getAnnotation(List<? extends AnnotationMirror> annotations, Class<?> annotationType) {
        TypeElement targetElement = processingEnv.getElementUtils().getTypeElement(annotationType.getName());
        TypeMirror targetType = targetElement.asType();
        for (AnnotationMirror annotation : annotations) {
            if (processingEnv.getTypeUtils().isSameType(annotation.getAnnotationType(), targetType)) {
                return annotation;
            }
        }
        return null;
    }
    */
    private AnnotationValue getAnnotationValue(AnnotationMirror annotation, String name) {
        for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue>
                elementValue : annotation.getElementValues().entrySet()) {
            if (elementValue.getKey().getSimpleName().contentEquals(name)) {
                return elementValue.getValue();
            }
        }
        throw new IllegalArgumentException("No such value: " + name);
    }
    
    private <T> T getAnnotationValue(AnnotationMirror annotation, String name, Class<T> type) {
        return type.cast(getAnnotationValue(annotation, name).getValue());
    }
    /*
    private List<TypeElement> getTypeElements(List<? extends AnnotationValue> values) {
        List<TypeElement> result = new ArrayList<>();
        for (AnnotationValue value : values) {
            TypeMirror type = (TypeMirror) value.getValue();
            result.add((TypeElement) processingEnv.getTypeUtils().asElement(type));
        }
        return result;
    }
    */
    
    private AnnotationMirror getAnnotationMirror(Element element, Class<?> clazz) {
        String clazzName = clazz.getName();
        for (AnnotationMirror annotation : element.getAnnotationMirrors()) {
            TypeElement annotationType = (TypeElement) annotation.getAnnotationType().asElement();
            if (annotationType.getQualifiedName().contentEquals(clazzName)) {
                return annotation;
            }
        }
        throw new IllegalArgumentException("Class: " + clazzName);
    }
    
    private static class HiddenJAXBPropertiesCL extends ClassLoader {

        public HiddenJAXBPropertiesCL(ClassLoader parent) {
            super(parent);
        }

        @Override
        public URL getResource(String name) {
            if (name.endsWith("jaxb.properties")) {
                // Hide jaxb.properties file from annotation processor since
                // JAXB JARs are not on compilation class path, but they are
                // added only to runtime class path, see cz.caver.Main
                return null;
            }
            return super.getResource(name);
        }
        
    }
    
}
