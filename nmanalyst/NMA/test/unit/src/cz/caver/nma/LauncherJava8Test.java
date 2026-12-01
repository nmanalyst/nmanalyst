package cz.caver.nma;

import java.io.File;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The packaged launcher finds an installed Java 8 by itself on macOS and Linux (C9). The suite's own launcher script
 * ({@code app.sh}, shipped as {@code bin/nmanalyst}) and its configuration ({@code nmanalyst.conf}, shipped as
 * {@code etc/nmanalyst.conf}, with the build's token replacements) run under {@code sh} in a folder laid out as the zip
 * lays them out, with every outside command stubbed: {@code uname}, {@code java_home}, the Java installs, and the three
 * display commands, which only record what they were asked to show, so no window ever appears. The platform's
 * {@code nbexec} is a stub that records its arguments; nbexec takes the last {@code --jdkhome} it is given, so that one is
 * the Java the application would start on. The Windows launcher reads the same file as key=value lines; the last test
 * reads it as that launcher does.
 */
public class LauncherJava8Test {

    private static final String ZULU8 = "zulu-8.jdk";
    private static final String TEMURIN8 = "temurin-8.jdk";
    private static final String JDK17 = "openjdk-17.jdk";
    private static final String MESSAGE = "NMAnalyst needs Java 8";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File app;
    private File stubs;
    private File home;
    private File jvms;
    private File record;
    private File dialogs;
    private final List<String> javaHomeTable = new ArrayList<>();

    @Before
    public void layOut() throws Exception {
        assumeTrue("a POSIX shell runs the macOS and Linux launcher", new File("/bin/sh").canExecute());
        File suite = suiteRoot();
        app = tmp.newFolder("app");
        new File(app, "bin").mkdirs();
        new File(app, "etc").mkdirs();
        new File(app, "platform/lib").mkdirs();
        Files.copy(new File(suite, "app.sh").toPath(), new File(app, "bin/nmanalyst").toPath());
        // the build's replacements (build.xml build-launchers; the harness replaces the branding token)
        String conf = new String(Files.readAllBytes(new File(suite, "nmanalyst.conf").toPath()), StandardCharsets.UTF_8)
                .replace("${branding.token}", "nmanalyst").replace("${java.properties}", "-J-Dapp.version=dev")
                .replace("${jvm.xms}", "64m").replace("${jvm.xmx}", "4096m").replace("${version}", "dev");
        write(new File(app, "etc/nmanalyst.conf"), conf);
        write(new File(app, "etc/nmanalyst.clusters"), "nmanalyst\nplatform\n");
        record = new File(tmp.getRoot(), "nbexec_args.txt");
        dialogs = new File(tmp.getRoot(), "dialogs.txt");
        script(new File(app, "platform/lib/nbexec"), "for a in \"$@\"; do printf '%s\\n' \"$a\" >> '" + record + "'; done\nexit 0\n");
        stubs = tmp.newFolder("stubs");
        for (String tool : Arrays.asList("sh", "cat", "dirname", "basename", "ls", "expr", "tr")) {
            File real = which(tool);
            assertNotNull(tool + " is on this machine", real);
            Files.createSymbolicLink(new File(stubs, tool).toPath(), real.toPath());
        }
        script(new File(stubs, "uname"), "case \"$1\" in -m) echo \"$NMA_TEST_ARCH\";; *) echo \"$NMA_TEST_OS\";; esac\n");
        for (String display : Arrays.asList("osascript", "zenity", "xmessage")) {
            script(new File(stubs, display), "printf '%s' '" + display + "' >> '" + dialogs + "'; for a in \"$@\"; do printf ' [%s]' \"$a\" >> '"
                    + dialogs + "'; done; printf '\\n' >> '" + dialogs + "'\nexit 0\n");
        }
        // java_home as it answers: -v VERSION and -a ARCH filter the table (version, architecture, folder); with
        // --failfast no match is exit 2, without it the first line (the default Java) is printed
        script(new File(stubs, "java_home"), "v=''; a=''; f=0\n"
                + "while [ $# -gt 0 ]; do case \"$1\" in -v) shift; v=\"$1\";; -a) shift; a=\"$1\";; --failfast) f=1;; esac; shift; done\n"
                + "first=''\n"
                + "while read -r tv ta tp; do [ -z \"$first\" ] && first=\"$tp\"\n"
                + "  case \"$tv\" in \"$v\"*) ;; *) [ -n \"$v\" ] && continue;; esac\n"
                + "  [ -n \"$a\" ] && [ \"$ta\" != \"$a\" ] && continue\n"
                + "  echo \"$tp\"; exit 0\n"
                + "done < '" + new File(tmp.getRoot(), "java_home_table.txt") + "'\n"
                + "[ \"$f\" = 1 ] && { echo 'Unable to find any JVMs matching version' >&2; exit 2; }\n"
                + "echo \"$first\"; exit 0\n");
        home = tmp.newFolder("home");
        jvms = tmp.newFolder("jvms");
    }

    // ---------------------------------------------------------------- macOS

    @Test
    public void macFindsTheJava8OfTheMachinesOwnArchitecture() throws Exception {
        File zulu = jdk(ZULU8, "1.8.0_502", true);
        File temurin = jdk(TEMURIN8, "1.8.0_492", true);
        File newer = jdk(JDK17, "17.0.2", true);
        onMac(newer, "17.0.2", "arm64");
        onMac(zulu, "1.8.0_502", "arm64");
        onMac(temurin, "1.8.0_492", "x86_64");
        Run arm = mac("arm64");
        assertEquals("on arm64 the arm64 Java 8: " + arm, zulu.getPath(), arm.jdkhome());
        Run intel = mac("x86_64");
        assertEquals("on x86_64 the x86_64 Java 8: " + intel, temurin.getPath(), intel.jdkhome());
        assertTrue("no message: " + arm + intel, arm.quiet() && intel.quiet());
    }

    @Test
    public void macTakesAJava8OfTheOtherArchitectureWhenItIsTheOnlyOne() throws Exception {
        File newer = jdk(JDK17, "17.0.2", true);
        File temurin = jdk(TEMURIN8, "1.8.0_492", true);
        onMac(newer, "17.0.2", "arm64");
        onMac(temurin, "1.8.0_492", "x86_64");
        Run r = mac("arm64");
        assertEquals("any Java 8 after the machine's own: " + r, temurin.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    @Test
    public void macWithOnlyANewerJavaSaysSoAndStops() throws Exception {
        onMac(jdk(JDK17, "17.0.2", true), "17.0.2", "arm64");
        Run r = mac("arm64");
        assertStopped(r, "osascript");
    }

    @Test
    public void macWithNoJavaAtAllSaysSoAndStops() throws Exception {
        Run r = mac("arm64");
        assertStopped(r, "osascript");
    }

    @Test
    public void aFolderNamedJava8IsNotTakenForOne() throws Exception {
        // java_home's answer is checked by the install's own release file, never by its folder's name
        File misnamed = jdk(ZULU8, "17.0.2", true);
        onMac(misnamed, "1.8.0_502", "arm64");
        Run r = mac("arm64");
        assertStopped(r, "osascript");
    }

    @Test
    public void aJava8WithNoReleaseFileIsKnownByItsVersion() throws Exception {
        File zulu = jdk(ZULU8, "1.8.0_502", false);
        onMac(zulu, "1.8.0_502", "arm64");
        Run r = mac("arm64");
        assertEquals(r.toString(), zulu.getPath(), r.jdkhome());
    }

    @Test
    public void theUsersJdkhomeInTheConfigurationWinsUnchanged() throws Exception {
        File newer = jdk(JDK17, "17.0.2", true);
        onMac(jdk(ZULU8, "1.8.0_502", true), "1.8.0_502", "arm64");
        File conf = new File(app, "etc/nmanalyst.conf");
        String text = new String(Files.readAllBytes(conf.toPath()), StandardCharsets.UTF_8);
        assertTrue("the conf offers the jdkhome line", text.contains("#jdkhome=\"/path/to/jdk\""));
        write(conf, text.replace("#jdkhome=\"/path/to/jdk\"", "jdkhome=\"" + newer.getPath() + "\""));
        Run r = mac("arm64");
        assertEquals("the user's own, even a newer one: " + r, newer.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    @Test
    public void theUsersJdkhomeAnywhereInTheConfigurationWins() throws Exception {
        // a line added at the end of the file, after the lookup: nothing to find, so the lookup would stop
        File newer = jdk(JDK17, "17.0.2", true);
        File conf = new File(app, "etc/nmanalyst.conf");
        String text = new String(Files.readAllBytes(conf.toPath()), StandardCharsets.UTF_8);
        write(conf, text + "\n  jdkhome=\"" + newer.getPath() + "\"\n");
        Run r = mac("arm64");
        assertEquals(r.toString(), newer.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    @Test
    public void theUsersJdkhomeInTheUserFolderConfigurationWins() throws Exception {
        // nothing to find, so without the user's line the launcher would stop
        File newer = jdk(JDK17, "17.0.2", true);
        File userConf = new File(home, "Library/Application Support/nmanalyst/dev/etc/nmanalyst.conf");
        userConf.getParentFile().mkdirs();
        write(userConf, "jdkhome=\"" + newer.getPath() + "\"\n");
        Run r = mac("arm64");
        assertEquals(r.toString(), newer.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    @Test
    public void jdkhomeOnTheCommandLineWinsWithOrWithoutAJava8() throws Exception {
        File newer = jdk(JDK17, "17.0.2", true);
        Run none = mac("arm64", "--jdkhome", newer.getPath());
        assertEquals("no Java 8 installed: " + none, newer.getPath(), none.jdkhome());
        assertTrue(none.toString(), none.quiet());
        onMac(jdk(ZULU8, "1.8.0_502", true), "1.8.0_502", "arm64");
        Run some = mac("arm64", "--jdkhome", newer.getPath());
        assertEquals("a Java 8 installed: " + some, newer.getPath(), some.jdkhome());
        assertTrue(some.toString(), some.quiet());
    }

    /** (review T2-1) A full copy of the conf in the user folder does not run the search again after the arguments are read. */
    @Test
    public void aFullCopyOfTheConfInTheUserFolderLeavesTheCommandLinesJdkhome() throws Exception {
        File newer = jdk(JDK17, "17.0.2", true);
        File userConf = new File(home, "Library/Application Support/nmanalyst/dev/etc/nmanalyst.conf");
        userConf.getParentFile().mkdirs();
        Files.copy(new File(app, "etc/nmanalyst.conf").toPath(), userConf.toPath());
        Run r = mac("arm64", "--jdkhome", newer.getPath());
        assertEquals("no Java 8 installed, a Java named on the command line: " + r, newer.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    /** (review T2-2) A --jdkhome in default_options names a Java too, in the conf or in the user folder's copy. */
    @Test
    public void aJdkhomeInDefaultOptionsWins() throws Exception {
        File newer = jdk(JDK17, "17.0.2", true);
        File conf = new File(app, "etc/nmanalyst.conf");
        String text = new String(Files.readAllBytes(conf.toPath()), StandardCharsets.UTF_8);
        String options = "default_options=\"--bootclass cz/caver/Main";
        assertTrue(text.contains(options));
        write(conf, text.replace(options, options + " --jdkhome " + newer.getPath()));
        Run inConf = mac("arm64");
        assertEquals("in the conf's default_options: " + inConf, newer.getPath(), inConf.jdkhome());
        assertTrue(inConf.toString(), inConf.quiet());
        write(conf, text);
        File userConf = new File(home, "Library/Application Support/nmanalyst/dev/etc/nmanalyst.conf");
        userConf.getParentFile().mkdirs();
        write(userConf, "default_options=\"--bootclass cz/caver/Main --branding nmanalyst --jdkhome " + newer.getPath() + "\"\n");
        Run inUserConf = mac("arm64");
        assertEquals("in the user folder's default_options: " + inUserConf, newer.getPath(), inUserConf.jdkhome());
        assertTrue(inUserConf.toString(), inUserConf.quiet());
    }

    /** (review T2-2, its edge) export jdkhome=... in the user folder's conf names a Java. */
    @Test
    public void anExportedJdkhomeInTheUserFolderConfigurationWins() throws Exception {
        File newer = jdk(JDK17, "17.0.2", true);
        File userConf = new File(home, "Library/Application Support/nmanalyst/dev/etc/nmanalyst.conf");
        userConf.getParentFile().mkdirs();
        write(userConf, "export jdkhome=\"" + newer.getPath() + "\"\n");
        Run r = mac("arm64");
        assertEquals(r.toString(), newer.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    /** (review T2-4) A Java 8 of the other architecture that cannot run here is not taken: the message, not a silent stop. */
    @Test
    public void macRefusesAJava8OfTheOtherArchitectureThatCannotRun() throws Exception {
        File temurin = jdk(TEMURIN8, "1.8.0_492", true);
        script(new File(temurin, "bin/java"), "exit 126\n");   // as an x86_64 Java on an arm64 Mac without Rosetta
        onMac(temurin, "1.8.0_492", "x86_64");
        Run r = mac("arm64");
        assertStopped(r, "osascript");
    }

    /**
     * The Settings heap dialog writes a copy of the conf into the user folder with every line commented but the
     * default_options ones (GUI GeneralPanel): that copy must stay a shell file that runs, so no line of the block may
     * hold the text default_options.
     */
    @Test
    public void theSettingsHeapCopyOfTheConfStaysAShellFileThatRuns() throws Exception {
        File zulu = jdk(ZULU8, "1.8.0_502", true);
        onMac(zulu, "1.8.0_502", "arm64");
        File userConf = new File(home, "Library/Application Support/nmanalyst/dev/etc/nmanalyst.conf");
        userConf.getParentFile().mkdirs();
        StringBuilder copy = new StringBuilder();
        for (String l : Files.readAllLines(new File(app, "etc/nmanalyst.conf").toPath(), StandardCharsets.US_ASCII)) {
            boolean kept = l.startsWith("#") || l.trim().isEmpty() || l.contains("default_options");
            copy.append(kept ? l : "#" + l).append("\n");
        }
        write(userConf, copy.toString().replace("-J-Xmx4096m", "-J-Xmx2048m"));
        Run r = mac("arm64");
        assertEquals(r.toString(), zulu.getPath(), r.jdkhome());
        assertTrue("the copy's heap reaches nbexec: " + r, r.nbexec.contains("-J-Xmx2048m"));
        assertTrue(r.toString(), r.quiet());
    }

    // ---------------------------------------------------------------- Linux

    @Test
    public void linuxTakesJavaHomeWhenItIsAJava8() throws Exception {
        File java8 = jdk("temurin-8-jdk-amd64", "1.8.0_492", true);
        Run r = linux(java8, true);
        assertEquals(r.toString(), java8.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    @Test
    public void linuxLooksUnderUsrLibJvmWhenJavaHomeIsNewer() throws Exception {
        File lib = new File(tmp.getRoot(), "usr_lib_jvm");
        File eleven = jdk(lib, "java-11-openjdk-amd64", "11.0.25", true);
        File eight = jdk(lib, "java-8-openjdk-amd64", "1.8.0_432", false);
        File seventeen = jdk("temurin-17", "17.0.13", true);
        Run r = linux(seventeen, true, "NMA_JVM_DIR", lib.getPath());
        assertEquals("the Java 8 under the folder, by its version: " + r, eight.getPath(), r.jdkhome());
        assertTrue(eleven.isDirectory() && r.quiet());
    }

    @Test
    public void linuxWithOnlyNewerJavasSaysSoWithZenityAndStops() throws Exception {
        File lib = new File(tmp.getRoot(), "usr_lib_jvm");
        jdk(lib, "java-17-openjdk-amd64", "17.0.13", true);
        jdk(lib, "java-8-openjdk-amd64", "21.0.5", true);   // a Java 8's folder name, a Java 21 inside
        Run r = linux(jdk("temurin-17", "17.0.13", true), true, "NMA_JVM_DIR", lib.getPath());
        assertStopped(r, "zenity");
    }

    @Test
    public void linuxWithoutZenityUsesXmessage() throws Exception {
        assertTrue(new File(stubs, "zenity").delete());
        Run r = linux(null, true, "NMA_JVM_DIR", new File(tmp.getRoot(), "none").getPath());
        assertStopped(r, "xmessage");
    }

    @Test
    public void linuxWithNoDisplayOrNoDisplayCommandWritesOnlyToStandardError() throws Exception {
        Run noDisplay = linux(null, false, "NMA_JVM_DIR", new File(tmp.getRoot(), "none").getPath());
        assertStopped(noDisplay, null);
        assertTrue(new File(stubs, "zenity").delete());
        assertTrue(new File(stubs, "xmessage").delete());
        Run noCommand = linux(null, true, "NMA_JVM_DIR", new File(tmp.getRoot(), "none").getPath());
        assertStopped(noCommand, null);
    }

    @Test
    public void linuxJdkhomeOnTheCommandLineWins() throws Exception {
        File seventeen = jdk("temurin-17", "17.0.13", true);
        Run r = linux(null, true, new String[]{"NMA_JVM_DIR", new File(tmp.getRoot(), "none").getPath()},
                "--jdkhome", seventeen.getPath());
        assertEquals(r.toString(), seventeen.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    /** (review T2-3) Linux, last: the java on the PATH when it is a Java 8 (what the launcher took before), through its links. */
    @Test
    public void linuxTakesTheJava8OnThePathLast() throws Exception {
        File onPath = jdk("unpacked-jdk8", "1.8.0_432", false);
        Files.createSymbolicLink(new File(stubs, "java").toPath(), new File(onPath, "bin/java").toPath());
        Run r = linux(jdk("temurin-17", "17.0.13", true), true, "NMA_JVM_DIR", new File(tmp.getRoot(), "none").getPath());
        assertEquals("the Java 8 on the PATH: " + r, onPath.getPath(), r.jdkhome());
        assertTrue(r.toString(), r.quiet());
    }

    @Test
    public void linuxWithOnlyANewerJavaOnThePathSaysSoAndStops() throws Exception {
        File onPath = jdk("unpacked-jdk17", "17.0.13", false);
        Files.createSymbolicLink(new File(stubs, "java").toPath(), new File(onPath, "bin/java").toPath());
        Run r = linux(null, true, "NMA_JVM_DIR", new File(tmp.getRoot(), "none").getPath());
        assertStopped(r, "zenity");
    }

    // ---------------------------------------------------------------- Windows

    /**
     * The Windows launcher reads the conf as key=value lines (whitespace before the key skipped, # lines skipped) and
     * takes five keys. The shipped conf gives it the two it gave before and no other: no line of the shell block reads
     * as jdkhome or as another of its keys.
     */
    @Test
    public void theWindowsLauncherReadsTheConfAsBefore() throws Exception {
        List<String> keys = Arrays.asList("jdkhome", "default_options", "default_userdir", "default_cachedir", "extra_clusters");
        List<String> read = new ArrayList<>();
        for (String line : Files.readAllLines(new File(app, "etc/nmanalyst.conf").toPath(), StandardCharsets.UTF_8)) {
            String s = line.replaceFirst("^[ \t\r\n]+", "");
            if (s.startsWith("#") || s.indexOf('=') < 0) {
                continue;
            }
            String key = s.substring(0, s.indexOf('=')).replaceFirst("[ \t]+$", "");
            for (String k : keys) {
                if (key.equals(k) || s.startsWith(k + "=")) {
                    read.add(k + "=" + s.substring(s.indexOf('=') + 1));
                }
            }
        }
        assertEquals(Arrays.asList("default_userdir=\"${HOME}/.${APPNAME}/dev\"",
                "default_options=\"--bootclass cz/caver/Main --branding nmanalyst -J-Dapp.version=dev -J-Xms64m -J-Xmx4096m\""), read);
    }

    // ---------------------------------------------------------------- the runs

    private Run mac(String arch, String... args) throws Exception {
        Map<String, String> env = new HashMap<>();
        env.put("NMA_TEST_OS", "Darwin");
        env.put("NMA_TEST_ARCH", arch);
        env.put("NMA_JAVA_HOME_TOOL", new File(stubs, "java_home").getPath());
        // a Linux folder of Java installs that holds a Java 8: the macOS branch never reads it
        File lib = new File(tmp.getRoot(), "mac_never_reads");
        if (!lib.isDirectory()) {
            jdk(lib, "java-8-openjdk-amd64", "1.8.0_432", true);
        }
        env.put("NMA_JVM_DIR", lib.getPath());
        return run(env, args);
    }

    private Run linux(File javaHome, boolean display, String... extraEnv) throws Exception {
        return linux(javaHome, display, extraEnv, new String[0]);
    }

    private Run linux(File javaHome, boolean display, String[] extraEnv, String... args) throws Exception {
        Map<String, String> env = new HashMap<>();
        env.put("NMA_TEST_OS", "Linux");
        env.put("NMA_TEST_ARCH", "x86_64");
        // a java_home that would answer: the Linux branch never asks it
        env.put("NMA_JAVA_HOME_TOOL", new File(stubs, "java_home").getPath());
        onMac(jdk("mac_only_java8", "1.8.0_502", true), "1.8.0_502", "x86_64");
        env.put("NMA_JVM_DIR", new File(tmp.getRoot(), "none").getPath());
        for (int i = 0; i + 1 < extraEnv.length; i += 2) {
            env.put(extraEnv[i], extraEnv[i + 1]);
        }
        if (javaHome != null) {
            env.put("JAVA_HOME", javaHome.getPath());
        }
        if (display) {
            env.put("DISPLAY", ":0");
        }
        return run(env, args);
    }

    private Run run(Map<String, String> extra, String... args) throws Exception {
        write(new File(tmp.getRoot(), "java_home_table.txt"), String.join("\n", javaHomeTable) + "\n");
        record.delete();
        dialogs.delete();
        List<String> command = new ArrayList<>(Arrays.asList("/bin/sh", new File(app, "bin/nmanalyst").getPath()));
        command.addAll(Arrays.asList(args));
        ProcessBuilder pb = new ProcessBuilder(command).redirectErrorStream(true);
        pb.environment().clear();
        pb.environment().put("PATH", stubs.getPath());
        pb.environment().put("HOME", home.getPath());
        pb.environment().putAll(extra);
        Process p = pb.start();
        byte[] out = readAll(p.getInputStream());
        assertTrue("the launcher ends", p.waitFor(60, TimeUnit.SECONDS));
        return new Run(p.exitValue(), new String(out, StandardCharsets.UTF_8),
                record.isFile() ? Files.readAllLines(record.toPath(), StandardCharsets.UTF_8) : Collections.<String>emptyList(),
                dialogs.isFile() ? Files.readAllLines(dialogs.toPath(), StandardCharsets.UTF_8) : Collections.<String>emptyList());
    }

    private void assertStopped(Run r, String display) {
        assertTrue("nbexec never runs: " + r, r.nbexec.isEmpty());
        assertTrue("the launcher stops with an error status: " + r, r.exit != 0);
        assertTrue("the message on standard error: " + r, r.output.contains(MESSAGE) && r.output.contains("READ-ME-FIRST"));
        if (display == null) {
            assertTrue("no display command: " + r, r.dialogs.isEmpty());
        } else {
            assertEquals("one message, by " + display + ": " + r, 1, r.dialogs.size());
            assertTrue(r.toString(), r.dialogs.get(0).startsWith(display + " ") && r.dialogs.get(0).contains(MESSAGE));
        }
    }

    private static final class Run {
        final int exit;
        final String output;
        final List<String> nbexec;
        final List<String> dialogs;

        Run(int exit, String output, List<String> nbexec, List<String> dialogs) {
            this.exit = exit;
            this.output = output;
            this.nbexec = nbexec;
            this.dialogs = dialogs;
        }

        /** The Java nbexec would start on: the last --jdkhome it was given (null when nbexec did not run). */
        String jdkhome() {
            String last = null;
            for (int i = 0; i + 1 < nbexec.size(); i++) {
                if (nbexec.get(i).equals("--jdkhome")) {
                    last = nbexec.get(i + 1);
                }
            }
            return last;
        }

        boolean quiet() {
            return exit == 0 && dialogs.isEmpty() && !output.contains(MESSAGE);
        }

        @Override
        public String toString() {
            return "[exit " + exit + "; output " + output.trim() + "; nbexec " + nbexec + "; dialogs " + dialogs + "]";
        }
    }

    // ---------------------------------------------------------------- the files

    private void onMac(File jdk, String version, String arch) {
        javaHomeTable.add(version + " " + arch + " " + jdk.getPath());
    }

    private File jdk(String name, String version, boolean releaseFile) throws Exception {
        return jdk(jvms, name, version, releaseFile);
    }

    private static File jdk(File parent, String name, String version, boolean releaseFile) throws Exception {
        File dir = new File(parent, name);
        new File(dir, "bin").mkdirs();
        if (releaseFile) {
            write(new File(dir, "release"), "IMPLEMENTOR=\"Test\"\nJAVA_VERSION=\"" + version + "\"\n");
        }
        script(new File(dir, "bin/java"), "echo 'openjdk version \"" + version + "\"' >&2\nexit 0\n");
        return dir;
    }

    private static void write(File f, String text) throws Exception {
        Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static void script(File f, String body) throws Exception {
        write(f, "#!/bin/sh\n" + body);
        assertTrue(f.setExecutable(true));
    }

    private static File which(String tool) {
        for (String dir : Arrays.asList("/bin", "/usr/bin")) {
            File f = new File(dir, tool);
            if (f.canExecute()) {
                return f;
            }
        }
        return null;
    }

    private static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) {
            out.write(b, 0, n);
        }
        return out.toByteArray();
    }

    /** The suite root, from the cluster the GUI module's layer is in (build/cluster under the root). */
    private static File suiteRoot() throws Exception {
        URL layer = LauncherJava8Test.class.getClassLoader().getResource("cz/caver/gui/layer.xml");
        assertNotNull("the GUI module's layer is not on the class path", layer);
        String url = layer.toString();
        assertTrue("the GUI module's layer is not in a jar: " + url, url.startsWith("jar:file:") && url.contains("!/"));
        File jar = new File(new URI(url.substring("jar:".length(), url.indexOf("!/"))));
        File root = jar.getParentFile().getParentFile().getParentFile().getParentFile();
        assertTrue("the suite root holds app.sh: " + root, new File(root, "app.sh").isFile());
        assertTrue("the suite root holds nmanalyst.conf: " + root, new File(root, "nmanalyst.conf").isFile());
        return root;
    }
}
