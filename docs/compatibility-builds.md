# Building the full compatibility release

The original releaseJars Gradle task builds the base version bands. Minecraft 1.21 patch releases have incompatible item cooldown, tooltip, key category and Forge event-bus APIs. The extra exact targets live in versions/1.21*; the early 26.1 Forge and NeoForge builds use the versions/26.x sources. Do not publish a single 1.21.x jar as compatible with every patch.

The additional Forge/NeoForge compatibility files were compiled against the official installed client APIs, avoiding regeneration of full patched source trees. tools/compat-targets.json pins the actual Forge and NeoForge releases used. For a rebuild, create isolated official loader installations for each listed game/loader version, with installer-generated libraries/ under <runtime-dir>/<game>-Forge and <runtime-dir>/<game>-NeoForge. Place the exact vanilla client dependencies under <runtime-dir>/<game>-Fabric/libraries/ and the official Minecraft client JAR under <game-cache>/<game>/minecraft-client.jar. The patched client JAR must match the requested loader version. Use verified official downloads; never include game or loader classes in the distribution.

Example (PowerShell):

    python tools/build_compat.py --runtime-dir runtime-lab/release-all --java21 'C:/Program Files/Java/jdk-21/bin/javac.exe' --java25 'C:/path/to/jdk-25/bin/javac.exe' --output-dir compat-jars all

The script compiles the exact project Java sources and packages only those classes plus the mod's resources. It expands version/loader metadata and writes the exact game resource pack format. A failed target exits nonzero. The official installed APIs are compilation inputs, not redistributed artifacts.

Additional Fabric builds:
- Minecraft 1.21: run the nested wrapper in versions/1.21 with :fabric:build on Java 21.
- Minecraft 1.21.2 through 1.21.10: use the root wrapper with -p versions/<version>/fabric build on Java 25; these standalone Loom projects compile Java 21 bytecode.
- Minecraft 26.1: run the root wrapper with :fabric-26.1:build -Platest_minecraft_version=26.1 -Platest_minecraft_version_label=26.1 -Platest_minecraft_version_range==26.1 -Platest_fabric_api_version=0.145.1+26.1 -Platest_modmenu_version=18.0.2 on Java 25.

Collect the base JARs and these additional outputs into the full release package. See the release verification matrix for exact upload tags. Never infer compatibility from a successful compile alone. Forge 1.21.2 has no official release; that combination is excluded.

The older compatibility targets retain version-local source copies for API isolation. The direct compile path was validated with real loader installations; the older full Gradle Forge development setup may still fail resolving mapped artifacts. The standalone builder is the supported route for these extra exact Forge/NeoForge targets.
