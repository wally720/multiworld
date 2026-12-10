# Multiworld: migración a NeoForge 26.4

## Objetivo

Portar Multiworld de IsaiahMC a **Minecraft Java 26.4 con NeoForge**, para probarlo en MCSquad. La versión 1.14.2 del proyecto original incluye Fabric/Quilt para 26.3; el módulo NeoForge más reciente del código base apunta a Minecraft 1.21.10. No se presupone compatibilidad con los mundos ni con los datos del servidor.

## Punto de partida

- Upstream: [IsaiahMC/multiworld](https://github.com/IsaiahMC/multiworld), rama `master`.
- Rama de trabajo: `feature/neoforge-26.4`.
- Comparar `Multiworld-Common`, `fabric/Multiworld-Fabric-26.3` y `neoforge/Multiworld-NeoForged-1.21.10`. Usar el módulo NeoForge como referencia de integración y el de Fabric para reconocer cambios recientes de Minecraft; no copiar las dependencias de Fabric al módulo nuevo.
- Usar Java 25 y fijar una versión exacta de NeoForge 26.4.x verificada en el [Maven oficial](https://maven.neoforged.net/releases/net/neoforged/neoforge/). Anotar si es beta y conservar la licencia y los avisos del original.

## Orden de trabajo

1. Añadir un módulo separado de NeoForge 26.4, sin romper los módulos previos. Conseguir que compile y arranque en servidor dedicado, con solo las dependencias necesarias.
2. Portar registro de comandos, permisos y ciclo de vida de mundos. Probar crear, listar, teletransportarse, descargar y recargar un mundo. Verificar que mundos y configuración persistan tras reiniciar.
3. Cubrir el requisito de MCSquad: **un mundo de exploración regenerable sin perder el estado de los jugadores**. Verificar si existe regeneración en el código base; si no, tratarla como una función adicional, no como una capacidad ya portada. Probar solo sobre una copia desechable con respaldo: proteger el mundo principal y evacuar jugadores antes de regenerar; comprobar el caso de un jugador desconectado dentro del mundo de exploración y su retorno seguro.
4. Hacer una prueba manual con dos jugadores y el modpack de MCSquad. Comparar inventario, XP, avances y datos de otros mods que deban persistir, como saldo y datos del teléfono, antes y después de cambiar de mundo, regenerarlo y reiniciar el servidor.

**Listo para probar:** JAR reproducible, servidor dedicado funcional y evidencia de las pruebas anteriores. **Producción queda fuera de esta preparación:** no publicar binarios ni cambiar el servidor hasta validar el pack y el respaldo en una copia.
