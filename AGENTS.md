# Harmony Client — Development Guidelines

## Project Identity

- Name: Harmony Client
- Brand: Harmony
- Initial version: 0.1.0-alpha
- Target Minecraft version: 1.21.11
- Mod loader: Fabric
- Language: Java 21
- Build system: Gradle with Fabric Loom
- Base package: dev.harmony.client
- Platforms: Windows and Linux

Harmony is a premium Minecraft PvP and performance client
focused on exceptional responsiveness, visual consistency,
modularity, stability, and integrated music playback.

## Core Principles

1. Performance is a primary requirement.
2. Stability takes priority over feature quantity.
3. Every module must be independently configurable.
4. Avoid unnecessary dependencies and abstractions.
5. Never sacrifice compatibility for cosmetic features.
6. Do not implement unfair competitive advantages.
7. Never claim functionality that has not been implemented.
8. Never fabricate benchmark results.
9. Prefer maintainable solutions over temporary hacks.

## Development Rules

- Inspect the existing repository before making changes.
- Verify Minecraft, Fabric, Loom and mapping compatibility.
- Use real APIs available for the target Minecraft version.
- Never invent methods, classes, mappings or dependencies.
- Do not silently change the target Minecraft version.
- Do not rewrite unrelated working code.
- Avoid deprecated APIs where supported alternatives exist.
- Keep client-side code separate from common code.
- Use descriptive class, method and variable names.
- Do not leave placeholder implementations in finished features.
- Run the appropriate build and tests after every major change.
- Report unresolved errors and untested functionality.
- Never commit credentials, tokens or personal information.

## Architecture

Organize the client into cohesive packages:

dev.harmony.client
├── HarmonyClient
├── core
│   ├── event
│   ├── module
│   ├── setting
│   ├── config
│   └── input
├── module
│   ├── combat
│   ├── hud
│   ├── visual
│   ├── performance
│   └── utility
├── ui
│   ├── screen
│   ├── component
│   ├── layout
│   ├── theme
│   └── animation
├── render
├── audio
├── integration
├── mixin
└── util

Adjust this structure only when a clear technical reason exists.

## Module System

Every module should support:

- Unique persistent identifier
- Display name
- Description
- Category
- Enabled state
- Configurable keybind
- Typed settings
- Enable and disable lifecycle
- Configuration persistence

Modules must not directly depend on unrelated modules.
Shared functionality belongs in dedicated services.

Disabled modules must avoid unnecessary processing.

## Settings System

Support the following setting types:

- Boolean
- Integer
- Decimal
- Enum
- Color
- Keybind
- String

Settings must support validation, default values, persistence
and optional visibility conditions.

Avoid duplicating setting logic across modules.

## Event System

Prefer Fabric events where suitable.

Introduce custom events only when required.

The event system must:

- Support predictable listener registration.
- Prevent duplicate subscriptions.
- Avoid unnecessary allocations in hot paths.
- Respect module lifecycle.
- Document thread-safety guarantees.
- Avoid reflection-heavy runtime dispatch.

## Configuration

Use versioned JSON configuration files.

Store configurations under the Minecraft configuration directory
inside a dedicated Harmony directory.

Requirements:

- Atomic writes where supported.
- Safe handling of malformed configuration.
- Sensible defaults.
- Backward-compatible migrations where practical.
- Debounced saving.
- No disk access on every rendered frame.
- Preserve valid settings when another setting is malformed.

## Performance Requirements

Optimize for frame-time consistency, not only average FPS.

Avoid:

- Per-frame object allocation where practical.
- Unnecessary string formatting in render loops.
- Repeated file access.
- Excessive event dispatch.
- Blocking operations on the render thread.
- Unbounded caches.
- Unnecessary background threads.
- Expensive effects enabled by default.
- Excessive logging in hot paths.

Use caching only when invalidation is clearly defined.

Performance changes must be justified through profiling or
measurable improvements rather than assumptions.

Never use System.gc() as a performance optimization.

## Rendering

Create a reusable rendering abstraction compatible with the
target Minecraft rendering architecture.

Support:

- Rectangles
- Rounded rectangles
- Borders
- Text
- Icons
- Clipping
- Gradients
- Opacity
- GUI scaling
- Frame-rate-independent animations

Preserve Minecraft rendering state correctly.

Avoid legacy OpenGL calls that conflict with modern rendering.

Support graceful degradation for lower-end hardware.

## Visual Identity

Harmony should feel like premium desktop software.

Default palette:

- Background: #0B0B0E
- Surface: #141419
- Elevated surface: #1C1C23
- Border: #292932
- Primary text: #F4F4F5
- Secondary text: #94949F
- Accent: #8B5CF6

Design principles:

- Minimal and consistent.
- Clear typography.
- Generous but efficient spacing.
- Restrained animations.
- No excessive glow.
- No unnecessary blur.
- No excessive gradients.
- No visual clutter.
- Configurable accent color.
- Consistent component dimensions.

All animations and expensive visual effects must be configurable.

## PvP Features

Harmony focuses on legitimate competitive gameplay.

Allowed feature categories include:

- HUD customization
- Equipment information
- Input visualization
- Client-side visual customization
- Performance improvements
- Accessibility
- Locally available gameplay statistics

Do not implement:

- Automated combat
- Aim assistance
- Reach modification
- Packet manipulation for competitive advantage
- Anti-cheat bypasses
- Hidden player information
- Automated inventory actions for competitive advantage

Document features that may be restricted by individual servers.

## Music Integration

Music playback must eventually support a shared service
between the launcher and Minecraft client.

Requirements:

- Non-blocking playback controls.
- Play, pause, next and previous.
- Volume control.
- Track metadata.
- Playback position.
- Album artwork where available.
- Local audio support.
- Authorized external provider integrations.
- Graceful handling when the music service is unavailable.

Never embed API secrets in distributed binaries.

Do not block Minecraft's render thread with network requests
or audio decoding.

## Launcher Integration

The client must remain independently usable during development.

Do not require the standalone launcher to run the Fabric mod.

Future launcher communication should use a documented,
versioned local interface with appropriate access controls.

Support legitimate Microsoft authentication and offline play
without bypassing ownership verification.

## Dependencies

Before introducing a dependency:

1. Verify target-version compatibility.
2. Check its license.
3. Determine whether it is necessary.
4. Consider runtime overhead.
5. Document why it is required.

Do not bundle third-party mods without redistribution permission.

## Testing

Test relevant functionality under:

- Main menu
- Singleplayer
- Multiplayer
- World transitions
- Disconnect and reconnect
- Different GUI scales
- Window resizing
- Module enable and disable
- Configuration reload
- Resource reload
- Missing optional integrations

Use automated tests for logic that does not require Minecraft.

## Completion Criteria

A task is complete only when:

- Requested functionality is implemented.
- The project builds successfully.
- Relevant tests have been executed where possible.
- Known limitations are documented.
- No unrelated functionality has been broken.
- No unnecessary placeholder code remains.

After each task, report:

- Implemented features
- Created and modified files
- Build and test results
- Known limitations
- Recommended next development task

Do not proceed to the next development phase automatically.