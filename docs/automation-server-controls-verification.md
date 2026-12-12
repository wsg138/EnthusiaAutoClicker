Full client releaseJars build passed (20 JARs). Both Paper plugin builds passed.
95 client and 84 server test executions passed.
Exact Forge 26.3 client and Paper 26.3 plugin artifacts match successful live test:
automatic food disabled/allowed; armor stand eating disabled/allowed; pause-policy flags and player choice restored; legacy armor bit retained. Client exit 0.
Not a complete gameplay matrix: older client versions and latest Fabric/NeoForge policy gameplay not yet tested; legacy plugin automated tests only. Focus/menu force modes were checked as policy state, not as separate physical gameplay scenarios. Native Minecraft screens still suppress normal keybind processing; disabling menu pause does not override that. Previous native Windows startup instability unresolved.
Candidate artifacts only; no publishing or production deployment.

Server settings: client-policy.allow-automatic-eating, client-policy.allow-armor-stand-eating, client-policy.pause-on-focus-loss, client-policy.pause-in-menus. Pause modes: player-choice, required, disabled. Legacy bit 0 preserved.
