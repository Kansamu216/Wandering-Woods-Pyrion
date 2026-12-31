# Beta 1 checks

Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21

- Main mod 0.1.0-beta.1. The resource audit checked five locales, 206 recipes and 201 loot tables.
- 574 required GameTests passed without Create and with Create. An initial hit assertion in the legacy marlin lock test failed once. The test now distinguishes player position, partner registration, hit acceptance and armor. The failure did not recur in four Create runs. Its cause remains open.
- 651 required tests passed in the world generation run with Create, including scripted combat.
- Combat 0.1.0-beta.1 passed 26 standalone tests. Kinetics 0.3.0-beta.1 passed the bridge contract and archive checks.
- Client checks covered the main mod alone, the three JARs together and the three JARs with Create 6.0.11-346, Iris 1.8.12 and Sodium 0.6.13. Journal navigation, five languages and return from Ponder were checked. No shader performance claim is made.

Back up saves. This beta has not repeated all previous multiplayer, upgrade and manual survival tests. Report the mod list, steps to reproduce and relevant log excerpts with any issue.
