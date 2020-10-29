package com.caversoft.core.utilities.switchmap;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.io.IOException;
import java.io.InputStream;
import java.io.Writer;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Filer;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.JavaFileObject;
import javax.tools.StandardLocation;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.apache.commons.lang3.ClassUtils;
import org.openide.util.Exceptions;
import org.openide.util.lookup.ServiceProvider;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Annotation processor which generates a switch based {@link Map}
 * implementation. Note, currently not used.
 * 
 * @author Adam Jurčík
 */
@ServiceProvider(service = Processor.class)
@SupportedAnnotationTypes("com.caversoft.core.utilities.switchmap.SwitchMap")
@SupportedSourceVersion(SourceVersion.RELEASE_8)
public class SwitchMapProcessor extends AbstractProcessor {

    private Types typeUtils;
    private Elements elementUtils;
    private Filer filer;
    private Messager messager;
    
    private Map<String, CodeBlock> entries = new TreeMap<>();

    @Override
    public synchronized void init(ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        typeUtils = processingEnv.getTypeUtils();
        elementUtils = processingEnv.getElementUtils();
        filer = processingEnv.getFiler();
        messager = processingEnv.getMessager();
        // clear entries
        entries.clear();
    }
    
    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.errorRaised()) {
            return false;
        }
        if (roundEnv.processingOver()) {
            try {
                return generateCode("com.caversoft.structure.chemistry.ResidueTypeMap");
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, ex.getMessage());
                return false;
            }
        } else {
            try {
                return processImpl(roundEnv);
            } catch (ParserConfigurationException | SAXException | IOException ex) {
                Exceptions.printStackTrace(ex);
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, ex.getMessage());
                return false;
            }
        }
    }
    
    private boolean generateCode(String className) throws IOException {
        String packageName = ClassUtils.getPackageName(className);
        String shortName = ClassUtils.getShortClassName(className);
        
        TypeName keyType = TypeName.get(char[].class);
        TypeName valueType = ClassName.bestGuess("com.caversoft.structure.chemistry.ResidueType");
        
        TypeName abstractMapClass = ParameterizedTypeName.get(
                ClassName.get(AbstractMap.class), keyType, valueType);
        
        TypeName typedMapClass = ParameterizedTypeName.get(
                ClassName.get(TypedMap.class), ClassName.get(String.class), valueType);
        
        TypeSpec.Builder cb = TypeSpec.classBuilder(shortName)
                .superclass(abstractMapClass)
                .addSuperinterface(typedMapClass);

        // add entry fields
        for (Map.Entry<String, CodeBlock> e : entries.entrySet()) {
            FieldSpec f = generateEntryField(valueType, e.getKey(), e.getValue());
            cb.addField(f);
        }
        
        // add entry set field
        TypeName entriesType = ParameterizedTypeName.get(ClassName.get(Map.class), keyType, valueType);
        FieldSpec entriesField = FieldSpec.builder(entriesType, "entries", Modifier.PRIVATE)
                .build();
        
        cb.addField(entriesField);
        
        // add no-arg constructor
        MethodSpec c = MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .build();
        cb.addMethod(c);
        
        // add methods
        cb.addMethod(generateGetTypedMethod(keyType, valueType));
        cb.addMethod(generateEntrySetMethod(keyType, valueType, entriesField));
        cb.addMethod(MethodSpec.methodBuilder("get")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(valueType)
                .addParameter(Object.class, "key")
                .addStatement("return getTyped(($T) key)", String.class /*keyType*/)
                .build());

        JavaFile jf = JavaFile.builder(packageName, cb.build())
                .build();
        
        JavaFileObject source = filer.createSourceFile(className);
        try (Writer w = source.openWriter()) {
            jf.writeTo(w);
        }
        
        return true;
    }
    
    private boolean processImpl(RoundEnvironment roundEnv) throws IOException, ParserConfigurationException, SAXException {
        for (Element element : roundEnv.getElementsAnnotatedWith(SwitchMap.class)) {
            processField(element);
        }
        return true;
    }
    
    private void processField(Element field) throws IOException, ParserConfigurationException, SAXException {
        SwitchMap sm = field.getAnnotation(SwitchMap.class);
        
        messager.printMessage(Diagnostic.Kind.NOTE, "Processing resource: " + sm.resource());
        
        FileObject file = processingEnv.getFiler().getResource(
                StandardLocation.SOURCE_PATH, "", sm.resource());
        
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setIgnoringComments(true);
        dbf.setIgnoringElementContentWhitespace(true);
        
        DocumentBuilder db = dbf.newDocumentBuilder();
        try (InputStream is = file.openInputStream()) {
            Document doc = db.parse(is);
            
            Node root = doc.getFirstChild();
            NodeList entries = root.getChildNodes();
            
            for (int i = 0; i < entries.getLength(); i++) {
                Node e = entries.item(i);
                if (!isWhitespaceNode(e)) {
                    String identifier = e.getAttributes().getNamedItem("identifier").getNodeValue();
                    this.entries.put(identifier, generateAttributesMap(e));
                }
            }
        }
    }
    
    private boolean isWhitespaceNode(Node n) {
        if (n.getNodeType() == Node.TEXT_NODE) {
            String val = n.getNodeValue();
            return val.trim().length() == 0;
        } else {
            return false;
        }
    }
    
    private FieldSpec generateEntryField(TypeName valueType, String name, CodeBlock value) {
        CodeBlock initializer = CodeBlock.of("new $T($L)", valueType, value);
        
        return FieldSpec.builder(valueType, name, Modifier.PRIVATE, Modifier.FINAL)
                .initializer(initializer)
                .build();
    }
    
    private CodeBlock generateAttributesMap(Node entry) {
        NamedNodeMap attributes = entry.getAttributes();

        CodeBlock.Builder ib = CodeBlock.builder();
        for (int i = 0; i < attributes.getLength(); i++) {
            Node a = attributes.item(i);
            ib.addStatement("put($S, $S)", a.getNodeName(), a.getNodeValue());
        }
        
        TypeName mapClass = ParameterizedTypeName.get(HashMap.class, String.class, String.class);
        TypeSpec typeSpec = TypeSpec.anonymousClassBuilder("")
                .superclass(mapClass)
                .addInitializerBlock(ib.build())
                .build();
        
        return CodeBlock.builder()
                .add("$L", typeSpec)
                .build();
    }
    
    private MethodSpec generateGetTypedMethod(TypeName keyType, TypeName valueType) {
        CodeBlock body = generateSwitch(entries.entrySet().stream().collect(Collectors.toSet()), 0, 2);
        
        return MethodSpec.methodBuilder("getTyped")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(valueType)
                .addParameter(/*keyType*/ String.class, "identifier")
//                .addStatement("char[] identifier = (char[]) key")
                .addCode(body)
                .build();
    }
    
    private CodeBlock generateSwitch(Set<Map.Entry<String, CodeBlock>> entries, int level, int maxLevel) {
        Map<Character, Set<Map.Entry<String, CodeBlock>>> first = entries.stream()
                .collect(Collectors.groupingBy(e -> e.getKey().charAt(level), Collectors.toSet()));
        
        CodeBlock.Builder b = CodeBlock.builder()
//                .beginControlFlow("switch (identifier[$L])", level);
                .beginControlFlow("switch (identifier.charAt($L))", level);
        
        first.forEach((k, v) -> {
            b.add("case '$L':\n", k);
            b.indent();
            
            Set<Map.Entry<String, CodeBlock>> nextEntries;
            if (level < maxLevel) {
                nextEntries = v.stream()
                        .filter(e -> e.getKey().length() > level + 1)
                        .collect(Collectors.toSet());
            } else {
                nextEntries = v;
            }
            
            // check whether there is some prefix name
            boolean withinIf = false;
            Map.Entry<String, CodeBlock> thisEntry = null;
            if (level < maxLevel) {
                thisEntry = v.stream()
                        .filter(e -> e.getKey().length() == level + 1)
                        .findAny().orElse(null);
                if (thisEntry != null) {
                    if (!nextEntries.isEmpty()) {
//                        b.beginControlFlow("if (identifier.length > $L)", level + 1);
                        b.beginControlFlow("if (identifier.length() > $L)", level + 1);
                        withinIf = true;
                    }
                }
            }
            
            if (nextEntries.size() > 1 && level < maxLevel) {
                b.add(generateSwitch(nextEntries, level + 1, maxLevel));
            } else if (nextEntries.size() == 1) {
                String name = nextEntries.stream().findAny().orElse(null).getKey();
                if (level < maxLevel) {
                    addReturnEqualityStatement(b, name, level + 1);
                } else {
                    b.addStatement("return $L", name);
                }
            } // else thisEntry != null && and nextEntries.size() == 0
            
            if (thisEntry != null) {
                if (withinIf) {
                    b.endControlFlow();
                    b.beginControlFlow("else");
                }
                b.addStatement("return $L", thisEntry.getKey());
            }
            
            if (withinIf) {
                b.endControlFlow();
            }
            
            b.unindent();
        });
        
        b.add("default:\n");
        b.indent().addStatement("return null").unindent();
        b.endControlFlow();
        
        return b.build();
    }
    
    private void addReturnEqualityStatement(CodeBlock.Builder b, String name, int offset) {
        b.add("return (");
        for (int i = offset; i < name.length(); i++) {
//            b.add("identifier[$L] == '$L'", i, name.charAt(i));
            b.add("identifier.charAt($L) == '$L'", i, name.charAt(i));
            if (i + 1 < name.length()) {
                b.add(" && ");
            }
        }
        b.add(") ? $L : null;\n", name);
    }
    
    private MethodSpec generateEntrySetMethod(TypeName keyType, TypeName valueType, FieldSpec entriesField) {
        TypeName entryClass = ParameterizedTypeName.get(ClassName.get(Map.Entry.class), keyType, valueType);
        TypeName entrySetClass = ParameterizedTypeName.get(ClassName.get(Set.class), entryClass);
        
        CodeBlock.Builder eb = CodeBlock.builder()
                .beginControlFlow("if ($N == null)", entriesField)
                .addStatement("$T<$T, $T> e = new $T<>()", Map.class, keyType, valueType, HashMap.class);
        
        for (String name : entries.keySet()) {
            eb.addStatement("$N.put($S.toCharArray(), $L)", entriesField, name, name);
        }
        
        eb.addStatement("$N = $T.unmodifiableMap(e)", entriesField, Collections.class);
        eb.endControlFlow();
        eb.addStatement("return $N.entrySet()", entriesField);
        
        return MethodSpec.methodBuilder("entrySet")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(entrySetClass)
                .addCode(eb.build())
                .build();
    }
    
}
