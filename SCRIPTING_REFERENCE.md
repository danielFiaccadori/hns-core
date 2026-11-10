# Hackers & Slashers (HnS) - Scripting & Datapack Reference Manual

> **File Format:** `.hns` (Hackers 'n Slashers Scripting Format) & `.json` (Backwards-Compatible JSON)  
> **Package Engine:** `net.dndats.hackersandslashers.scripting`  
> **Encoding:** UTF-8 (without BOM)

Welcome to the definitive reference manual for creating and modifying combat content, items, augments, moves, and enemy behaviors in **Hackers & Slashers**.

---

## Table of Contents
1. [Script Architecture Overview](#1-script-architecture-overview)
2. [HnS Syntax Quick Reference](#2-hns-syntax-quick-reference)
   - [Variable Types & Scoping Qualifiers](#21-variable-types--scoping-qualifiers)
   - [Hybrid Storage Architecture](#22-hybrid-storage-architecture)
   - [Procedural Statements & Control Flow](#23-procedural-statements--control-flow)
   - [Operators & Comparators](#24-operators--comparators)
3. [Root Script Classes (Definitions)](#3-root-script-classes-definitions)
   - [CombatItem (`combat_items/`)](#31-combatitem)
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
   - [ScriptAttributeModifier](#45-scriptattributemodifier)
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
8. [Script Object System & Architecture](#8-script-object-system--architecture)
   - [Declarative Root Objects & Validation](#81-declarative-root-objects--validation)
   - [Object Hierarchy & Generic Capabilities](#82-object-hierarchy--generic-capabilities)
   - [File Identifier Resolution & Error Handling](#83-file-identifier-resolution--error-handling)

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
        +List~ScriptAttributeModifier~ attributes
        +TooltipData tooltipData
        +getAttributeAmount(attrId)
        +tooltipAbilities()
    }
    class CombatItem {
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
    ItemScriptableObject <|-- CombatItem
    ItemScriptableObject <|-- RuneDefinition
```

| Script Domain | Datapack Directory | Java Loader | Domain Model Class | Superclass |
|---|---|---|---|---|
| **Combat Items / Weapons** | `data/<namespace>/combat_items/` | `CombatItemLoader` | `CombatItem` | `ItemScriptableObject` |
| **Augments (Runes / Fragments)** | `data/<namespace>/augments/runes/`<br>`data/<namespace>/augments/fragments/` | `RuneDefinitionLoader` | `RuneDefinition` | `ItemScriptableObject` |
| **Combat Fight Styles** | `data/<namespace>/fightstyles/` | `FightStyleLoader` | `FightStyle` | `ScriptableObject` |
| **Move Definitions** | `data/<namespace>/moves/` | `MoveDefinitionLoader` | `MoveDefinition` | Standalone Model |
| **Mob Combat & Behavior** | `data/<namespace>/mob_modifiers/` | `MobBehaviorOverrideLoader` | `MobModifiersOverride` | `ScriptableObject` |
| **Weapon Envelopments / Auras**| `data/<namespace>/envelopments/` | `EnvelopmentDefinitionLoader` | `EnvelopmentDefinition` | Standalone Model |
| **Weapon Particle Trails** | `data/<namespace>/trails/` | `ModDataPackRegistries.TRAIL` | `TrailDefinition` | Standalone Model |

---

## 2. HnS Syntax Quick Reference

The `.hns` syntax is a clean, human-friendly DSL format designed for rapid modding, dynamic scripting, and robust data-driven combat:
- **Mandatory Root Object Block:** Every `.hns` file must declare exactly **one** root object block (`combat_item`, `augment`, `fightstyle`, `move`, `mob_modifiers`, `envelopment`, `trail`).
  Files with no root object block or multiple blocks are safely rejected with `FancyLogger` diagnostics without crashing the game.
- **Directory-Independent Loading:** `.hns` files can be placed in any directory under `data/<namespace>/`. The engine uses the declared root object type to identify the domain model, and the simple filename (without extension) defines its ResourceLocation ID (e.g. `data/mymod/weapons/fire_sword.hns` -> `mymod:fire_sword`).
- **Unquoted Keys:** `name = "Value"` instead of `"name": "Value"`.
- **Assignment Operators:** `=` and `:` are interchangeable.
- **Block Notation:** Blocks omit `=` before braces: `stances { ... }` or `events { ... }`.
- **Dot-Path Concatenation:** `weaponAttributes.criticalMultiplier = 1.8` automatically merges into nested objects.
- **Flexible Arrays:** Objects inside arrays do not require trailing commas between `{}` blocks.
- **Comments:** Supports single-line comments (`//` or `#`) and multiline comments (`/* ... */`).

---

### 2.1 Variable Types & Scoping Qualifiers

HnS provides 4 explicit variable qualifiers defining memory lifespan, mutability, and persistence:

| Declaration | Allowed Scope | Mutability & Lifecycle | Storage Target | Primary Use Case |
|---|---|---|---|---|
| **`static var`** | File root or inside `ScriptObject` | **Immutable constant**. Evaluated once at parse time. | Script definition object (`ScriptableObject.staticVariables`). Shared globally across instances. | Sound IDs, particle identifiers, fixed physics coefficients. |
| **`local var`** | Inside `ScriptObject` or event blocks | **Mutable transient**. In-memory fast state. Resets when combat cadence finishes or item is unequipped. | Fast in-memory cache on the active `LivingEntity` (Player or Mob). | Combo step counters (`attack_index`), attack state flags, cooldown tickers. |
| **`persistent var`** | Inside `ScriptObject` | **Mutable persistent**. Saved across game sessions, world reloads, deaths, and dimension changes. | **Item scripts:** active `ItemStack` custom data.<br>**Entity scripts:** `LivingEntity` data attachment. | Lifetime kill counts (`kill_count`), weapon mastery XP, soul charge, boss phase memory. |
| **`var`** | Anywhere | **Inferred by scope**: Outside root block = `static var`. Inside root block = `local var`. | Contextual fallback (cannot implicitly create persistent vars). | Rapid scripting without manual qualifier overhead. |

```hns
// File-scope static constant
static var hit_sound = "minecraft:item.firecharge.use"

augment {
    name = "&cFire Rune"

    // Local transient variable: in-memory only (zero ItemStack NBT thrashing)
    local var attack_index = 0

    // Persistent variable: saved to the physical ItemStack
    persistent var total_strikes = 0

    // Inferred shorthand: becomes a local var
    var max_combo = 3

    events {
        onAttackHit {
            if attack_index < max_combo {
                attack_index = attack_index + 1
                playSound { sound = hit_sound }
            } else {
                attack_index = 0
                total_strikes = total_strikes + 1
                igniteTarget { duration = 4 }
            }
        }
    }
}
```

---

### 2.2 String Interpolation & Embedded Expressions (`${...}`)

Strings enclosed in quotes (`"..."`) support embedded expression interpolation using the `${...}` syntax. Expressions are dynamically evaluated against `static var` declarations using the engine's built-in mathematical evaluator:

- **Direct substitution:** `"Deals ${base_damage} damage"` -> `"Deals 10 damage"`
- **Arithmetic expressions:** `"${crit_bonus * 100}%"` -> `"25%"` (automatically formats whole numbers cleanly without trailing `.0`)
- **Operations supported:** Addition (`+`), subtraction (`-`), multiplication (`*`), division (`/`), modulo (`%`), power (`**`), and parenthesized sub-expressions.

```hns
static var crit_bonus = 0.25

augment {
    name = "&6Precision Fragment"
    tooltipItemAbilities = [
        {
            abilityTitle = "&7Precise Strike"
            abilityDescription = "&8Increases Critical Multiplier by &e+${crit_bonus * 100}%&8 while socketed."
        }
    ]
}
```

---

### 2.3 Hybrid Storage Architecture

To prevent multiplayer network desynchronization, packet bloat, and animation resets, HnS separates runtime memory targets:

1. **Transient State (`local var`):**
   - Lives in an in-memory session cache on the executing `LivingEntity` (Player, Zombie, Boss).
   - **Why NOT write `local var` to `ItemStack`?** In Minecraft 1.21+, modifying an `ItemStack`'s components on every weapon swing sends inventory sync packets to the client, causing the hand to stutter or play re-equip bobbing animations. Caching `local var` in transient entity memory provides nanosecond-level access with zero network or disk overhead.
   - Automatically cleaned up when the weapon is switched or combat disengages.

2. **Persistent State (`persistent var`):**
   - **For Item Scripts (`combat_item`, `augment`):** Persisted directly into the `ItemStack`'s Data Components (`CustomData`). If a weapon is dropped, placed in a chest, or traded with another player, its persistent progress (e.g., kill count, awakened rune charge) remains bound to that physical item.
   - **For Entity Scripts (`mob_modifiers`, future Mob AI scripts):** Persisted into the `LivingEntity`'s NeoForge Data Attachment, saving alongside chunk world data.

---

### 2.3 Procedural Statements & Control Flow

Event blocks inside `events { ... }` support dynamic procedural execution:

#### Conditionals (`if`, `else if`, `else`)
```hns
events {
    onAttackHit {
        if attack_index == 1 {
            playSound { sound = attack1, volume = 1.0, pitch = 1.0 }
        } else if attack_index == 2 {
            playSound { sound = attack2, volume = 1.0, pitch = 1.1 }
        } else {
            playSound { sound = attack3, volume = 1.2, pitch = 1.2 }
            igniteTarget { duration = 4 }
        }
    }
}
```

#### Safe Repetition Structures (SRS)
HnS prevents accidental server lockups and infinite loops by strictly requiring explicit termination conditions in all repetition structures:
- `repeatWhile <condition> { ... }`: Loop body executed while condition is true.
- `onEveryInteraction { ... }` *(Optional)*: Secondary step executed on every iteration loop (analogous to step increments).
- `stopWhen <condition>` *(Mandatory)*: Explicit safety brake condition. If met, breaks execution immediately.
- **Safety Cap:** The engine enforces a hard upper ceiling of 1,000 iterations per tick; if exceeded, the loop terminates automatically and logs a diagnostic warning via `FancyLogger`.

```hns
events {
    onAttackHit {
        repeatWhile energy_remaining >= 10.0 {
            energy_remaining = energy_remaining - 10.0
            spawnParticle { particle = "minecraft:flame", count = 3 }
        } onEveryInteraction {
            playSound { sound = "minecraft:entity.blaze.shoot" }
        } stopWhen target_health <= 0.0
    }
}
```

---

### 2.4 Operators & Comparators

#### Arithmetic Operators
| Operator | Description | Example |
|---|---|---|
| `+` | Addition / String concatenation | `count + 1`, `"sound_" + id` |
| `-` | Subtraction | `health - damage` |
| `*` | Multiplication | `base_val * 1.5` |
| `/` | Division | `timer / 20` |
| `%` | Modulo (remainder) | `attack_index % 3` |
| `**` | Exponentiation (power) | `2 ** 3` (evaluates to `8.0`) |

#### Comparison & Logical Operators
| Operator | Description | Behavior |
|---|---|---|
| `==` | Equal to | Compares numbers, booleans, or strings |
| `!=` | Not equal to | Negated equality |
| `<` | Less than | Numeric comparison |
| `<=` | Less than or equal to | Numeric comparison |
| `>` | Greater than | Numeric comparison |
| `>=` | Greater than or equal to | Numeric comparison |
| `&&` | Logical AND | Short-circuit evaluation |
| `\|\|` | Logical OR | Short-circuit evaluation |
| `!` | Logical NOT (unary) | Negates boolean expression |

---

## 3. Root Script Classes (Definitions)

### 3.1 `CombatItem`
Located at `data/<namespace>/combat_items/<name>.hns`. Defines the base archetype, stats, stances, movesets, and visual overrides of a weapon type or specific item.  
*Extends `ItemScriptableObject` (inheriting `attributes`, `tooltipData`, `itemCategory`, `events`, and `staticVariables`).*

#### Top-Level Fields

| Field | Type | Description | Default / Example |
|---|---|---|---|
| `fightstyle` | `String` | Identifier of the {@link FightStyle} choreography supplying stances and combo movesets. | `"hackersandslashers:sword"` |
| `weaponCategory` | `WeaponCategory` | High-level category: `MELEE` or `RANGED`. | `MELEE` |
| `itemCategory` | `ItemCategory` | Item gameplay type: `WEAPON`, `WEAPON_TOOL`, or `TOOL`. | `WEAPON` |
| `weaponStyle` | `WeaponStyle` | Combat archetype: `DAGGER`, `SWORD`, `GREATSWORD`, `KATANA`, `RAPIER`, `SPEAR`, `HALBERD`, `HAMMER`, `AXE`, `SCYTHE`, `GLOVES`, `UNKNOWN`. | `SWORD` |
| `handedness` | `WeaponHandedness` | Equipment requirement: `ONE_HANDED` or `TWO_HANDED`. | `ONE_HANDED` |
| `applyTo` | `Object` | Weapon targeting specification containing `byIdentifier` and/or `byKeywords` (see table below). | `{}` |
| `target` | `List<String>` | *(Legacy alias for `applyTo.byIdentifier`)* List of item registry IDs (`minecraft:iron_sword`) or tags (`#c:swords`). | Optional / empty |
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

#### `applyTo` Object

Targeting block defining which items receive the combat item configuration.

| Parameter | Type | Description | Example |
|---|---|---|---|
| `byIdentifier` | `List<String>` | Explicit item registry IDs (e.g., `"minecraft:iron_sword"`) or NeoForge/c item tags prefixed with `#` (e.g., `"#c:daggers"`). | `["minecraft:iron_sword", "#irons_spellbooks:staff"]` |
| `byKeywords` | `List<String>` | Heuristic keyword list matched against item registry names (longest keyword match wins). | `["dagger", "knife", "sai", "sickle", "shiv"]` |

```hns
applyTo {
    byIdentifier = ["minecraft:iron_sword", "#c:swords"]
    byKeywords = ["sword", "cutlass", "sabre"]
}
```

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
Located at `data/<namespace>/fightstyles/<name>.hns`. Defines the complete martial choreography (stances + combo movesets) for weapons and unarmed combat.  
*Extends `ScriptableObject` (inheriting `events` and `staticVariables`).*

In Hackers 'n Slashers' data-driven architecture:
- **`CombatItem`** represents the physical item hardware (attributes, scaling, reach, weight, and a pointer `fightstyle = "modid:style"`).
- **`FightStyle`** represents the performance/software (all stance animations and the combo attack tree).
- **Unarmed Combat:** Activated automatically when empty-handed (`punches.hns`) or via gear triggers (`trigger_items`).

| Field | Type | Description | Example |
|---|---|---|---|
| `trigger_items` | `List<String>` | Item IDs or tags that activate this fighting style. | `["#c:daggers", "minecraft:iron_sword"]` |
| `priority` | `Integer` | Evaluation priority (higher priority overrides lower styles). | `10` |
| `stances` | `StancesData` | Stance animations while this fight style is active. | `{ ... }` |
| `moveset` | `MovesetData` | Combo sequences assigned while this style is active. | `{ ... }` |

---

### 3.4 `MoveDefinition` *(Optional)*
Located at `data/<namespace>/moves/<name>.hns`. Defines an external attack move configuration.  
> [!NOTE]
> Creating files in `moves/` is **strictly optional**. For 99% of attacks, you can specify the PAL animation identifier directly inside combo steps (`attack = "modid:anim"`) with optional inline `hitType = "SLASH"`. The engine synthesizes fallback move definitions automatically.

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
| `hitType` | `HitType` | Hitbox geometry and damage delivery: `SLASH`, `THRUST`, `SMASH`, `SLAM`, `BLUNT`, `ON_HIT`, `NONE`. Inferred from animation name if omitted. | `SLASH` (or inferred) |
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
- `onJump`: Jump cycle animation supporting `jump_start`, `jump_vertex`, and `jump_end` timeline instructions.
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

### 4.5 `ScriptAttributeModifier`
Modifies vanilla entity attributes. Declared in `ItemScriptableObject.ScriptAttributeModifier` and inherited by all item scripts. Supports both map and list notation:

```hns
// Map notation (supports direct numbers or objects with operation)
attributes {
    "hackersandslashers:critical_multiplier" = 1.5
    "generic.attack_damage" {
        amount = 6.0
        operation = "set"                  // "set" (clears existing weapon modifiers and sets exact target base), "add_value", "add_multiplied_base", "add_multiplied_total"
    }
    "generic.attack_speed" {
        amount = 1.6
        operation = "set"
    }
}

// Or array notation:
attributes = [
    {
        attribute = "minecraft:generic.attack_damage"
        amount = 7.0
        operation = "set"                  // "set", "add_value", "add_multiplied_base", "add_multiplied_total"
        slot = "mainhand"                  // "mainhand", "offhand", "head", "chest", "legs", "feet", "any"
    }
]
```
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

### 6.12 `applyAttributeModifier`
Dynamically modifies any entity attribute on the acting player (e.g. `generic.attack_speed`, `generic.attack_damage`, `generic.movement_speed`). Seamlessly synchronized across client and server. Supports attack charge counters and safety timeout durations.

| Parameter | Type | Required | Description |
| :--- | :--- | :--- | :--- |
| `attribute` | String | Yes | Target attribute ID (e.g. `"generic.attack_speed"`, `"minecraft:generic.attack_damage"`). |
| `amount` | Number | Yes | Value modifier amount. |
| `operation` | String / Int | No | Modifier operation: `"add_value"` (`0`), `"multiply_base"` (`1`), or `"multiply_total"` (`2`). Default: `"add_value"`. |
| `charges` | Integer | No | Number of attack strikes this buff persists for. Decremented at attack conclusion. Default: `0` (no charge limit). |
| `duration` | Integer | No | Safety expiration duration in ticks (20 ticks = 1s). Default: `0` (no timeout). |
| `id` | String | No | Custom identifier for the modifier. Default: auto-generated from attribute path. |

```hns
applyAttributeModifier {
    attribute = "generic.attack_speed"
    amount = 1.5                // +150% attack speed (attacks execute 2.5x faster)
    operation = "multiply_base"
    charges = 2                 // Buff applies to the next 2 attacks
    duration = 60               // 3-second safety expiration timeout
}
```

### 6.13 `triggerAutoAttack`
Automatically triggers one or more immediate combat attacks without requiring manual player input. Seamlessly integrates with the player's weapon combo chain, queuing consecutive strikes to release at each attack window.

| Parameter | Type | Required | Description |
| :--- | :--- | :--- | :--- |
| `count` | Integer | No | Number of automated strikes to unleash back-to-back. Default: `1`. |
| `power` | Boolean | No | Whether the automated strikes execute as power attacks. Default: `false`. |

```hns
triggerAutoAttack {
    count = 2   // Triggers 2 rapid consecutive strikes
    power = false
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

## 8. Script Object System & Architecture

### 8.1 Declarative Root Objects & Validation

Every `.hns` script file represents a self-contained definition that must explicitly declare its root object type. The engine enforces a strict **one root object per file** rule to ensure structural integrity and predictable lifecycle management across datapacks.

Supported root object types include:
- `combat_item { ... }` - Weapon movesets, handling, attributes, stances, and combo events.
- `augment { ... }` - Runes and fragments socketed into equipment, granting passive stats and combat hit triggers.
- `fightstyle { ... }` - Unarmed and martial art fighting styles triggered by equipped armor sets or condition tags.
- `move { ... }` - Custom animation, damage window, and trajectory definitions.
- `mob_modifiers { ... }` - Data-driven mob AI goals, modifiers, and behavior overrides.
- `envelopment { ... }` - Weapon elemental coating and visual aura effects.
- `trail { ... }` - Slashing trail geometry, colors, textures, and spark effects.

#### Root Declaration Example
```hns
combat_item {
    weaponStyle = "SWORD"
    
    handling {
        drawDurationTicks = 6
        readyStanceDelayTicks = 4
    }

    events {
        onAttackHit {
            // Procedural actions, conditionals, and SRS statements
        }
    }
}
```

---

### 8.2 Object Hierarchy & Generic Capabilities

All domain script classes inherit from an object-oriented hierarchy rooted in `ScriptableObject`:

```mermaid
classDiagram
    class ScriptableObject {
        +ResourceLocation id
        +Map~String, Object~ staticVariables
        +Map~String, Object~ initialLocalVariables
        +Map~String, Object~ persistentVariables
        +Map~String, ScriptEventBlock~ eventBlocks
        +Map~String, Map~String, JsonObject~~ events
        +hasEvents()
        +getEventBlock(name)
        +populateFromParsedScript(parsed)
    }

    class CombatItem {
        +WeaponStyle weaponStyle
        +WeaponHandlingData handling
        +MovesetData moveset
        +List~String~ target
        +mergeWith(other)
    }

    class RuneDefinition {
        +AugmentType augmentType
        +String name
        +int colorModifier
        +String itemTexture
        +String runeTooltipNameDecorator
        +List~TooltipAbility~ tooltipAbilities
        +List~ScriptAttributeModifier~ attributes
    }

    class FightStyle {
        +int priority
        +List~String~ triggerItems
        +MovesetData moveset
    }

    ScriptableObject <|-- CombatItem
    ScriptableObject <|-- RuneDefinition
    ScriptableObject <|-- FightStyle
```

#### Shared Generic Capabilities
Every subclass inheriting from `ScriptableObject` automatically gains:
1. **Procedural Event Engine:** Can register and compile procedural `events { ... }` containing conditions, loops, and action calls.
2. **Variable System:** Native support for `static var`, `local var`, `persistent var`, and inferred `var`.
3. **Scoping Isolation:** State variables are uniquely isolated by `sourceKey` (e.g. `rune_slot_0_<id>`), preventing cross-item variable collisions.

---

### 8.3 File Identifier Resolution & Error Handling

#### Identifier Resolution (`cleanId`)
The identifier (`ResourceLocation`) of any script is derived purely from its namespace and simple filename, stripped of folder prefixes and file extensions:
- `data/hackersandslashers/combat_items/sword.hns` -> `hackersandslashers:sword`
- `data/hackersandslashers/augments/runes/fire_rune.hns` -> `hackersandslashers:fire_rune`
- `data/hackersandslashers/augments/fragments/fury_fragment.hns` -> `hackersandslashers:fury_fragment`
- `data/irons_spellbooks/combat_items/hellrazor.hns` -> `irons_spellbooks:hellrazor`

This clean identifier convention allows scripts to be organized logically in any subfolder while maintaining clean, predictable IDs across datapacks.

#### Non-Fatal Error Handling via `FancyLogger`
The scripting engine includes robust diagnostic error reporting. Syntax errors or malformed scripts are logged with contextual formatting via `FancyLogger` and gracefully ignored, ensuring the game server or client never crashes due to a datapack script error:
- **Missing Root Object:** Scripts without a recognized root block are safely skipped with a detailed warning.
- **Multiple Root Objects:** Scripts containing more than one root declaration block are flagged with line and column diagnostics.
- **Identifier Collision:** If two `.hns` files resolve to the same ID within the same namespace, a duplicate warning is recorded with actionable resolution suggestions.
