# Hackers & Slashers (HnS) - Scripting & Datapack Reference Manual

> **File Format:** `.hns` (Hackers 'n Slashers Scripting Format) & `.json` (Backwards-Compatible JSON)  
> **Package Engine:** `net.dndats.hackersandslashers.scripting`  
> **Encoding:** UTF-8 (without BOM)

Welcome to the definitive reference manual for creating and modifying combat content, items, augments, moves, and enemy behaviors in **Hackers & Slashers**.

---

## Table of Contents
1. [Script Architecture Overview](#1-script-architecture-overview)
2. [HnS Syntax Quick Reference](#2-hns-syntax-quick-reference)
3. [Root Script Classes (Definitions)](#3-root-script-classes-definitions)
   - [CombatScript (`combat_scripts/`)](#31-combatscript)
   - [RuneDefinition / Augments (`augments/`)](#32-runedefinition-augments)
   - [FightStyle (`fightstyles/`)](#33-fightstyle)
   - [MoveDefinition (`moves/`)](#34-movedefinition)
   - [MobModifiersOverride (`mob_modifiers/`)](#35-mobmodifiersoverride)
   - [EnvelopmentDefinition (`envelopments/`)](#36-envelopmentdefinition)
   - [TrailDefinition (`trails/`)](#37-traildefinition)
4. [Embedded Components & Data Models](#4-embedded-components--data-models)
   - [WeaponComboStep](#41-weaponcombostep)
   - [StancesData & StanceAnimation](#42-stancesdata--stanceanimation)
   - [WeaponHitboxData & Visuals](#43-weaponhitboxdata--visuals)
   - [SoundLayer](#44-soundlayer)
   - [PresetAttributeModifier](#45-presetattributemodifier)
   - [ProgressionScalingData](#46-progressionscalingdata)
   - [WeaponHandlingData](#47-weaponhandlingdata)
   - [TrailLayer & SparkConfig](#48-traillayer--sparkconfig)
5. [Combat Events System](#5-combat-events-system)
   - [Event Domains](#51-event-domains)
   - [Event Phases](#52-event-phases)
   - [Cadence & Chance Modifiers](#53-cadence--chance-modifiers)
   - [Canonical Syntax & Aliases](#54-canonical-syntax--aliases)
6. [Built-in Action Callbacks (Functions)](#6-built-in-action-callbacks-functions)
7. [Comprehensive `.hns` Example](#7-comprehensive-hns-example)

---

## 1. Script Architecture Overview

All scripts are loaded from datapacks under `data/<namespace>/`. The engine discovers files ending in `.hns` (first priority) or `.json` (legacy fallback).

### Script Classes & Inheritance Hierarchy

All domain script models inherit from an extensible object-oriented hierarchy rooted in `ScriptableObject`:

```mermaid
classDiagram
    class ScriptableObject {
        +ResourceLocation id
        +Map~String, Object~ staticVariables
        +Map~String, Map~String, JsonObject~~ events
        +hasEvents()
        +getEventActions(eventName)
    }
    class ItemScriptableObject {
        +ItemCategory itemCategory
        +List~PresetAttributeModifier~ attributes
        +TooltipData tooltipData
        +getAttributeAmount(attrId)
        +tooltipAbilities()
    }
    class CombatScript {
        +WeaponCategory weaponCategory
        +WeaponStyle weaponStyle
        +WeaponHandedness handedness
        +WeaponAttributes weaponAttributes
        +WeaponHandlingData handling
        +StancesData stances
        +WeaponHitboxData hitboxData
        +MovesetData moveset
        +ProgressionScalingData progressionScaling
    }
    class RuneDefinition {
        +AugmentType augmentType
        +String name
        +int colorModifier
        +String itemTexture
        +String runeTooltipNameDecorator
    }
    class FightStyle {
        +List~String~ triggerItems
        +int priority
        +StancesData stances
        +MovesetData moveset
    }
    class MobModifiersOverride {
        +int priority
        +List~String~ modifiers
        +PerceptionConfig perception
        +CombatConfig combat
    }

    ScriptableObject <|-- ItemScriptableObject
    ScriptableObject <|-- FightStyle
    ScriptableObject <|-- MobModifiersOverride
    ItemScriptableObject <|-- CombatScript
    ItemScriptableObject <|-- RuneDefinition
```

| Script Domain | Datapack Directory | Java Loader | Domain Model Class | Superclass |
|---|---|---|---|---|
| **Combat Scripts / Presets** | `data/<namespace>/combat_scripts/` | `CombatScriptLoader` | `CombatScript` | `ItemScriptableObject` |
| **Augments (Runes / Fragments)** | `data/<namespace>/augments/runes/`<br>`data/<namespace>/augments/fragments/` | `RuneDefinitionLoader` | `RuneDefinition` | `ItemScriptableObject` |
| **Combat Fight Styles** | `data/<namespace>/fightstyles/` | `FightStyleLoader` | `FightStyle` | `ScriptableObject` |
| **Move Definitions** | `data/<namespace>/moves/` | `MoveDefinitionLoader` | `MoveDefinition` | Standalone Model |
| **Mob Combat & Behavior** | `data/<namespace>/mob_modifiers/` | `MobBehaviorOverrideLoader` | `MobModifiersOverride` | `ScriptableObject` |
| **Weapon Envelopments / Auras**| `data/<namespace>/envelopments/` | `EnvelopmentDefinitionLoader` | `EnvelopmentDefinition` | Standalone Model |
| **Weapon Particle Trails** | `data/<namespace>/trails/` | `ModDataPackRegistries.TRAIL` | `TrailDefinition` | Standalone Model |

---

## 2. HnS Syntax Quick Reference

The `.hns` syntax is a clean, human-friendly format designed for rapid modding:
- **Unquoted Keys:** `name = "Value"` instead of `"name": "Value"`
- **Assignment Operators:** `=` and `:` are interchangeable.
- **Block Notation:** Blocks can omit `=` before braces: `stances { ... }` or `events { ... }`
- **Dot-Path Concatenation:** `weaponAttributes.criticalMultiplier = 1.8` automatically merges into nested objects.
- **Flexible Arrays:** Objects inside arrays do not require trailing commas between `{}` blocks.
- **Comments:** Supports single-line comments (`//` or `#`) and multiline comments (`/* ... */`).

---

## 3. Root Script Classes (Definitions)

### 3.1 `CombatScript`
Located at `data/<namespace>/combat_scripts/<name>.hns`. Defines the base archetype, stats, stances, movesets, and visual overrides of a weapon type or specific item.  
*Extends `ItemScriptableObject` (inheriting `attributes`, `tooltipData`, `itemCategory`, `events`, and `staticVariables`).*

#### Top-Level Fields

| Field | Type | Description | Default / Example |
|---|---|---|---|
| `weaponCategory` | `WeaponCategory` | High-level category: `MELEE` or `RANGED`. | `MELEE` |
| `itemCategory` | `ItemCategory` | Item gameplay type: `WEAPON`, `WEAPON_TOOL`, or `TOOL`. | `WEAPON` |
| `weaponStyle` | `WeaponStyle` | Combat archetype: `DAGGER`, `SWORD`, `GREATSWORD`, `KATANA`, `RAPIER`, `SPEAR`, `HALBERD`, `HAMMER`, `AXE`, `SCYTHE`, `GLOVES`, `UNKNOWN`. | `SWORD` |
| `handedness` | `WeaponHandedness` | Equipment requirement: `ONE_HANDED` or `TWO_HANDED`. | `ONE_HANDED` |
| `target` | `List<String>` | List of item registry IDs (`minecraft:iron_sword`) or tags (`#c:swords`) that this script applies to. | Optional / empty |
| `weaponDisplayIcon` | `String` | Resource path to the icon displayed in the combat GUI. | `"hackersandslashers:textures/gui/icons/sword.png"` |
| `attackSound` | `String` | Global fallback swing sound if an attack step does not define one. | `"hackersandslashers:base_whoosh"` |
| `scale_override` | `Float` or `[x, y, z]` | Scale multiplier applied to the weapon model in-game. | `1.0` or `[1.0, 1.0, 1.0]` |
| `offset_x` / `offset_y` / `offset_z` | `Float` | 3D rendering offset vectors for the weapon model in player hands. | `0.0` |
| `weaponAttributes` | `Object` | Nested combat stats (see table below). | `{}` |
| `attributes` | `List<Object>` | List of vanilla Minecraft attribute modifiers. | `[]` |
| `progressionScaling` | `Object` | Weapon mastery level scaling parameters. | `{}` |
| `handling` | `Object` | First-person camera sway, tilt, and momentum tracking. | `{}` |
| `stances` | `Object` | Animation states for locomotion and combat idle. | `{}` |
| `hitboxData` | `Object` | Weapon blade reach and trail anchor vectors. | `{}` |
| `parryParticle` | `Object` | Particle trail spawned when successfully parrying. | `{}` |
| `moveset` | `Object` | Combo actions and sequences (basic attacks, power attacks, etc.). | `{}` |
| `tooltipData` | `Object` | Custom item tooltip header, description, lore, and abilities. | `{}` |

#### `weaponAttributes` Object

| Parameter | Type | Range | Description |
|---|---|---|---|
| `criticalMultiplier` | `Float` | `>= 1.0` | Multiplier applied on critical hits (e.g. `1.5` = +50% crit damage). |
| `armorPenetration` | `Float` | `0.0 - 1.0` | Percentage of target armor ignored upon hit (`0.2` = ignores 20% armor). |
| `attackRange` | `Float` | `> 0.0` | Reach distance in blocks for melee targeting (e.g. `3.0`). |
| `lethality` | `Float` | `>= 0.0` | Flat armor reduction value applied during damage calculation. |
| `bashKnockbackMultiplier` | `Float` | `>= 0.0` | Multiplier for knockback strength applied during shield/weapon bash. |

---

### 3.2 `RuneDefinition` (Augments)
Located at `data/<namespace>/augments/runes/<name>.hns` or `data/<namespace>/augments/fragments/<name>.hns`.  
*Extends `ItemScriptableObject` (inheriting `attributes`, `tooltipData`, `events`, and `staticVariables`).*

| Field | Type | Description | Example |
|---|---|---|---|
| `type` | `AugmentType` | Augment category: `RUNE`, `FRAGMENT`, or `SOUL_GEM`. | `RUNE` |
| `name` | `String` | Display name of the augment (supports color codes `&c`, `&6`, etc.). | `"&cFire Rune"` |
| `color_modifier` | `String` | Hex color code (`#RRGGBB` or `#AARRGGBB`) used to tint sockets and visuals. | `"#FF4400"` |
| `item_texture` | `String` | Optional item model/texture override path. | `"hackersandslashers:item/fire_rune"` |
| `rune_tooltip_name_decorator` | `String` | Icon or ornament image path displayed in the item tooltip header. | `"data/hackersandslashers/icons/rune_flourish.png"` |
| `tooltipItemAbilities` | `List<Object>` | Abilities displayed in the tooltip: `{ abilityTitle, abilityDescription }`. | See example below |
| `attributes` | `List<Object>` | Passive vanilla attribute modifiers applied while socketed. | `[...]` |
| `events` | `Object` | Event listener mappings reacting to combat lifecycle triggers. | `{ onAttackHit { ... } }` |

---

### 3.3 `FightStyle`
Located at `data/<namespace>/fightstyles/<name>.hns`. Allows overriding the entire combat moveset and stances when specific trigger items or gear combinations are equipped.  
*Extends `ScriptableObject` (inheriting `events` and `staticVariables`).*

| Field | Type | Description | Example |
|---|---|---|---|
| `trigger_items` | `List<String>` | Item IDs or tags that activate this fighting style. | `["#c:daggers", "minecraft:iron_sword"]` |
| `priority` | `Integer` | Evaluation priority (higher priority overrides lower styles). | `10` |
| `stances` | `StancesData` | Stance animations while this fight style is active. | `{ ... }` |
| `moveset` | `MovesetData` | Combo sequences assigned while this style is active. | `{ ... }` |

---

### 3.4 `MoveDefinition`
Located at `data/<namespace>/moves/<name>.hns`. Defines a reusable attack move, specifying PAL animation, timing windows, sound layers, and blade trails.

| Field | Type | Description | Example |
|---|---|---|---|
| `animation` | `String` | PAL animation identifier. | `"hackersandslashers:one_handed_slash_1"` |
| `durationSeconds` | `Float` | Total duration of the animation in seconds. | `0.75` |
| `attack_window_start` | `Float` | Timestamp (in seconds) when the damage hitbox becomes active. | `0.2` |
| `attack_window_end` | `Float` | Timestamp (in seconds) when the damage hitbox closes. | `0.45` |
| `hitType` | `HitType` | Damage delivery type: `SLASH`, `THRUST`, `BLUNT`, `MAGIC`. | `SLASH` |
| `isRootMotion` | `Boolean` | When true, player movement is locked to animation root motion. | `false` |
| `trailParticle` | `Object` | Weapon trail particle override for this specific swing. | `{ ... }` |
| `trailBones` | `List<String>` | Bone names on the player model to anchor the trail effect. | `["right_arm", "right_item"]` |
| `visuals` | `WeaponHitboxData` | Visual start and end vectors along the blade for trails. | `{ ... }` |
| `sounds` | `Map<String, List<SoundLayer>>` | Sound layers organized by phase (`swing`, `impact`, etc.). | See SoundLayer |

---

### 3.5 `MobModifiersOverride`
Located at `data/<namespace>/mob_modifiers/<name>.hns`. Configures AI perception, custom movesets, and parry timings for entities.  
*Extends `ScriptableObject` (inheriting `events` and `staticVariables`).*

| Field | Type | Description |
|---|---|---|
| `priority` | `Integer` | Evaluation priority against other mob modifiers. |
| `modifiers` | `List<String>` | List of active modifier behaviors (e.g. `"hackersandslashers:agile"`). |
| `stances` | `Map<String, String>` | Stance animation overrides for mob states. |
| `perception.visionRange` | `Float` | Distance in blocks the entity can detect targets visually. |
| `perception.listeningRange` | `Float` | Distance in blocks the entity can hear target footsteps/sounds. |
| `perception.fieldOfView` | `Float` | Vision cone angle in degrees (e.g. `120`). |
| `perception.visualAccuracy` | `Float` | Precision factor (`0.0 - 1.0`) for visual tracking. |
| `perception.auditiveAccuracy`| `Float` | Precision factor (`0.0 - 1.0`) for acoustic tracking. |
| `perception.packTactics` | `Boolean` | When true, coordinates aggro with nearby pack members. |
| `perception.hasTrueSight` | `Boolean` | When true, sees through invisibility and stealth. |
| `combat.attackRange` | `Float` | Base melee range for mob attacks. |
| `combat.parryStartTick` | `Integer` | Window tick offset when the mob can attempt a parry. |
| `combat.parryEndTick` | `Integer` | Ending tick offset for mob parry vulnerability. |
| `combat.unarmedMoveset` | `List<WeaponComboStep>` | Attack moveset used when the mob has no weapon. |
| `combat.oneHandedSingle` | `List<WeaponComboStep>` | Attack moveset used with a single 1H weapon. |
| `combat.oneHandedDual` | `List<WeaponComboStep>` | Attack moveset used when dual-wielding. |
| `combat.twoHanded` | `List<WeaponComboStep>` | Attack moveset used with a 2H weapon. |

---

### 3.6 `EnvelopmentDefinition`
Located at `data/<namespace>/envelopments/<name>.hns`. Configures weapon coatings and magical blade envelopments (e.g. flaming swords, poison drippings).

| Field | Type | Description |
|---|---|---|
| `layers` | `List<TrailLayer>` | List of visual aura and trail layers applied along the blade surface. |

---

### 3.7 `TrailDefinition`
Located at `data/<namespace>/trails/<name>.hns`. High-fidelity weapon slash trails rendered during combat swings.

| Field | Type | Description | Default |
|---|---|---|---|
| `layers` | `List<TrailLayer>` | Primary slash trail visual layers. | `[]` |
| `thicknessLayers` | `List<TrailLayer>` | Inner core ribbon layers for bloom and intensity. | `[]` |
| `impactParticles` | `List<TrailLayer>` | Particles emitted along the blade upon hitting a target. | `[]` |
| `terrainSliceParticles`| `List<TrailLayer>` | Sparks/debris emitted when the blade collides with blocks. | `[]` |
| `parryParticles` | `List<TrailLayer>` | Special particle burst emitted upon successful parries. | `[]` |
| `uvMode` | `TrailUvMode` | UV mapping technique: `ARC_PROGRESS`, `NORMALIZED_STEP`, `STRETCH`. | `ARC_PROGRESS` |
| `referenceLength` | `Float` | Reference arc length in blocks for texture wrapping. | Optional |

---

## 4. Embedded Components & Data Models

### 4.1 `WeaponComboStep`
Represents an individual attack step inside a `moveset` action (`onBasicAttack`, `onPowerAttack`, etc.).

| Field | Type | Description | Default |
|---|---|---|---|
| `attack` | `String` | Move identifier or animation ID for this attack step. | Required |
| `attack_crit` | `String` | Alternate animation ID played when landing a critical strike. | Optional |
| `required_level` | `Integer` | Minimum weapon mastery level required to unlock this combo step. | `0` |
| `damage_multiplier` | `Float` | Damage scaling applied to player attack damage (e.g. `1.2` = +20%). | `1.0` |
| `knockback_multiplier`| `Float` | Knockback impulse scaling applied to target. | `1.0` |
| `haste` | `Float` | Animation playback speed multiplier (e.g. `1.25` = 25% faster). | `1.0` |
| `used_hand` | `UsedHand` | Arm performing the swing: `RIGHT`, `LEFT`, or `BOTH`. | `RIGHT` |
| `mobAttackRange` | `Float` | Range in blocks when this attack is used by mobs. | Optional |
| `charge_animation` | `String` or `Obj` | Animation played while charging (supports `{ third_person, first_person }`). | Optional |
| `dashImpulseStrength` | `Float` | Forward impulse applied to the player upon releasing the attack. | `0.0` |
| `jumpImpulseStrength` | `Float` | Upward vertical impulse applied upon releasing the attack. | `0.0` |
| `attackMovespeedReduction` | `Float` or `Obj` | Movespeed slow applied to the player. Can be scalar or `{ preAttack, duringAttack, postAttack }`. | `0.9` during |
| `autoKickoff` | `Boolean` | When true, automatically triggers a kick-off maneuver if airborne. | `false` |
| `energyCost` | `Float` | Stamina or energy consumed when performing this attack step. | `0.0` |
| `sounds` | `Map<String, List<SoundLayer>>` | Audio layers for this step (`swing`, `impact`, `charge`, `release`). | `{}` |
| `events` | `Map<String, Map<String, JsonObject>>` | Event triggers mapped to action callbacks. | `{}` |
| `onPowerAttack` | `WeaponComboStep` | Nested follow-up attack step available via power attack input. | Optional |

---

### 4.2 `StancesData` & `StanceAnimation`
Stances configure player animations. Every stance property can be defined as:
1. **A simple string:** `"hackersandslashers:one_handed_idle"` (plays for both 1st and 3rd person)
2. **A perspective object:** `{ "third_person": "...", "first_person": "..." }`

#### Supported Stance Properties:
- `onIdle`: Combat ready idle stance.
- `onWalk`: Locomotion walking animation.
- `onSprint`: Locomotion sprinting animation.
- `onSneak`: Locomotion crouching/sneaking animation.
- `onRoll`: Evasive combat roll animation.
- `onDash`: Quick lateral or forward dash animation.
- `onKickOff`: Wall kick-off or enemy vault maneuver.
- `onAirDash`: Airborne directional dash animation.
- `onAirRoll`: Airborne evasive tumble animation.
- `onVault`: Obstacle hurdle/vault animation.
- `onBash`: Shield bash or weapon pommel strike animation.
- `onParry`: Active defensive parry animation.
- `onParryHit`: Impact reaction when successfully deflecting an incoming attack.
- `onGrappleHold`: Stance held while anchoring a grapple hook or chain.
- `onGrappleMove`: Movement animation while being pulled by grapple.
- `onPowerCharge`: Charging animation held before releasing a heavy attack.
- `onItemUse`: Stance when consuming or using offhand items.
- `onItemRelease`: Recovery stance after releasing an item.
- `onRightClickItem`: Guard or utility block stance on right click.
- `onUltimateStance`: Map of custom ultimate ability stances.
- `mounted`: Map of stances active while riding horses or vehicles.

---

### 4.3 `WeaponHitboxData` & `Visuals`
Defines the geometric line segment along the blade for collision calculation and trail spawning:

```hns
hitboxData {
    hitboxStart = [0.0, 0.0, 0.0]     // Base of the blade / hilt
    hitboxEnd = [0.0, 1.2, 0.0]       // Tip of the blade (1.2 blocks long)
    rangeMultiplier = 1.0
    visuals {
        trailStart = [0.0, 0.2, 0.0]  // Trail ribbon start offset
        trailEnd = [0.0, 1.2, 0.0]    // Trail ribbon end offset
    }
}
```

---

### 4.4 `SoundLayer`
Audio configuration supporting volume, pitch, and random pitch jitter:

```hns
sounds {
    swing = [
        {
            sound = "hackersandslashers:base_whoosh"
            volume = 0.8
            pitch = 1.0
        }
    ]
    impact = [
        {
            sound = "hackersandslashers:blade_impact"
            volume = 1.0
            pitch = 0.95
        }
    ]
}
```

---

### 4.5 `PresetAttributeModifier`
Modifies vanilla entity attributes. Declared in `ItemScriptableObject.PresetAttributeModifier` and inherited by all item scripts:

```hns
attributes = [
    {
        attribute = "minecraft:generic.attack_damage"
        amount = 7.0
        operation = "add_value"            // "add_value", "add_multiplied_base", "add_multiplied_total"
        slot = "mainhand"                  // "mainhand", "offhand", "head", "chest", "legs", "feet", "any"
    }
]
```

---

### 4.6 `ProgressionScalingData`
Enables weapons to scale dynamically as player weapon mastery increases:

```hns
progressionScaling {
    experience_curve = "linear"            // "linear", "exponential"
    attributes {
        "minecraft:generic.attack_damage" {
            increment_per_level = 0.5      // +0.5 damage per weapon level
            cap = 15.0                     // Maximum bonus capped at +15.0
        }
    }
}
```

---

### 4.7 `WeaponHandlingData`
Controls first-person camera dynamics while wielding this weapon:

```hns
handling {
    momentumTracking = true                // Camera tracks weapon momentum during swings
    movementSway = 1.0                     // Inertial weapon bobbing intensity
    tiltIntensity = 0.5                    // Camera roll tilt during aggressive slashes
}
```

---

### 4.8 `TrailLayer` & `SparkConfig`
Configures individual visual layers within trails or envelopments:

```hns
{
    texture = "hackersandslashers:textures/trails/fire_slash.png"
    color = "#FF5500"                      // Hex ARGB or solid RGB
    width = 0.4
    lifetime = 12                          // Duration in ticks
    spark {
        density = 5                        // Sparks emitted per tick
        size = 0.1
        speed = 0.15
        color = "#FFFF55"
    }
}
```

---

## 5. Combat Events System

The combat event system allows weapon steps and socketed augments to react to combat lifecycle moments using an expressive, JPA-style naming convention.

```
Syntax: on[Cadence][Chance][Domain][Phase]
```

### 5.1 Event Domains
Registered in `CombatEventRegistry`:

| Domain | Supported Phases | Common Aliases | Description |
|---|---|---|---|
| **`Attack`** | `Pre`, `During`, `Post`, `Hit`, `Crit` | `onAttackHit`, `onAttackRelease` | Standard weapon swings and melee combo attacks. |
| **`Charge`** | `Pre`, `During`, `Post` | `onChargeStart`, `onCharging`, `onChargeRelease` | Heavy attack windups and held power charges. |
| **`Parry`** | `Pre`, `During`, `Success`, `Fail` | `onParrySuccess`, `onParryFail` | Defensive parry attempts and weapon deflections. |
| **`Block`** | `Pre`, `During`, `Post`, `Hit` | `onBlockHit` | Shield or blade guard states. |
| **`Dodge`** | `Pre`, `During`, `Post` | `onDodge` | Ground evasive rolls. |
| **`Dash`** | `Pre`, `During`, `Post` | `onDash` | Directional combat dashes. |
| **`Grapple`** | `Pre`, `Hit`, `Pull`, `Post` | `onGrappleHit`, `onGrapplePull` | Grapple hook launches, enemy latches, and pulls. |
| **`Riposte`** | `Pre`, `Hit`, `Post` | `onRiposteHit` | Counter-attack immediately following a parry. |
| **`Posture`** | `Break`, `Recover` | `onPostureBreak` | Target stance breaks (stagger) and recovery. |
| **`Kill`** | `Instant` | `onKill` | Direct execution / killing blow on an entity. |
| **`Keybind`** | `Pre`, `During`, `Post` | `onKeyPress`, `onKeyRelease` | Special ability keybind triggers. |

---

### 5.2 Event Phases
- `Pre` (`Start`, `Press`, `Begin`, `Windup`): Initial trigger before execution starts.
- `During` (`Active`, `Tick`, `Hold`, `Loop`): Continuous trigger during every tick of the action.
- `Post` (`Release`, `End`, `Finish`, `Recovery`): Triggered when the action completes or is released.
- `Hit` (`Impact`): Triggered when the weapon connects with a target entity.
- `Crit` (`Critical`): Triggered specifically when an attack lands as a critical strike.
- `Success`: Triggered when an interaction succeeds (e.g. perfect parry).
- `Fail` (`Failure`): Triggered when an interaction fails (e.g. mistimed parry).
- `Pull`: Triggered when a grapple reel-in starts.
- `Break`: Triggered when posture reaches 0, staggering the enemy.
- `Recover`: Triggered when posture resets back to full.
- `Instant`: Immediate trigger with no duration (e.g. kill).

---

### 5.3 Cadence & Chance Modifiers

You can prefix any event name with cadence numbers or random probability percentages:

- **Cadence Prefix (`on<N>...` or `every<N>...`):**
  - `on3AttackHit` — Triggers on every 3rd attack hit (1st, 2nd hit do nothing; 3rd hit triggers and resets count).
  - `every5ParrySuccess` — Triggers on every 5th successful parry.
- **Chance Prefix (`random<Pct>` or `chance<Pct>`):**
  - `on50RandomAttackHit` — Has a 50% probability to trigger on hit.
  - `onChance25Crit` — Has a 25% probability to trigger on critical strikes.
- **Combined Cadence & Chance:**
  - `on3Random50AttackHit` — On every 3rd attack hit, has a 50% chance to execute.

---

## 6. Built-in Action Callbacks (Functions)

Configured inside an event listener block. Handled by `ActionExecutor`:

### 6.1 `igniteTarget`
Ignites the target entity in fire.
```hns
igniteTarget {
    duration = 4 // Duration in seconds (default: 3)
}
```

### 6.2 `playSound`
Plays a sound effect at the player's position (synchronized client & server).
```hns
playSound {
    sound = "minecraft:item.firecharge.use"
    volume = 1.0 // Sound volume (default: 1.0)
    pitch = 1.2  // Sound pitch (default: 1.0)
}
```

### 6.3 `healPlayer`
Restores health to the acting player.
```hns
healPlayer {
    amount = 4.0 // Health points restored (2.0 = 1 heart, default: 2.0)
}
```

### 6.4 `applyEffect`
Applies a vanilla or modded status effect to the target, player, or both.
```hns
applyEffect {
    effect = "minecraft:slowness"
    duration = 100               // Duration in ticks (20 ticks = 1s, default: 60)
    amplifier = 1                // Potion tier minus 1 (0 = Slowness I, 1 = Slowness II)
    target = "TARGET"            // "TARGET", "PLAYER", or "BOTH" (default: "TARGET")
}
```

### 6.5 `applyImpulse`
Applies directional velocity (dash/thrust) to the player.
```hns
applyImpulse {
    xyz = [0.0, 0.0, 1.5]        // Impulse vector [x, y, z]
    followCursorDirection = true // When true, scales vector towards camera crosshair
    triggerOnMovement = false    // When true, only impulses if player holds WASD
    canPassThroughTargets = true // When true, allows phasing through enemies during dash
}
```

### 6.6 `applySuspendedGravity`
Temporarily freezes vertical falling velocity for aerial combos.
```hns
applySuspendedGravity {
    ticks = 15                   // Duration in ticks to suspend gravity
    target = "BOTH"              // "PLAYER", "TARGET", or "BOTH" (default: "BOTH")
}
```

### 6.7 `applyCollisionModifier`
Modifies entity collision mechanics (e.g. ghost walking through enemies).
```hns
applyCollisionModifier {
    type = "GHOST"               // CollisionModifierType: "DEFAULT", "GHOST", "PHASING"
    duration = 20                // Duration in ticks (-1 for permanent until reset)
}
```

### 6.8 `applyFlinch`
Forces target flinch: cancels active item usage, defuses exploding creepers, and applies stagger.
```hns
applyFlinch {
    duration = 20                // Flinch duration in ticks (default: 20)
}
```

### 6.9 `spawnParticle`
Emits particle effects centered on the target (or player if no target).
```hns
spawnParticle {
    particle = "minecraft:flame"
    count = 15                   // Number of particles (default: 5)
    speed = 0.15                 // Particle velocity/spread speed (default: 0.1)
}
```

### 6.10 `applyEnvelopment`
Triggers weapon aura/envelopment visual effects on the player's held blade.
```hns
applyEnvelopment {
    envelopment = "hackersandslashers:fire_coating"
    duration = 60
}
```

### 6.11 `replaceCrosshair`
Changes active HUD reticle for specialized targeting (e.g. grapple reticle).
```hns
replaceCrosshair {
    texture = "hackersandslashers:textures/gui/crosshairs/sniper.png"
    track = "TARGET"
}
```

---

## 7. Comprehensive `.hns` Example

Below is a complete, production-ready combat script demonstrating how all components integrate into an `.hns` preset:

```hns
# ==========================================================
# Hackers & Slashers - Katana Combat Script & Preset
# ==========================================================

weaponCategory = MELEE
itemCategory = WEAPON
weaponStyle = KATANA
handedness = TWO_HANDED
target = ["minecraft:iron_sword", "hackersandslashers:steel_katana"]
weaponDisplayIcon = "hackersandslashers:textures/gui/icons/katana.png"
attackSound = "hackersandslashers:blade_whoosh"

weaponAttributes {
    criticalMultiplier = 1.75
    armorPenetration = 0.35
    attackRange = 3.5
    lethality = 2.0
    bashKnockbackMultiplier = 0.2
}

attributes = [
    {
        attribute = "minecraft:generic.attack_damage"
        amount = 7.5
        operation = "add_value"
        slot = "mainhand"
    }
]

progressionScaling {
    experience_curve = "linear"
    attributes {
        "minecraft:generic.attack_damage" {
            increment_per_level = 0.4
            cap = 12.0
        }
    }
}

handling {
    momentumTracking = true
    movementSway = 0.8
    tiltIntensity = 0.6
}

stances {
    onIdle {
        third_person = "hackersandslashers:katana_idle"
        first_person = "hackersandslashers:katana_idle_fp"
    }
    onWalk = "hackersandslashers:katana_walk"
    onSprint = "hackersandslashers:katana_sprint"
    onRoll = "hackersandslashers:katana_roll"
    onParry = "hackersandslashers:katana_parry"
    onParryHit = "hackersandslashers:katana_parry_deflect"
}

hitboxData {
    hitboxStart = [0.0, 0.0, 0.0]
    hitboxEnd = [0.0, 1.4, 0.0]
    rangeMultiplier = 1.0
    visuals {
        trailStart = [0.0, 0.15, 0.0]
        trailEnd = [0.0, 1.4, 0.0]
    }
}

moveset {
    onBasicAttack {
        oneHanded = [
            {
                attack = "hackersandslashers:katana_slash_1"
                attack_crit = "hackersandslashers:katana_slash_1_crit"
                damage_multiplier = 1.0
                haste = 1.2
                used_hand = RIGHT
                sounds {
                    swing = [
                        { sound = "hackersandslashers:light_swing", volume = 0.8, pitch = 1.1 }
                    ]
                    impact = [
                        { sound = "hackersandslashers:blade_impact", volume = 1.0, pitch = 1.0 }
                    ]
                }
            }
            {
                attack = "hackersandslashers:katana_slash_2"
                damage_multiplier = 1.25
                haste = 1.3
                used_hand = RIGHT
                sounds {
                    swing = [
                        { sound = "hackersandslashers:heavy_swing", volume = 0.9, pitch = 1.0 }
                    ]
                }
                events {
                    // Triggers on every 3rd combo rotation
                    on3AttackHit {
                        applyFlinch {
                            duration = 25
                        }
                        spawnParticle {
                            particle = "minecraft:crit"
                            count = 8
                            speed = 0.2
                        }
                    }
                }
            }
        ]
    }
    onPowerAttack {
        oneHanded = [
            {
                attack = "hackersandslashers:katana_iaido_thrust"
                damage_multiplier = 2.5
                haste = 1.0
                dashImpulseStrength = 2.0
                energyCost = 25.0
                events {
                    onAttackHit {
                        applySuspendedGravity {
                            ticks = 15
                            target = BOTH
                        }
                        playSound {
                            sound = "minecraft:entity.player.attack.crit"
                            volume = 1.0
                            pitch = 1.2
                        }
                    }
                }
            }
        ]
    }
}

tooltipData {
    tooltipItemCategory = "Katana / Precision Blade"
    tooltipItemDescription = "A mastercrafted folded steel blade built for rapid deflection and lethal iaido strikes."
    tooltipItemLore = "Whispers of wind follow every swift unsheathing."
    tooltipItemAbilities = [
        {
            abilityTitle = "&eIaido Mastery"
            abilityDescription = "&7Heavy charge dashes through enemies and suspends them in midair."
        }
    ]
}

```

##8. Proposed Scripting Engine Changes for the new scripting system (in portuguese)

- Contextualização geral

Agora, ao criar um novo arquivo .hns, precisaremos também especificar o tipo de arquivo que estaremos manipulando. Nesse caso, como o escopo dos scripts .hns é fechado, esses elementos são embutidos dentro do mod (como os combat_scripts, augments, etc... No futuro outros tipos de elemento)

Cada um desses elementos, possui atributos específicos deles. Além disso, é possível chamar um event, que basicamente é um eventListener que estará "escutando" as ações do jogador, enquanto ele estiver com aquele item equipado

Dentro desses events, a gente poderá chamar várias ações. Existem ações de atacar, aparar, e várias variações dessas ações (isso aqui a gente vai manter). E dentro dessas ações, podemos executar os scripts

Esses scripts podem ter condicionais, variáveis, estruturas de repetição seguras, etc... Que é explicado abaixo

##8.1 - Object classes

Agora, para criar um script, é necessário especificar para qual objeto estamos referenciando esse script. Como já foi citado, existem vários tipos de objetos que podem ter esses scripts (combat_script, augments, fightstyles, etc...), e cada um desses objetos, possui atributos que podem ser modificados ali, por exemplo:

combat_script {
    weaponStyle = "SWORD"
    handling {...}

    // weaponStyle e handling são exemplos de atributos embutidos dentro do objeto combat_script

    events {
        [...]
    }
}

Além disso, também ofereceremos métodos genéricos que são utilizáveis em quaisquer circunstâncias (precisamos transformar eles em genéricos caso eles não sejam ainda), por exemplo:

combat_script {
    weaponStyle = "SWORD"
    attributes {
        [...]
    }
    tooltipItemAbilities = [
        [...]
    ]
    handling {...}

    // Attributes e tooltipItemAbilities são exemplos de atributos genéricos, que podem existir em quaisquer tipos de elementos que sejam itens

    events {
        [...]
    }
}

Os métodos genéricos precisarão ficar em classes específicas que extendem os objetos pai. Para isso, precisamos criar um sistema de heranças para todas as classes definition, onde precisaremos embutir métodos prontos (de uma forma que seja escalável, para eu poder adicionar mais manualmente depois). Por exemplo, um objeto base genérico chamado ScriptableObject, e uma que extende essa, ItemScriptableObject (que seria, por exemplo, o combat_scripts ou o augments), esses itemScriptableObject possuem o tooltipItemAbilities, attributes, etc. Já se, no futuro, por exemplo, se criarmos um mobBehaviorScriptableObject, podemos adicionar campos específicos nele sem poluir o itemScriptableObject, mantendo ele filho do ScriptableObject e herdando alguns atributos genéricos também.

##8.2 - Condicionais e SRS (safe repetition structures)

Os scripts .hns também poderão receber condicionais e SRSs, que basicamente, consistem em estruturas de repetições obrigatoriamente declarativas e seguras para a execução no contexto de gameplay do Minecraft (não permite loops infinitos, pois é obrigatório declarar uma condição de parada, ou explicitamente determinar quantas vezes aquela estrutura de repetição será executada)

- Condicionais

Scripts .hns suportam condicionais simples e já populares no contexto de lógica da programação, o if, o else if e o else:

combat_script {
    weaponStyle = "SWORD"
    attributes {...}
    handling {...}

    // Attributes e handling são exemplos de atributos que esses objetos podem ter

    events {
        onAttackHit {
            [...]
            if condition {
                // execução
            } else if condition{
                // execução
            } else {
                // execução
            }
        }
    }
}

- Safe Repetition Structures

As safe repetition structures, ou estruturas de repetição seguras, consistem em pseudo-loops while/for, porém puramente declarativos. Assim como o if, else if e else, as SRSs também têm um conjunto de comandos de repetição que são chamados sequencialamente, o repeatWhile, onEveryInteraction, stopWhen, onde o repeatWhile e stopWhen são obrigatórios, e onEveryInteraction, uma ferramenta para execução de ações dentro de interações (uma mistura de loop for e recursão):

combat_script {
    weaponStyle = "SWORD"
    attributes {...}
    handling {...}

    // Attributes e handling são exemplos de atributos que esses objetos podem ter

    events {
        onAttackHit {
            repeatWhile condition {
                // ação que será executada enquanto a condição for verdadeira
            } onEveryInteraction {
                // ação que será executada a cada interação, não obrigatório
            } 
            stopWhen condition // condição de parada para o loop, obrigatório
        }
    }
}

##8.3 variáveis, operadores e comparadores

- Contextualização

Arquivos .hns também suportam variáveis locais e estáticas, onde a declaração delas depende puramente do escopo onde são colocadas, e são ESTRITAMENTE separadas, para não causarem problemas no servidor multiplayer, elas são declaradas usando a palavra var

- Variáveis estáticas

Variáveis estáticas no contexto dos arquivos .hns são dados declarados com propósito de serem imutáveis, e normalmente referenciam a valores estáticos ou namespaces:

var example_static_var = "minecraft:generic.attack_damage"
var example_static_numeric_var = 0.25

augment {
    attributes = [
        {
            attribute = example_static_var
            amount = example_static_numeric_var
            [...]
        }
    ]
}

- Variáveis locais

Variáveis locais são locais e individuais para cada jogador via CombatContext(onde renomearemos para LocalDataContext), e consistem em uma Collection<String, Object>, onde é possível declarar e modificar esses valores:

combat_script {
    [...]
    
    var example_value = 100.0
    var example_condition = false
    
    events {
        onAttackHit {
            repeatWhile example_value >= 10.0 {
                example_value = example_value - 1
            } onEveryInteraction {
                [...]
            } 
            stopWhen example_condition
        }
    }

}

Variáveis locais podem ser manipuladas com os operadores:

+ soma
- subtrai
* multiplica
/ divide
% resto da divisão
** potenciação

Além disso, também temos os comparadores, que são sintaxes para a comparação de dois valores. No contexto do mod, temos:

== igual a
!= não igual a
>= maior ou igual a 
<= menor ou igual a
> maior que
< menor que