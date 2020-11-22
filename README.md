CAVER Analyst
=============

CAVER Analyst is a protein analysis and visualization tool. It is written in Java
and it uses the NetBeans Platform framework. See [www.caver.cz](https://www.caver.cz).

## 1. Status

Currently, version 2.0 is being released and the development takes place on the `release2` branch.

## 2. Building

##### Requirements:
- Java 1.8 JDK (Oracle or OpenJDK).
- NetBeans 7.3.1 Platform ([here](https://netbeans.org/downloads/7.3.1/zip.html) - for building, Java SE is ok).
- NetBeans 8.2 IDE ([here](https://netbeans.org/downloads/index.html) - for development, Java SE is ok).

##### Git:
- Clone the repository and checkout the `release2` branch.

##### Setting NetBeans 8.2 IDE:
1. Start NetBeans 8.2.
2. Add NetBeans 7.3.1 Platform to `Tools -> NetBeans Platforms` in NetBeans 8.2 and name it, e.g., `nb731`.
3. Open `CAVER Analyst` module suite project.
4. Open `Cavities` module suite project (under `caver_plugins`, optional).
5. Edit `CAVER Analyst/Important Files/Per-user NetBeans Platform Config` (private/platform-private.properties) as follows:

```
user.properties.file=/home/xjurc/.netbeans/8.2/build.properties
nbplatform.active=nb731
```

##### Developing:
1. Clean and Build `CAVER Analyst` project.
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

## 3. Contributing

##### Guidelines:
* Create your own branch from `release2` and name it, e.g., `aj-bugfixing` for Adam Jurčík bugfixing purposes.
* Keep your branch synchronized, ideally by rebasing.
* Update versioning.
* Create a merge request (will be verified to merge and to build by [Jenkins](https://www.fi.muni.cz/~xjurc/jenkins/jobs.php)).

##### Versioning:
Modules are versioned using `x.y.z` pattern where `x` is release, `y` is API change
or feature and `z` is patch. When chaning a module version, it will be probably
necessary to update also the dependency version of the module which depends on
the changed module.
