# NeoForge vanilla spawn 1.14.4
Base c273f5d · migration/Neo26.4 · ask-on-risk · forecast 200 lines

## Specs
S1. Permitir configurar y persistir el spawn de Overworld, Nether y End mediante /mw setspawn.
S2. Respetar el spawn personalizado del End al teletransportarse.
S3. Conservar la implementación existente de SafeTravel y SafeLanding de NeoForge. No fusionar íntegramente el PR de Fabric.
S4. Mantener Minecraft 26.4.1, NeoForge 26.4.1.7-beta y el mínimo actualmente declarado.
S5. Validar los comandos afectados, la persistencia tras reiniciar y el teletransporte seguro en dimensiones vanilla y personalizadas.
S6. Si las pruebas son satisfactorias, preparar la versión 1.14.4 con su JAR, changelog y commits correspondientes.

## Tasks
T1 [x] S1–S5 Spawn persistence, destination selection and restart checks · worker + parent · b37d60b
T2 [x] S4–S6 Conditional local release · worker + parent · 8a5899a

## Log
L1. Adapta las correcciones del PR #193 de Multiworld (https://github.com/IsaiahMC/multiworld/pull/193) al repositorio wally720/multiworld.

* Permitir configurar y persistir el spawn de Overworld, Nether y End mediante /mw setspawn.
* Respetar el spawn personalizado del End al teletransportarse.
* Conservar la implementación existente de SafeTravel y SafeLanding de NeoForge. No fusionar íntegramente el PR de Fabric.
* Mantener Minecraft 26.4.1, NeoForge 26.4.1.7-beta y el mínimo actualmente declarado.
* Validar los comandos afectados, la persistencia tras reiniciar y el teletransporte seguro en dimensiones vanilla y personalizadas.
* Si las pruebas son satisfactorias, preparar la versión 1.14.4 con su JAR, changelog y commits correspondientes.

L2. RED: isolated 1.14.3 dedicated server, seed 19/36, restart 8/23. All three vanilla writes returned 0; custom End tp replaced the saved destination. Local evidence: run/spawn1144/case-YzupUl.
L3. GREEN: ./gradlew check jar (9 smoke groups, 3s); run/spawn1144/case-CwfamJ (36/36 + 23/23 after restart, 26s), unconfigured info differential matched all 5 dimensions. Server-side test player; no GUI. Slice c273f5d..b37d60b: 281 authored lines; prior migration commits excluded.
L4. Independent review confirmed S1–S4. Extended probe closed portal coverage gap: 48/48 + 35/35 after restart in case-9BFS4K, including six real portal transitions with synthetic server players and explicit coordinate precedence.
L5. Release slice b37d60b..8a5899a: ./gradlew build passed in 2s; only version metadata differs from tested JAR. SHA-256 2352fe1441178076cd095ea66d7623accc412d1775f1fe2ebd87d24717d8f0c7. No publication.
