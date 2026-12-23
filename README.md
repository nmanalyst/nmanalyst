# NMAnalyst

NMAnalyst is a desktop application for the interactive visual analysis of protein normal modes. It links the intrinsic motions of a protein to the opening and closing of its tunnels.

NMAnalyst is based on CAVER Analyst.

## Licences

NMAnalyst is free software under the GNU General Public License, version 3 only, with an added permission for the CAVER libraries and the MMTK data files it includes. The licences, side by side:

- NMAnalyst: the GNU General Public License, version 3 only, with the added permission ([nmanalyst/LICENSE.txt](nmanalyst/LICENSE.txt)).
- The MMTK amino acid data files: CeCILL-C ([nmanalyst/licenses/CECILL-C.txt](nmanalyst/licenses/CECILL-C.txt)).
- MUSTANG, the structural alignment program: the BSD 3-Clause License ([nmanalyst/licenses/Mustang-COPYING.txt](nmanalyst/licenses/Mustang-COPYING.txt)).

LICENSE, at the top of this repository, holds the GNU General Public License, version 3, as published; nmanalyst/LICENSE.txt holds NMAnalyst's copyright notice and the added permission, followed by the same licence, and every package carries it. The CAVER libraries are included as compiled files with the written permission of their copyright holder; CAVER's source code is not part of this repository. Every bundled component and its licence are listed in nmanalyst/THIRD-PARTY-NOTICES.txt.

## Features

- Normal modes computed from a protein structure with an elastic network model.
- Residue fluctuations for one structure, or compared across several aligned structures.
- Residue cross-correlations, as a matrix and as sticks on the structure.
- Single modes ranked by their effect on a chosen tunnel.
- Combinations of up to six modes, ranked by how much they open the tunnel's gate.
- Trajectories of single and combined modes, with all-atom frames that can be exported.

NMAnalyst does not compute tunnels: that code was removed for licensing reasons. Tunnels and tunnel trajectories are imported, for example from CAVER 3.0 results.

## Download and requirements

Packages for macOS, Windows and Linux are on the project page, https://nmanalyst.github.io/. Each package holds a READ-ME-FIRST.txt with the steps to start it.

NMAnalyst needs Java 8 (64-bit), which is not included in the packages.

The user guide opens from the application's Help menu.

## Building from source

1. Install what the build needs:
   - A 64-bit JDK 8 (the JDK, not the JRE), for example Eclipse Temurin 8 from https://adoptium.net/temurin/releases/?version=8.
   - On a Mac with Apple silicon, Azul Zulu 8 for ARM (https://www.azul.com/downloads/?version=java-8-lts&package=jdk) runs natively; Temurin 8 runs there only through Rosetta 2.
   - Apache NetBeans 12.4 from https://netbeans.apache.org/download/nb124/nb124/: take its binary zip, `netbeans-12.4-bin.zip`, and unzip it in your Downloads folder. NetBeans brings Ant; the build needs nothing else and no network.
   - On Windows, Extract All proposes Downloads\netbeans-12.4-bin: delete \netbeans-12.4-bin from the path before you press Extract, so that Downloads\netbeans\harness exists.
   - On Windows, Git for Windows with its default settings; type every command below in Git Bash.
2. Get the source with the two commands below (install Git first if `git` is missing), or with GitHub's Download ZIP, unzipped, whose folder is `nmanalyst-main`; then go to the `nmanalyst` folder inside it.

   ```
   git clone https://github.com/nmanalyst/nmanalyst.git
   cd nmanalyst/nmanalyst
   ```

3. In the same terminal, which you keep for the next steps, tell the build where the JDK and NetBeans are. On macOS the first line finds the JDK itself; on Windows and Linux, replace what follows `JAVA8_HOME=` with the JDK's folder (the one holding `bin/javac`) in double quotes, for example `"/c/Program Files/Eclipse Adoptium/jdk-8.0.xxx-hotspot"` on Windows. If NetBeans is not unzipped in your Downloads folder, change the second line's path to it.

   ```
   export JAVA8_HOME="$(/usr/libexec/java_home -v 1.8)"
   export NB_HARNESS="$HOME/Downloads/netbeans/harness"
   ```

4. Build the application with the line for your system; it takes a few minutes and ends with `BUILD SUCCESSFUL`. On macOS the first line makes `dist/nmanalyst.app`; on Windows and Linux the second makes `dist/nmanalyst.zip`.

   ```
   bash build-nma.sh clean build-mac
   bash build-nma.sh clean build-zip
   ```

5. Start it. On macOS, type the line below. On Windows and Linux, unzip `dist/nmanalyst.zip` and start `bin/nmanalyst64.exe` (Windows) or `bin/nmanalyst` (Linux) in the unzipped folder. `READ-ME-FIRST.txt`, in this `nmanalyst` folder, tells how the application finds its Java 8.

   ```
   open dist/nmanalyst.app
   ```

6. Optional: run it from NetBeans. Start NetBeans with the line below (on Windows, `bin/netbeans64.exe` in place of `bin/netbeans`), choose File > Open Project, open this `nmanalyst` folder, then choose Run > Run Project.

   ```
   "$NB_HARNESS/../bin/netbeans" --jdkhome "$JAVA8_HOME"
   ```

The repository also holds NMAnalyst's unit tests.

## Citing NMAnalyst

The article that describes NMAnalyst 1.0 is not yet published; its reference will be added here when it is. Until then, cite the software itself: [its GitHub page](https://github.com/nmanalyst/nmanalyst) shows the citation under "Cite this repository".

## Authors

NMAnalyst is developed and maintained by Pierre Bedoucha and Jan Byška, University of Bergen.
