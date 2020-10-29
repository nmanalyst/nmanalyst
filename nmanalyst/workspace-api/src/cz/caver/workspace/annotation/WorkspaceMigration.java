package cz.caver.workspace.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Migration of an old workspace to current version. The migration is done by a
 * method which was annotated by this annotation. A migration method is checked
 * to have three parameters of types:
 * <ul>
 *   <li>{@code com.thoughtworks.xstream.io.HierarchicalStreamReader}</li>
 *   <li>{@code com.thoughtworks.xstream.io.HierarchicalStreamWriter}</li>
 *   <li>{@code cz.caver.workspace.migration.MigrationContext}</li>
 * </ul>
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.METHOD)
public @interface WorkspaceMigration {
    
    String timestamp();
    
    String typeUUID() default "";
    
    SchemaMigration[] schemaMigrations() default {};
    
    TypeMigration[] typeMigrations() default {};
    
    public enum SchemaMigrationKind {
        
        TYPE_ADDED,
        TYPE_NAME_CHANGED
        
    }
    
    public enum TypeMigrationKind {
        
        FIELD_ADDED,
//        // Not used. See cz.caver.workspace.example.FieldOrder
//        FIELD_ORDER_CHANGED,
        FIELD_TYPE_CHANGED
        
    }
    
    public @interface SchemaMigration {
        
        SchemaMigrationKind kind();
        
        String typeUUID();
        
        String alias() default "";
        
        String type() default "";
        
        String[] fieldAliases() default {};
        
        String[] fieldTypes() default {};
        
    }
    
    public @interface TypeMigration {
        
        public static final int FIELD_INDEX_LAST = -1;
        
        TypeMigrationKind kind();
        
        String typeUUID();
        
        /*
         * Field added migration
         */
        
        int fieldIndex() default FIELD_INDEX_LAST;
        
        String fieldAlias() default "";
        
        String fieldType() default "";
        
        /*
         * Field order migration
         */
//        // Not used. See cz.caver.workspace.example.FieldOrder
//        String[] fieldOrder() default {};
        
    }
    
}
