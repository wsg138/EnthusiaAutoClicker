# Modrinth release checklist

## Existing client project
- Project: https://modrinth.com/mod/enthusia-autoclicker
- Version 1.3.3: separate Fabric, Forge and NeoForge uploads for Minecraft 26.3, Java 25.
- Fabric API required; Mod Menu optional.
- Do not delete, archive, overwrite or retag existing versions.
- Changelog: SDL 26.3 compatibility, reorganized settings, opt-in focus pause, server-advertised armor stand restriction, retained config/key bindings.
- Never claim universal server approval or anti-cheat protection.

## Proposed plugin project
- Title: Enthusia Server AutoClicker
- Proposed slug: enthusia-server-autoclicker (confirm availability)
- Summary: Server-side configurable autoclicking for permitted PvE and farming, with optional client-mod policy integration.
- Utility, server-side only, Paper.
- Source and issue tracker: https://github.com/wsg138/EnthusiaAutoClicker
- Commands: /autoclick, /autoclick <ticks>, /autoclick off, /autoclick status. Admin: /autoclick check <player>, /autoclick reload.
- Configurable target restrictions, movement and PvP safeguards; optional client mod. Handshake is not secure proof of compliance.
- Initial version: 1.1.0. Separate legacy Java 17 artifact and Paper 26.3 Java 25 artifact. Tag only verified game versions.
- Use the repository's actual license; confirm slug and ownership before submission.

## Publication gate
Verify all supported loader builds, runtime launches, policy default/off/on/reload/reset, manual input, click/hold and config upgrade. Check exact artifact hashes and CI. Do not publish candidates with outstanding blockers.

## Publishing access
Modrinth UI or authenticated API. For automation, configure a scoped token for version creation and, for the new project, project creation via an environment variable or GitHub Actions secret. Never put credentials in source or chat. Publish only after the release gate passes.
