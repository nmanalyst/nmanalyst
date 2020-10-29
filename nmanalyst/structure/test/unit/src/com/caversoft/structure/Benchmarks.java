package com.caversoft.structure;

import com.caversoft.core.utilities.switchmap.TypedMap;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Residue;
import java.lang.reflect.Array;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.Test;
import static org.junit.Assert.*;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

/**
 *
 * @author Adam Jurčík
 */
//@BenchmarkMode(Mode.AverageTime)
//@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 10, time = 25, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 10, time = 10, timeUnit = TimeUnit.MILLISECONDS)
public class Benchmarks {
    
    @State(Scope.Thread)
    public static class ResidueState {
        
        @Param({ "ALA", "ARG", "ASN", "ASP", "ASH", "CYS", "CYX", "GLU", "GLH", "GLN", "GLY", "HOH", "WAT", "H2O", "DCL", "SOL", "AXX", "ALX", "XXX" })
        String id;
        Residue residue;
        ResidueType type;
        char[] identifier;
        Object obj;
//        TypedMap<String, ResidueType> map = new ResidueTypeMap();
        
        @Setup
        public void setUp() {
            identifier = id.toCharArray();
            residue = new Residue();
            residue.setIdentifier(id);
            type = residue.getType();
            obj = identifier;
//            map = Chemistry.residueTypes;
        }
        
    }
    
    public static class Lookup<T>  {
        
        int[][] table = new int[64][128];
        T[] results;
        int low = 0;
        int high = 128;
        
        public Lookup(Set<T> entries, Function<T, String> keyMapper) {
            for (int i = 0; i < table.length; i++) {
                Arrays.fill(table[i], -1);
            }
            
            results = (T[]) Array.newInstance(Object.class, entries.size());
            
            int nextRow = 1;
            int nextResult = 0;
            
            for (T rt : entries) {
                String key = keyMapper.apply(rt);
                if (key.length() != 3) {
                    continue;
                }
                int sec = table[0][key.charAt(0) /*- '0'*/];
                if (sec < 0) {
                    sec = nextRow++;
                    table[0][key.charAt(0) /*- '0'*/] = sec;
                }
                int tri = table[sec][key.charAt(1) /*- '0'*/];
                if (tri < 0) {
                    tri = nextRow++;
                    table[sec][key.charAt(1) /*- '0'*/] = tri;
                }
                int r = nextResult++;
                table[tri][key.charAt(2) /*- '0'*/] = r;
                results[r] = rt;
            }
        }
        
        public T get(char id[]) {
            if (id.length != 3) {
                return null;
            }
            T value = null;
            if (low <= id[0] && id[0] < high) {
                int sec = table[0][id[0] /*- '0'*/];
                if (sec >= 0 && low <= id[1] && id[1] < high) {
                    int tri = table[sec][id[1] /*- '0'*/];
                    if (tri >= 0 && low <= id[2] && id[2] < high) {
                        int r = table[tri][id[2] /*- '0'*/];
                        if (r >= 0) {
                            value = results[r];
                        }
                    }
                }
            }
            return value;
        }
        
    }
    
    public static class Lookup2<T>  {
        
        Object[] table1;
        Object[][] table2;
        Object[][][] table3;
        int low = 0;
        int high = 128;
        
        public Lookup2(Set<T> entries, Function<T, String> keyMapper) {
            Map<Integer, List<T>> byLength = entries.stream()
                    .collect(Collectors.groupingBy(e -> keyMapper.apply(e).length()));
            
            table1 = table1(byLength.get(1), keyMapper);
            table2 = table2(byLength.get(2), keyMapper);
            table3 = table3(byLength.get(3), keyMapper);
        }
        
        private Object[] table1(List<T> entries, Function<T, String> keyMapper) {
            Object[] table = (Object[]) Array.newInstance(Object.class, 128);
            
            for (T e : entries) {
                String key = keyMapper.apply(e);
                table[key.charAt(0) /*- '0'*/] = e;
            }
            
            return table;
        }
        
        private Object[][] table2(List<T> entries, Function<T, String> keyMapper) {
            Object[][] table = (Object[][]) Array.newInstance(Object[].class, 128);
            
            for (T e : entries) {
                String key = keyMapper.apply(e);
                Object[] sec = table[key.charAt(0) /*- '0'*/];
                if (sec == null) {
                    sec = (Object[]) Array.newInstance(Object.class, 128);
                    table[key.charAt(0) /*- '0'*/] = sec;
                }
                sec[key.charAt(1) /*- '0'*/] = e;
            }
            
            return table;
        }
        
        private Object[][][] table3(List<T> entries, Function<T, String> keyMapper) {
            Object[][][] table = (Object[][][]) Array.newInstance(Object[][].class, 128);
            
            for (T e : entries) {
                String key = keyMapper.apply(e);
                Object[][] sec = table[key.charAt(0) /*- '0'*/];
                if (sec == null) {
                    sec = (Object[][]) Array.newInstance(Object[].class, 128);
                    table[key.charAt(0) /*- '0'*/] = sec;
                }
                Object[] tri = sec[key.charAt(1) /*- '0'*/];
                if (tri == null) {
                    tri = (Object[]) Array.newInstance(Object.class, 128);
                    sec[key.charAt(1) /*- '0'*/] = tri;
                }
                tri[key.charAt(2) /*- '0'*/] = e;
            }
            
            return table;
        }
        
        
        public T get(char id[]) {
//            if (id.length != 3) {
//                return null;
//            }
//            T value = null;
//            if (low <= id[0] && id[0] < high) {
//                Object[][] sec = table3[id[0] /*- '0'*/];
//                if (sec != null && low <= id[1] && id[1] < high) {
//                    Object[] tri = sec[id[1] /*- '0'*/];
//                    if (tri != null && low <= id[2] && id[2] < high) {
//                        return (T) tri[id[2] /*- '0'*/];
//                    }
//                }
//            }
//            return value;
            switch (id.length) {
                case 1:
                    return get1(id);
                case 2:
                    return get2(id);
                case 3:
                    return get3(id);
                default:
                    return null;
            }
        }
        
        @SuppressWarnings("unchecked")
        public T get1(char id[]) {
            T value = null;
            if (low <= id[0] && id[0] < high) {
                return (T) table1[id[0] - low];
            }
            return value;
        }
        
        @SuppressWarnings("unchecked")
        public T get2(char id[]) {
            T value = null;
            if (low <= id[0] && id[0] < high) {
                Object[] sec = table2[id[0] - low];
                if (sec != null && low <= id[1] && id[1] < high) {
                    return (T) sec[id[1] - low];
                }
            }
            return value;
        }
        
        @SuppressWarnings("unchecked")
        public T get3(char id[]) {
            T value = null;
            if (low <= id[0] && id[0] < high) {
                Object[][] sec = table3[id[0] - low];
                if (sec != null && low <= id[1] && id[1] < high) {
                    Object[] tri = sec[id[1] - low];
                    if (tri != null && low <= id[2] && id[2] < high) {
                        return (T) tri[id[2] - low];
                    }
                }
            }
            return value;
        }
        
    }
    
    @State(Scope.Thread)
    public static class TableState extends ResidueState {
        
        ResidueType[][][] table;
        int low;
        int high;

        @Setup
        @Override
        public void setUp() {
            super.setUp();
            
            low = 0;
            high = 128;
            table = new ResidueType[128][][];
            
            for (ResidueType rt : Chemistry.getResidueTypes()) {
                String id = rt.getIdentifier();
                if (id.length() != 3) {
                    continue;
                }
                ResidueType[][] sec = table[id.charAt(0) /*- '0'*/];
                if (sec == null) {
                    sec = new ResidueType[128][];
                    table[id.charAt(0) /*- '0'*/] = sec;
                }
                ResidueType[] tri = sec[id.charAt(1) /*- '0'*/];
                if (tri == null) {
                    tri = new ResidueType[128];
                    sec[id.charAt(1) /*- '0'*/] = tri;
                }
                tri[id.charAt(2) /*- '0'*/] = rt;
            }
            
            Map<Integer, List<ResidueType>> group0 = Chemistry.getResidueTypes().stream()
                    .filter(rt -> rt.getName().length() == 3)
                    .collect(Collectors.groupingBy(rt -> (int) rt.getName().charAt(0)));
        }
        
        public ResidueType getResidueType() {
            ResidueType rt = null;
            if (low <= identifier[0] && identifier[0] < high) {
                ResidueType[][] sec = table[identifier[0] /*- '0'*/];
                if (sec != null && low <= identifier[1] && identifier[1] < high) {
                    ResidueType[] tri = sec[identifier[1] /*- '0'*/];
                    if (tri != null && low <= identifier[2] && identifier[2] < high) {
                        rt = tri[identifier[2] /*- '0'*/];
                    }
                }
            }
            return rt;
        }
        
    }
    
    @State(Scope.Thread)
    public static class LookupState extends ResidueState {
        
        Lookup<ResidueType> lookup;
        Lookup2<ResidueType> lookup2;
        
        @Setup
        @Override
        public void setUp() {
            super.setUp();
            
            lookup = new Lookup<>(
                    Chemistry.getResidueTypes().stream().collect(Collectors.toSet()),
                    rt -> rt.getIdentifier());
            
            lookup2 = new Lookup2<>(
                    Chemistry.getResidueTypes().stream().collect(Collectors.toSet()),
                    rt -> rt.getIdentifier());
        }
        
    }
    
//    @Benchmark
    public void baseline(ResidueState rs, Blackhole bh) {
        bh.consume(rs.identifier);
    }
    
    @Benchmark
    public void isSolventResidueType(ResidueState rs, Blackhole bh) {
        boolean result = rs.residue.getType().isSolvent();
        bh.consume(result);
    }
    
    @Benchmark
    public void isSolvent(ResidueState rs, Blackhole bh) {
        boolean result = rs.residue.isSolvent();
        bh.consume(result);
    }
    
//    @Benchmark
    public void benchmarkGetResidueTypeValue(ResidueState rs, Blackhole bh) {
        float result = rs.residue.getType().getHydrophobicity();
        bh.consume(result);
    }
    
//    @Benchmark
    public void isAminoAcid(ResidueState rs, Blackhole bh) {
        boolean r = rs.residue.isAminoAcid();
        bh.consume(r);
    }
    
//    @Benchmark
    public void isLigand(ResidueState rs, Blackhole bh) {
        boolean r = rs.residue.isLigand();
        bh.consume(r);
    }
    
//    @Benchmark
    public void isNucleobase(ResidueState rs, Blackhole bh) {
        boolean r = rs.residue.isNucleobase();
        bh.consume(r);
    }
    
//    @Benchmark
    public void isAminoAcidWoIdentifierCheck(ResidueState rs, Blackhole bh) {
        boolean r = !rs.residue.isNucleobase() && !rs.residue.isSolvent() && !rs.residue.isLigand();
        bh.consume(r);
    }
    
//    @Benchmark
    public void table(TableState ts, Blackhole bh) {
        ResidueType rt = ts.getResidueType();
        float v = 0f;
        if (rt != null) {
            v = rt.getHydrophobicity();
        }
        bh.consume(v);
    }
    
//    @Benchmark
    public void lookup(LookupState ls, Blackhole bh) {
        ResidueType rt = ls.lookup.get(ls.identifier);
        float v = 0f;
        if (rt != null) {
            v = rt.getHydrophobicity();
        }
        bh.consume(v);
    }
    
//    @Benchmark
    public void lookup2(LookupState ls, Blackhole bh) {
        ResidueType rt = ls.lookup2.get(ls.identifier);
        float v = 0f;
        if (rt != null) {
            v = rt.getHydrophobicity();
        }
        bh.consume(v);
    }
    
    // xjurc: this benchmark tested generated SwitchMap, see cz.caver.core.switchmap.*
//    @Benchmark
//    public void switchMap(ResidueState rs, Blackhole bh) {
//        ResidueType rt = rs.map.getTyped(rs.id);
//        float v = 0f;
//        if (rt != null) {
//            v = rt.getHydrophobicity();
//        }
//        bh.consume(v);
//    }
    
    @Test
    public void testBenchmarks() {
        Options opt = new OptionsBuilder()
                .include(".*" + Benchmarks.class.getSimpleName() + ".*")
                .forks(1)
                .build();
        try {
            new Runner(opt).run();
        } catch (RunnerException ex) {
            assertTrue(ex.getMessage(), false);
        }
    }
    
}
