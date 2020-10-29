package cz.caver.workspace.impl.migration;

import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.migration.Referable;
import java.util.HashMap;
import java.util.Map;
import javassist.CannotCompileException;
import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtField;
import javassist.CtMethod;
import javassist.CtNewMethod;
import javassist.LoaderClassPath;
import javassist.NotFoundException;
import org.openide.util.Lookup;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class MigrationUtils {
    
    private static final String REFERABLE_CLASS_NAME = Referable.class.getName();
    private static final String REFERENCE_FIELD_NAME = "Referable_reference";
    
    private static ClassPool classPool;
    private static Map<Class<?>, Class<?>> referablesCache = new HashMap<>();
    
    public static Referable newReferable(Class<?> type) throws MigrationException {
        Class<?> referableType = makeReferable(type);
        try {
            return (Referable) referableType.newInstance();
        } catch (InstantiationException | IllegalAccessException e) {
            throw new MigrationException(e);
        }
    }
    
    public static Class<?> makeReferable(Class<?> type) throws MigrationException {
        Class<?> cached = referablesCache.get(type);
        if (cached != null) {
            return cached;
        }
        try {
            String subclassName = type.getPackage().getName() + "Referable" + type.getSimpleName();
            // Get Javassist class pool
            ClassPool pool = getClassPool();
            // Get original type and make referable as its extension
            CtClass superclass = pool.get(type.getName());
            CtClass referableIface = pool.get(REFERABLE_CLASS_NAME);
            CtClass subclass = pool.makeClass(subclassName);
            subclass.setSuperclass(superclass);
            subclass.addInterface(referableIface);
            // Add reference field
            CtField referenceField = CtField.make("private Object " + REFERENCE_FIELD_NAME + ";", subclass);
            subclass.addField(referenceField);
            // Implement Referable interface
            CtMethod getter = CtNewMethod.make(
                    "public Object getReference() { return " + REFERENCE_FIELD_NAME + "; }", subclass);
            CtMethod setter = CtNewMethod.make(
                    "public void setReference(Object reference) { " + REFERENCE_FIELD_NAME + " = reference; }", subclass);
            subclass.addMethod(getter);
            subclass.addMethod(setter);
            // Cache and return
            Class<?> referable = subclass.toClass();
            referablesCache.put(type, referable);
            return referable;
        } catch (NotFoundException | CannotCompileException e) {
            throw new MigrationException(e);
        }
    }
    
    private static ClassPool getClassPool() {
        if (classPool != null) {
            return classPool;
        } else {
            ClassLoader cl = Lookup.getDefault().lookup(ClassLoader.class);
            classPool = ClassPool.getDefault();
            classPool.appendClassPath(new LoaderClassPath(cl));
            return classPool;
        }
    }
    
}
