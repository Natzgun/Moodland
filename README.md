# Moodland · Gestor de modpacks para Minecraft Java

<img width="1902" height="1060" alt="image" src="https://github.com/user-attachments/assets/cbe7d201-b5a4-405a-a044-f35dd96a9600" />


App de escritorio (Java 25 + JavaFX 25) para administrar tus mods, packs de texturas, shaders y optimizadores,
comprobar si son compatibles, estimar los FPS que dará tu equipo y exportar modpacks al **launcher oficial**
de Minecraft para jugarlos desde «Instalaciones».

## Ejecutar

```bash
./gradlew run                 # desarrollo
./gradlew shadowJar           # JAR único → build/libs/moodland-1.0.0.jar
java -jar build/libs/moodland-1.0.0.jar
```

Requisitos: **Java 25** (la misma versión que usa Minecraft 26.x). El JAR incluye JavaFX para Windows x64,
Linux x64 y macOS Apple Silicon. Para otras plataformas: `./gradlew shadowJar -PjavafxPlatforms=mac` (Mac Intel)
o `-PjavafxPlatforms=linux-aarch64`.

Opciones: `-Dmoodland.home=<carpeta>` (datos de la app, por defecto `~/.moodland`) y
`-Dmoodland.minecraft=<carpeta>` (por defecto se detecta `.minecraft` según el sistema operativo).

## Qué hace

| Sección | Función |
|---|---|
| Inicio de sesión | Cuentas locales (PBKDF2-SHA256 600k iteraciones, bloqueo tras 5 intentos). Vincula tu nombre premium (API de Mojang) para mostrar tu cabeza de jugador. |
| Biblioteca | Importa desde `.minecraft`, desde archivos o arrastrando. Lee `fabric.mod.json`, `quilt.mod.json`, `mods.toml`/`neoforge.mods.toml` (con jar-in-jar), `pack.mcmeta` (todos los formatos) y shaderpacks. Consulta cada archivo en Modrinth por SHA-1. |
| Modpacks | Elige versión de Minecraft, loader (Fabric/Quilt/Forge/NeoForge/Vanilla), mods, texturas (con prioridad) y un shader. Evalúa en vivo: loader, versión de Minecraft, dependencias, incompatibilidades (`breaks`), duplicados, cargador de shaders, formato de packs y versiones publicadas en Modrinth. «Añadir dependencias» las resuelve desde tu biblioteca. |
| Exportar | Crea `.minecraft/moodland/instances/<pack>` con sus mods/packs/shader, copia tu `options.txt`, activa texturas y shader, instala Fabric/Quilt si falta y añade un perfil a `launcher_profiles.json` (con copia `.moodland-backup`). En el launcher: *Instalaciones → «Moodland · nombre» → Jugar*. |
| Explorar | Busca en Modrinth filtrando por versión y loader; instala con sus dependencias obligatorias (verificando SHA-1). |
| Rendimiento | Detecta CPU/GPU/RAM (OSHI), puntúa el hardware y estima FPS promedio, rango, RAM recomendada y curva FPS vs. distancia de render. |

Las imágenes de Minecraft (bloques, ítems, panorama) se leen **de tu propia instalación** del juego; no se
distribuye arte de Mojang. Todas las respuestas de APIs se guardan en una caché en disco con TTL y se usan sin conexión.

## Arquitectura (Clean Architecture + SOLID)

```
domain/          Reglas puras, sin dependencias de frameworks
  model/           ContentItem, Modpack, GameTarget, Issue…
  compatibility/   VersionPredicate (rangos Fabric/SemVer/Maven) + una CompatibilityRule por chequeo (OCP)
  performance/     FpsEstimator, GpuRating, CpuRating, ImpactCatalog
  auth/            AuthService, Account
  port/            Interfaces (DIP): ContentLibrary, ProjectLookup, ProjectCatalog, LauncherInstaller…
application/     Casos de uso: LibraryService, ModpackService, CatalogService, GameVersionService
infrastructure/  Adaptadores: lectores de archivos, Modrinth, Mojang, Fabric/Quilt Meta, OSHI, JSON, caché, launcher
ui/              JavaFX + AtlantaFX: AppContext (composition root), Session, vistas
```

APIs públicas: Modrinth v2, Mojang piston-meta y perfiles, Fabric Meta, Quilt Meta, mc-heads.net.

## Pruebas

```bash
./gradlew test    # 66 pruebas: dominio, lectores, caché, exportación al launcher, repositorios, casos de uso
```

Stack: Gradle 9.9 (Kotlin DSL + version catalog), Java 25, JavaFX 25.0.5, AtlantaFX 2.1, Ikonli Feather,
Jackson 3, OSHI 7, JUnit 6, Shadow 9.
