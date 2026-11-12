# Hackers & Slashers: Effect & VFX Creation Guide

Welcome to the definitive guide for authoring visual effects (VFX), 3D models, procedural particle shapes, and custom audio for Hackers 'n Slashers (HnS) using **HnScript** (`.hns`).

This guide teaches datapack creators how to leverage the visual suite to craft cinematic abilities—such as ground slashes, slash waves, rift impacts, and awakened movesets.

---

## Table of Contents
1. [Visual Suite Overview](#1-visual-suite-overview)
2. [Procedural Particle Shapes (`spawnParticleShape`)](#2-procedural-particle-shapes)
   - [Line (Dash Paths & Slashes)](#line-shape)
   - [Arc (Crescent Swings & Cleaves)](#arc-shape)
   - [Circle & Ring (Impact Boundaries & Shockwaves)](#circle--ring-shape)
   - [Burst (Explosions & Impact Sparks)](#burst-shape)
3. [Targeted Particles (`spawnSingleParticle`)](#3-targeted-particles)
4. [Ephemeral 3D VFX Entities (`spawnVfxEntity`)](#4-ephemeral-3d-vfx-entities)
5. [Blockbench Workflow Tutorial](#5-blockbench-workflow-tutorial)
   - [Setting Up the Project](#setting-up-the-project)
   - [Pivots & Mesh Design for VFX](#pivots--mesh-design-for-vfx)
   - [Keyframing VFX Animations](#keyframing-vfx-animations)
   - [Exporting & Directory Placement](#exporting--directory-placement)
6. [Dynamic Audio & SFX Workflow](#6-dynamic-audio--sfx-workflow)
   - [Mono `.ogg` Requirements](#mono-ogg-requirements)
   - [Asset Directory Structure](#asset-directory-structure)
   - [Playing Positional Audio](#playing-positional-audio)
7. [Stance Redirection (`redirectFightstyle`)](#7-stance-redirection)
8. [Master Tutorial: Recreating Yone's Fate Sealed](#8-master-tutorial-recreating-yones-fate-sealed)

---

## 1. Visual Suite Overview

HnScript provides native procedural actions that execute during combat events (`onAbilityCast`, `onAbilityTick`, `onAbilityEnd`, `onAttackHit`, etc.).

All visual actions are safe, network-synchronized between server and client, and support both native Minecraft particles and dynamic custom textures loaded from datapacks.

---

## 2. Procedural Particle Shapes

The `spawnParticleShape` action calculates 3D geometrical curves and spawns particle points along that curve.

### Common Parameters

| Parameter | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `shape` | String | `"line"` | `"line"`, `"arc"`, `"circle"`, `"ring"`, `"burst"` |
| `particle` | String | *required* | ResourceLocation of the particle (e.g. `"minecraft:crit"`) |
| `offset` | Array `[x, y, z]` | `[0, 0.1, 0]` | Offset relative to anchor origin |
| `density` / `count` | Number | `16` | Total particle points along the shape |
| `speed` | Number | `0.0` | Emission velocity of individual particles |
| `yaw` | Number | *player yaw* | Explicit horizontal rotation override in degrees |

---

### Line Shape
Spawns a directional line of particles projecting forward from the player's view direction or specified yaw. Ideal for dash trails, linear ground tears, and thrust previews.

```hns
spawnParticleShape {
    shape = "line"
    particle = "minecraft:sweep_attack"
    length = 12.0
    density = 24
    offset = [0.0, 0.15, 0.0]
}
```

### Arc Shape
Spawns a crescent arc centered on the player's horizontal aim. Perfect for horizontal slashes, cleave indicators, and sweeping swings.

```hns
spawnParticleShape {
    shape = "arc"
    particle = "minecraft:crit"
    radius = 3.5
    arcAngle = 140.0 // Arc span in degrees
    density = 20
    offset = [0.0, 1.0, 0.0]
}
```

### Circle & Ring Shape
Spawns a closed circle or ring around the origin. Ideal for ground impact rings, domain expansion boundaries, and charging auras.

```hns
spawnParticleShape {
    shape = "ring"
    particle = "minecraft:flame"
    radius = 4.5
    density = 32
    offset = [0.0, 0.1, 0.0]
}
```

### Burst Shape
Spawns particles with alternating radii, creating a starburst or radial flash effect.

```hns
spawnParticleShape {
    shape = "burst"
    particle = "minecraft:firework"
    radius = 2.5
    density = 16
    offset = [0.0, 1.2, 0.0]
}
```

---

## 3. Targeted Particles

Use `spawnSingleParticle` when you need exact control over particle emission point, directional velocity, and dispersion:

```hns
spawnSingleParticle {
    particle = "minecraft:flash"
    count = 1
    offset = [0.0, 1.0, 0.5]
    velocity = [0.0, 0.1, 0.0]
    speed = 0.05
}
```

---

## 4. Ephemeral 3D VFX Entities (`spawnVfxEntity`)

When flat 2D particles are not enough, `spawnVfxEntity` summons an ephemeral `DummyVfxEntity`. This entity renders a 3D model, textured billboard plane, or mesh animation at exact world coordinates, with automatic lifecycle decay. It is strictly visual and does not handle combat logic or damage.

```hns
spawnVfxEntity {
    model = "fannamod:ground_slash"      // Texture or model identifier
    animation = "fannamod:slash_burst"   // Optional animation sequence
    duration = 40                        // Lifetime in game ticks (2 seconds)
    scale = 1.8                          // Scale multiplier
    orientation = "ground"               // "ground", "upright", or "billboard"
    pitch = 0.0                          // Optional pitch tilt in degrees
    roll = 0.0                           // Optional roll angle in degrees
    offset = [0.0, 0.0, 2.0]             // Spawned 2 blocks ahead of player
}
```

### Supported Parameters

- `model`: Resource identifier mapping to a texture in `data/<namespace>/assets/textures/<model>.png` or custom model.
- `animation`: Keyframe animation identifier.
- `duration` / `lifetime`: Ticks before the entity automatically despawns (fading alpha over its final ticks).
- `scale`: Scaling factor for geometry rendering.
- `orientation`: `"ground"` (flat on the ground), `"upright"` (facing viewer horizontally like a wall/pillar), or `"billboard"` (full camera-facing billboard). Defaults to `"ground"`.
- `pitch`: Pitch angle adjustment in degrees.
- `roll`: Roll angle adjustment in degrees.
- `offset`: `[x, y, z]` local offset rotated by the player's yaw.
- `snapToGround`: When `true`, casts a downward raycast to align the decal flush to uneven terrain tops (defaults to `true` for `"ground"` orientation).

---

## 5. Blockbench Workflow Tutorial

You can craft custom ground slashes, ethereal blades, shockwave rings, and impact spikes in **Blockbench**.

### Setting Up the Project
1. Open Blockbench.
2. Choose **Generic Model** or **Java Block/Item**.
3. Set project resolution to standard pixel density (e.g. `64x64` or `128x128`).

### Pivots & Mesh Design for VFX
> [!IMPORTANT]
> **Always position the Root Pivot at `(0, 0, 0)`!**
> For ground effects (slashes, spikes, cracks), ensure the bottom of the mesh aligns with `Y = 0`. This guarantees the effect sits flush against the ground without clipping into the floor.

1. **Planes & Billboards:**
   - Create thin cubes or flat planes (`thickness = 0`) representing the slash curve.
   - UV-unwrap the texture with smooth gradients or alpha transitions toward the edges.
2. **Spikes & Geo Formations:**
   - Model low-poly crystals, earth spikes, or energy pillars erupting from the base.

### Keyframing VFX Animations
If using Blockbench's Animation tab:
1. **Frame 0 (Start):**
   - Scale: `[0.0, 0.0, 0.0]` or position submerged below `Y = -1.0`.
2. **Frame 4 (Burst):**
   - Scale: `[1.2, 1.5, 1.2]` (overshoot for snappy impact).
3. **Frame 8 (Sustain):**
   - Scale: `[1.0, 1.0, 1.0]`.
4. **Frame 20 (Fade Out):**
   - Fade alpha or rotate out.

### Exporting & Directory Placement
1. Export the texture file as `.png`.
2. Place the texture file inside your datapack:
   ```
   data/
   └── mypack/
       └── assets/
           └── textures/
               └── ground_slash.png
   ```
3. In HnScript, reference it directly:
   ```hns
   spawnVfxEntity {
       model = "mypack:ground_slash"
   }
   ```
   *The mod's Virtual Resource Pack automatically serves this texture to the game engine!*

---

## 6. Dynamic Audio & SFX Workflow

Thanks to the **Virtual Resource Pack (VRP)**, you do **not** need a separate client resource pack to play custom sounds. Your datapack provides both logic and audio!

### Mono `.ogg` Requirements
> [!WARNING]
> **Always export your sound files in MONO `.ogg` format!**
> Minecraft's OpenAL sound engine only applies 3D spatial attenuation (distance, left/right stereo panning) to single-channel (mono) audio. Stereo `.ogg` files will play at equal volume everywhere regardless of distance.

### Asset Directory Structure
Place your `.ogg` audio files directly in:
```
data/
└── mypack/
    └── assets/
        └── sounds/
            └── ultimate_slash.ogg
```

### Playing Positional Audio
The sound is automatically indexed as `mypack:ultimate_slash`. Play it inside any event block:

```hns
playSound {
    sound = "mypack:ultimate_slash"
    volume = 1.0
    pitch = 0.95
}
```

---

## 7. Stance Redirection (`redirectFightstyle`)

For transformational ultimates (e.g. Devil Trigger, Bankai, Awakened Stance), use `redirectFightstyle` to temporarily swap the player's active weapon moveset and stances for the duration of the ability.

### Safety Guarantee: Depth-1 Lock
HnScript enforces a **Depth-1 Safety Lock**: a redirected fight style cannot trigger another redirect. This guarantees zero recursion or moveset lockups.

```hns
ultimate {
    id = "mypack:awakened_form"
    duration = 200 // 10 seconds
    
    events {
        onAbilityCast {
            // Swap to enhanced moveset
            redirectFightstyle {
                style = "mypack:greatsword_awakened"
            }
            playSound {
                sound = "mypack:transformation"
            }
        }
        
        onAbilityEnd {
            // Revert back to default weapon style
            resetFightstyle {}
        }
    }
}
```
*(Note: If the player switches weapons, drops the weapon, or dies, `resetFightstyle` is called automatically by `UltimateManager`!)*

---

## 8. Master Tutorial: Recreating Yone's Fate Sealed

Here is a complete, production-ready `.hns` script showcasing all features working together:
1. Spawns linear ground slash telegraph particles.
2. Dashes the player forward through targets with impulse.
3. Spawns an ephemeral 3D slash rift (`DummyVfxEntity`) that pulls all struck enemies together.
4. Deals area damage and plays custom spatial slice sound.
5. Awakens the katana moveset for 6 seconds.

```hns
static var DASH_DISTANCE = 14.0
static var RIFT_DAMAGE = 35.0

ultimate {
    id = "fannamod:fate_sealed"
    duration = 120 // 6 seconds
    requiredStylePoints = 100
    consumeAllStyle = true
    freezeEnergyDecay = true

    events {
        onAbilityCast {
            // 1. Play windup sound
            playSound {
                sound = "fannamod:sword_sheathe_click"
                volume = 1.0
                pitch = 1.0
            }

            // 2. Linear telegraph trail on the ground
            spawnParticleShape {
                shape = "line"
                particle = "minecraft:crit"
                length = 14.0
                density = 28
                offset = [0.0, 0.15, 0.0]
            }

            // 3. Dash player forward through targets
            applyImpulse {
                xyz = [0.0, 0.0, 1.8]
                followCursorDirection = true
                canPassThroughTargets = true
            }

            // 4. Spawn ground slash rift entity (pulls enemies together and deals damage)
            spawnVfxEntity {
                model = "fannamod:ground_slash"
                duration = 30
                scale = 2.0
                damage = 35.0
                radius = 4.5
                pull = true
                offset = [0.0, 0.1, 7.0]
            }

            // 5. Play impact slash sound
            playSound {
                sound = "fannamod:fate_sealed_impact"
                volume = 1.2
                pitch = 0.9
            }

            // 6. Enter awakened moveset
            redirectFightstyle {
                style = "fannamod:katana_awakened"
            }
        }

        // Periodic flame aura while awakened
        every 5 onAbilityTick {
            spawnParticleShape {
                shape = "ring"
                particle = "minecraft:flame"
                radius = 1.2
                density = 8
                offset = [0.0, 0.2, 0.0]
            }
        }

        // Revert style when duration expires
        onAbilityEnd {
            resetFightstyle {}
        }
    }
}
```

