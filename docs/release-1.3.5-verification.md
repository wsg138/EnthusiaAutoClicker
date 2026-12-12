# Release 1.3.5 verification

Enthusia AutoClicker 1.3.5 / EnthusiaServerAutoClicker 1.1.1
23 client JARs + 2 Paper plugin JARs.
All client JARs passed real launch, join, mining and settings checks at their build target; 26.3 also tested policy integration in gameplay.
The 1.21.11 JARs were retagged after testing; ZIP entries are identical except loader metadata.
Paper 1.20.4: startup, reload, join and client gameplay with plugin present. Paper 26.3: policy gameplay.

UPLOAD TAGS (verified versions only; do not assume other patch versions):
EnthusiaAutoClicker-1.20-Fabric.jar | Minecraft 1.20 | Fabric
EnthusiaAutoClicker-1.20-Forge.jar | Minecraft 1.20 | Forge
EnthusiaAutoClicker-1.20.1-Fabric.jar | Minecraft 1.20.1 | Fabric
EnthusiaAutoClicker-1.20.1-Forge.jar | Minecraft 1.20.1 | Forge
EnthusiaAutoClicker-1.20.2-1.20.4-Fabric.jar | Minecraft 1.20.2; 1.20.3; 1.20.4 | Fabric
EnthusiaAutoClicker-1.20.2-1.20.4-Forge.jar | Minecraft 1.20.2; 1.20.3; 1.20.4 | Forge
EnthusiaAutoClicker-1.20.5-1.20.6-Fabric.jar | Minecraft 1.20.5; 1.20.6 | Fabric
EnthusiaAutoClicker-1.20.5-1.20.6-Forge.jar | Minecraft 1.20.6 | Forge
EnthusiaAutoClicker-1.21.1-Fabric.jar | Minecraft 1.21.1 | Fabric
EnthusiaAutoClicker-1.21.1-Forge.jar | Minecraft 1.21.1 | Forge
EnthusiaAutoClicker-1.21.1-NeoForge.jar | Minecraft 1.21.1 | NeoForge
EnthusiaAutoClicker-1.21.11-Fabric.jar | Minecraft 1.21.11 | Fabric
EnthusiaAutoClicker-1.21.11-Forge.jar | Minecraft 1.21.11 | Forge
EnthusiaAutoClicker-1.21.11-NeoForge.jar | Minecraft 1.21.11 | NeoForge
EnthusiaAutoClicker-26.1.x-Fabric.jar | Minecraft 26.1.1; 26.1.2 | Fabric
EnthusiaAutoClicker-26.1.x-Forge.jar | Minecraft 26.1.2 | Forge
EnthusiaAutoClicker-26.1.x-NeoForge.jar | Minecraft 26.1.2 | NeoForge
EnthusiaAutoClicker-26.2-Fabric.jar | Minecraft 26.2 | Fabric
EnthusiaAutoClicker-26.2-Forge.jar | Minecraft 26.2 | Forge
EnthusiaAutoClicker-26.2-NeoForge.jar | Minecraft 26.2 | NeoForge
EnthusiaAutoClicker-26.3-Fabric.jar | Minecraft 26.3 | Fabric
EnthusiaAutoClicker-26.3-Forge.jar | Minecraft 26.3 | Forge
EnthusiaAutoClicker-26.3-NeoForge.jar | Minecraft 26.3 | NeoForge

Paper plugin: EnthusiaServerAutoClicker.jar | 1.20.4 | Paper
Paper plugin: EnthusiaServerAutoClicker-26.3.jar | 26.3 | Paper

Known coverage gap: old 1.21.x artifact failed startup on 1.21.1; dedicated 1.21.1 JARs now pass. The replacement 1.21.11 metadata is exact. Do not tag the remaining 1.21 patch releases until they are independently built/tested. Other untested patches and Quilt are not certified. Previously published files are untouched.
Full previous advertised version coverage is NOT yet restored. Do not publish as a universal update. PRs remain unmerged.
Native GUI input processing is not bypassed by menu pause setting. Client policy is cooperative, not anti-cheat enforcement.
Older-loader tests use a lab-only in-memory input test agent (not distributed). Test servers were stopped.
