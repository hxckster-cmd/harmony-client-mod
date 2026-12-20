# Harmony Client

Harmony Client 0.1.0-alpha is a client-side Fabric mod for Minecraft 1.21.11. This release provides the module foundation and a local action-bar demo.

## Requirements and build

| Component | Version |
| --- | --- |
| Minecraft | 1.21.11 |
| Fabric Loader | 0.18.4 |
| Fabric API | 0.141.4+1.21.11 |
| Mappings | Official Mojang mappings for Minecraft 1.21.11 |
| Fabric Loom | 1.14.10, remapping plugin |
| Gradle | 9.2.1 via the included wrapper |
| Java | JDK 21 |

Set `JAVA_HOME` to a JDK 21 installation. Run these commands from the repository root. The first build downloads the pinned toolchain dependencies and Minecraft artifacts.

| Task | Windows PowerShell | Linux |
| --- | --- | --- |
| Build and run unit tests | `.\gradlew.bat build` | `sh ./gradlew build` |
| Run unit tests | `.\gradlew.bat test` | `sh ./gradlew test` |
| Start a development client | `.\gradlew.bat runClient` | `sh ./gradlew runClient` |

Install `build/libs/harmony-client-0.1.0-alpha.jar` and Fabric API into the `mods` folder of a Minecraft 1.21.11 Fabric client profile. Apply the rules of the servers you play on. The demo displays only local text and sends no messages or gameplay updates to the server.

The build uses Fabric Loader and Fabric API (Apache-2.0) for mod loading and client hooks. Logging and JSON use Minecraft's bundled SLF4J and Gson. JUnit Jupiter (EPL-2.0) runs the JVM tests and stays out of the distributed mod.

## Try the demo

1. Launch the client and enter a world. Harmony Demo starts disabled.
2. Press **H** to enable it and display “Harmony Demo enabled” in the action bar. Press **H** again to disable it. Bindings can be changed in **Options → Controls → Key Binds → Harmony Client**.
3. Leave it enabled and exit Minecraft normally. Relaunch and join a world to see the saved enabled state take effect.
4. With Minecraft closed, edit `config/harmony/modules.json`. Set `modules.lifecycle_demo.settings.message` to your own text or set `show_on_join` to `false` to keep the message limited to enabling in a world. Relaunch to load your changes. The development client stores the file under `run/config/harmony/`.

```json
{
  "version": 1,
  "modules": {
    "lifecycle_demo": {
      "enabled": false,
      "keybind": "key.keyboard.h",
      "settings": {
        "show_on_join": true,
        "message": "Harmony Demo enabled"
      }
    }
  }
}
```

Harmony reads settings on client startup. A missing version is treated as the version 0 form of the same module structure. Invalid individual fields keep their defaults while valid fields load. Unknown fields and unregistered modules survive a save. If the document is unreadable or uses an unsupported version, Harmony logs a warning and leaves the file intact for that run. Changes are debounced for 500 ms, written by a background worker, and flushed on normal exit. Harmony's JSON binding is applied when Minecraft starts, and changes through Controls are saved back to JSON.

## Architecture

- `HarmonyClient` registers modules and connects Fabric startup, tick, world join, and shutdown callbacks. Harmony uses a single SLF4J logger.
- `core.module` owns registration, categories, lifecycle, and module change notifications. Each module owns its metadata, settings, and keybind. To add a module, define one under `module/<category>`, register it in `HarmonyClient` before registration closes, and add its binding translation. Keep module and setting IDs stable across releases.
- `core.setting` implements boolean, integer, decimal, enum, ARGB color, keybind, and string values with validation, defaults, JSON encoding, and optional visibility predicates.
- `core.event` provides client-thread-only events with ordered delivery and duplicate subscription checks. Subscriptions created with `Module.listen` in `onEnable` are closed on disable, failed enable, and shutdown.
- `core.input` bridges Harmony settings with Minecraft key mappings. `core.config` snapshots client-thread state and writes versioned JSON. Shutdown saves the wanted enabled states before tearing down live modules.

The JVM tests cover settings, event dispatch, module transitions, and configuration recovery and persistence. Use `runClient` to check the title screen, a singleplayer world, multiplayer reconnects, key rebinding, GUI scales, resizing, and resource reload. Config file edits take effect on restart. The demo uses Minecraft's action bar and standard Controls.
