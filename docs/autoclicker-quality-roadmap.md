# Autoclicker quality roadmap

The release must remain a transparent PvE/accessibility utility, not an anti-cheat bypass. Keep existing config and controls stable, opt-in features off unless their previous default was on, and preserve published legacy artifacts.

## 26.3 release gate
- Confirm all three loader builds and metadata.
- Verify policy allowed/disabled/reload/reset, and no-plugin behavior, in real client sessions. A policy-aware client is cooperative, not an enforcement boundary against modified clients.
- Verify real attacks in click and hold modes, manual attack while restricted, focus option on/off, GUI at several scales, server command lifecycle, disconnect and timed runs.
- Investigate intermittent native startup access violations; do not publish until evidence supports readiness.
- Maintain legacy server artifact and current client versions.

## Next isolated quality increments
1. HUD: optional, minimal status indicator, active mode, interval and time remaining, movable position and scale. Off by default to preserve existing appearance.
2. Presets: named user-created profiles with explicit apply/save; preserve the existing default profile and config; no surprise changes on update.
3. Per-server profiles: optional local-only settings keyed by normalized server address; global fallback; no auto-enable on connection; server restrictions always win.
4. Server policy expansion: explicit allowed features and minimum interval, with versioned optional protocol, live updates, clear reason and no-plugin fallback. Retain previous protocol compatibility. Do not silently alter saved player preferences.
5. Safety and inventory: test the existing durability guard, food/restock and stop conditions; improve messages and settings guidance without changing existing defaults.
6. Accessibility: separate toggle controls and clear labels, test keyboard navigation, tooltips, small GUI scales and screen reader/narrator compatibility.

Port the policy to older supported loader bands as a separate reviewed compatibility change; old public releases remain downloadable.
