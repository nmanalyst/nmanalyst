CAVER Analyst
=============

CAVER Analyst is a protein analysis and visualization tool. It is written in Java
and it uses the NetBeans Platform framework. See [www.caver.cz](https://www.caver.cz).

## 1. Status

The `caver_analyst` suite builds NMAnalyst, currently version 1.6.2, as a macOS application and as a ZIP for Windows; the ZIP also carries a Linux launcher that has not yet been started on a Linux machine (see `caver_analyst/RELEASING.md`). The development takes place on the `release3` branch.

## 2. Building

##### Requirements:
- Java 8 JDK, a genuine JDK 1.8 (e.g. Eclipse Temurin 8): the build uses Lombok, which does not run on JDK 9+, and the application runs on Java 8 only.
- Apache NetBeans 12.4 Platform and its build harness - for building.
- Apache NetBeans 12.4 IDE - for development.

##### Building from the command line:
1. Install a Java 8 JDK and Apache NetBeans 12.4. The build uses the NetBeans 12.4 harness and the Ant that comes with NetBeans. It needs nothing else, and no network connection.
2. Open a terminal in the `caver_analyst` folder. On Windows, use Git Bash.
3. Run `bash build-nma.sh`. It finds the Java 8 JDK and the NetBeans 12.4 harness by itself. If it does not, name them before the command: `JAVA8_HOME=<JDK 8 home> NB_HARNESS=<NetBeans 12.4 folder>/harness bash build-nma.sh`.
4. Run the NMA tests with `MODULE=NMA bash build-nma.sh test`.
5. Make the macOS application as a zip with these three commands:
   ```
   bash build-nma.sh clean build-mac
   (cd dist && zip -yrq NMAnalyst-mac.zip nmanalyst.app)
   zip -yrq dist/NMAnalyst-mac.zip READ-ME-FIRST.txt LICENSE.txt THIRD-PARTY-NOTICES.txt licenses
   ```
   Make the zip for Windows and Linux with `bash build-nma.sh clean build-zip`. It is `dist/nmanalyst.zip`.
6. Copy a zip out of `dist/` before the next build: `clean` empties that folder.
7. The file `nbproject/private/platform-private.properties` is needed only to build in the IDE, as below.

##### Git:
- Clone the repository and checkout the `release3` branch.

##### Setting NetBeans 12.4 IDE:
1. Start NetBeans 12.4.
2. The suite uses the IDE's own platform (`nbplatform.active=default` in `nbproject/platform.properties`), so no platform needs to be added.
3. Open `nmanalyst` module suite project (the `caver_analyst` folder).
4. Open `Cavities` module suite project (under `caver_plugins`, optional).
5. Edit `nmanalyst/Important Files/Per-user NetBeans Platform Config` (private/platform-private.properties) as follows:

```
user.properties.file=<NetBeans 12.4 user directory>/build.properties
nbjdk.home=<JDK 8 home>
```

##### Developing:
1. Clean and Build `nmanalyst` project.
2. Clean and Build `Cavities` project (optional).
3. Open a module, e.g., `Structure`.
4. Do your changes.
5. Start the module or debug it.

##### Creating module:
1. Create a new module using NetBeans wizard.
2. Edit the module's `build.xml` such that it imports `..\common.xml` instead of `nbproject/build-impl.xml`. See the following code:
```
<project name="com.caversoft.core" default="netbeans" basedir=".">
    <description>Builds, tests, and runs the project com.caversoft.core.</description>
    <!-- Project common.xml imports build-impl.xml and extends module build
         system with recursive classpath scanning and inclusion of JARs in
         platform/ext to application classpath -->
    <!-- <import file="nbproject/build-impl.xml"/> -->
    <import file="../common.xml"/>
</project>
```

## 3. How to cite

If you use NMAnalyst in published work, please cite: Bedoucha, P.; Byška, J. NMAnalyst: Interactive Visual Analysis Linking Protein Normal Modes to Tunnel Gating. Manuscript submitted to J. Chem. Inf. Model.

## 4. Contributing

##### Guidelines:
* Create your own branch from `release3` and name it, e.g., `aj-bugfixing` for Adam Jurčík bugfixing purposes.
* Keep your branch synchronized, ideally by rebasing.
* Update versioning.
* Create a merge request (will be verified to merge and to build by [Jenkins](https://www.fi.muni.cz/~xjurc/jenkins/jobs.php)).

##### Versioning:
Modules are versioned using `x.y.z` pattern where `x` is release, `y` is API change
or feature and `z` is patch. When chaning a module version, it will be probably
necessary to update also the dependency version of the module which depends on
the changed module.

## 5. Licence

NMAnalyst is free software under the GNU General Public License, version 3 only.
- `LICENSE`, at the top of this repository, is the text of the GNU General Public License, version 3.
- `caver_analyst/LICENSE.txt` holds NMAnalyst's copyright line and licence notice, then the added permission under section 7 of that licence (for the CAVER libraries and for the 20 amino acid files from MMTK), then the same licence text.
- The third-party parts keep their own licences: `caver_analyst/THIRD-PARTY-NOTICES.txt` lists them, and `caver_analyst/licenses/` holds their texts.
