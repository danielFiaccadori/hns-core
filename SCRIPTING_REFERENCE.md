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
9. [Ability System, VFX, SFX & Dynamic Asset Architecture](#9-ability-system-vfx-sfx--dynamic-asset-architecture)
   - [Object Hierarchy & Polymorphic Foundations](#91-object-hierarchy--polymorphic-foundations)
   - [Dynamic Asset Pipeline & Virtual Resource Pack](#92-dynamic-asset-pipeline--virtual-in-memory-resource-pack)
   - [Directory Discovery & Flexible Layout](#93-directory-discovery--flexible-layout)
   - [Sound Effect Definition](#94-sound-effect-definition-soundeffect)
   - [Visual Effect Suite](#95-visual-effect-suite-visualeffect)
   - [Ultimate Ability Definition](#96-ultimate-ability-definition-ultimate)
   - [Safety Guarantees & Edge Case Handling](#97-safety-guarantees--edge-case-handling)
   - [Implementation Roadmap](#98-implementation-roadmap)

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
        +String weaponStyle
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

> [!IMPORTANT]
> **`setup` Constructor Contract:** A `setup { ... }` block is **mandatory**. It must declare non-empty `applyTo` (or `target`), `itemCategory`, `handedness`, and (whenever `itemCategory = "WEAPON"`) `fightstyle`. Optional loose components (`attributes`, `weaponAttributes`, `handling`, `hitboxData`, `scale_override`, `tooltipItemAbilities`, etc.) sit directly at the root level alongside `setup` and `events`.

#### Constructor (`setup`) & Core Fields

| Field | Location | Type | Description | Default / Example |
|---|---|---|---|---|
| `applyTo` | `setup` (Required) | `Object` | Weapon targeting specification containing `byIdentifier` and/or `byKeywords`. | See below |
| `itemCategory` | `setup` (Required) | `ItemCategory` | Item gameplay type: `WEAPON`, `WEAPON_TOOL`, or `TOOL`. | `"WEAPON"` |
| `handedness` | `setup` (Required) | `WeaponHandedness` | Equipment requirement: `ONE_HANDED`, `TWO_HANDED`, or `MULTI_HANDED`. | `"ONE_HANDED"` |
| `fightstyle` | `setup` (Required for `WEAPON`) | `String` | Identifier of the {@link FightStyle} choreography supplying stances and combo movesets. | `"hackersandslashers:sword"` |
| `weaponCategory` | `setup` (Optional) | `WeaponCategory` | High-level category override: `MELEE` or `RANGED`. | `"MELEE"` |
| `weaponStyle` | `setup` (Optional) | `String` | Dynamic combat archetype / category name displayed in tooltip (`DAGGER`, `SWORD`, `KATANA`, etc.). | `"SWORD"` |
| `ultimate` | `setup` (Optional) | `String` | Identifier of the associated {@link UltimateAbility}. | `"hackersandslashers:katana_ultimate"` |

#### Loose Root Components (`CombatItem`)

| Component Key | Component Class | Description | Default / Example |
|---|---|---|---|
| `weaponDisplayIcon` | `WeaponDisplayIconComponent` | Resource path to the icon displayed in the combat GUI. | `"hackersandslashers:textures/gui/icons/sword.png"` |
| `attackSound` | `CombatSoundComponent` | Global fallback swing sound if an attack step does not define one. | `"hackersandslashers:base_whoosh"` |
| `scale_override`, `offset_x`, `offset_y`, `offset_z` | `VisualTransformComponent` | Model scale multiplier and 3D rendering offset vectors. | `1.0` / `0.0` |
| `weaponAttributes` | `WeaponAttributesComponent` | Nested combat stats (`criticalMultiplier`, `armorPenetration`, `attackRange`, `lethality`, `bashKnockbackMultiplier`). | `{}` |
| `attributes` | `AttributesComponent` | List or map of vanilla/custom Minecraft attribute modifiers. | `[]` |
| `progressionScaling` / `progression_scaling` | `ProgressionScalingComponent` | Weapon mastery level scaling parameters. | `{}` |
| `handling` | `WeaponHandlingComponent` | First-person camera sway, tilt, and momentum tracking. | `{}` |
| `hitboxData` | `HitboxComponent` | Weapon blade reach and trail anchor vectors. | `{}` |
| `tooltipData` / `tooltipItemAbilities` / `tooltipItemDescription` | `TooltipComponent` | Custom item tooltip header, description, lore, and abilities. | `{}` |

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

| Field | Location | Type | Description | Example |
|---|---|---|---|---|
| `type` / `augment_type` | `setup` (Required) | `AugmentType` | Augment category: `RUNE`, `FRAGMENT`, or `SOUL_GEM`. | `"RUNE"` |
| `name` | `setup` (Required) | `String` | Display name of the augment (supports color codes `&c`, `&6`, etc.). | `"&cFire Rune"` |
| `color_modifier` | `setup` (Required) | `String` | Hex color code (`#RRGGBB` or `#AARRGGBB`) used to tint sockets and visuals. | `"#FF4400"` |
| `item_texture` | Root Component | `String` | Optional item model/texture override path (`AugmentVisualsComponent`). | `"hackersandslashers:item/fire_rune"` |
| `rune_tooltip_name_decorator` | Root Component | `String` | Icon or ornament image path displayed in the item tooltip header (`AugmentVisualsComponent`). | `"data/hackersandslashers/icons/rune_flourish.png"` |
| `tooltipItemAbilities` | Root Component | `List<Object>` | Abilities displayed in the tooltip (`TooltipComponent`). | See example below |
| `attributes` | Root Component | `List<Object>` | Passive attribute modifiers applied while socketed (`AttributesComponent`). | `[...]` |
| `events` | Root Block | `Object` | Event listener mappings reacting to combat lifecycle triggers. | `{ onAttackHit { ... } }` |

---

### 3.3 `FightStyle`
Located at `data/<namespace>/fightstyles/<name>.hns`. Defines the complete martial choreography (stances + combo movesets) for weapons and unarmed combat.  
*Extends `ScriptableObject` (inheriting `events`, `components`, and `staticVariables`).*

In Hackers 'n Slashers' data-driven architecture:
- **`CombatItem`** represents the physical item hardware (targeting, category, attributes, handling, hitbox, and a `fightstyle = "modid:style"` link).
- **`FightStyle`** represents the performance/software (combat archetype identity, stance animations, and combo attack tree inside `setup { ... }`).
- **Unarmed Combat:** Activated automatically when empty-handed (`punches.hns`) or via gear triggers (`trigger_items`).

| Field | Location | Type | Description | Example |
|---|---|---|---|---|
| `weaponCategory` | `setup` (Required) | `WeaponCategory` | `MELEE` or `RANGED`. | `"MELEE"` |
| `weaponStyle` | `setup` (Required) | `String` | Style identifier (e.g. `"KATANA"`, `"SWORD"`, `"BOW"`). | `"SWORD"` |
| `handedness` | `setup` (Required) | `WeaponHandedness` | `ONE_HANDED`, `TWO_HANDED`, or `MULTI_HANDED`. | `"ONE_HANDED"` |
| `ultimate` | `setup` (Key Required, value nullable) | `String` \| `null` | Ultimate ability identifier, or `null` if none. | `null` |
| `stances` | `setup` (Required) | `StancesData` | Stance animations while active (individual stance keys may be `null` or empty). | `{ ... }` |
| `moveset` | `setup` (Required) | `MovesetData` | Combo sequences assigned while this fight style is active. | `{ ... }` |
| `trigger_items` | `setup` / Root (Optional) | `List<String>` | Item IDs or tags that activate this fighting style. | `["#c:daggers"]` |
| `priority` | `setup` / Root (Optional) | `Integer` | Evaluation priority (higher priority overrides lower styles). | `10` |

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
| `weaponVfx` | `Object` | Weapon VFX (`weapon_vfx`) override for this specific swing. | `{ ... }` |
| `trailBones` | `List<String>` | Bone names on the player model to anchor the trail effect. | `["right_arm", "right_item"]` |
| `visuals` | `WeaponHitboxData` | Visual start and end vectors along the blade for trails. | `{ ... }` |
| `sounds` | `Map<String, List<SoundLayer>>` | Sound layers organized by phase (`swing`, `impact`, etc.). | See SoundLayer |

---

### 3.5 `MobModifiersOverride`
Located at `data/<namespace>/mob_modifiers/<name>.hns`. Configures AI perception, custom movesets, and parry timings for entities.  
*Extends `ScriptableObject` (inheriting `events`, `components`, and `staticVariables`).*

| Field | Location | Type | Description |
|---|---|---|---|
| `priority` | `setup` (Required) | `Integer` | Evaluation priority against other mob modifiers. |
| `modifiers` | `setup` (Required) | `List<String>` | List of active modifier behaviors (e.g. `"hackersandslashers:agile"`). |
| `stances` | Root Component (`MobStancesComponent`) | `Map<String, String>` | Stance animation overrides for mob states. |
| `perception.*` | Root Component (`MobPerceptionComponent`) | `Object` | `visionRange`, `listeningRange`, `fieldOfView`, `visualAccuracy`, `auditiveAccuracy`, `packTactics`, `hasTrueSight`. |
| `combat.*` | Root Component (`MobCombatComponent`) | `Object` | `attackRange`, `parryStartTick`, `parryEndTick`, `unarmedMoveset`, `oneHandedSingle`, `oneHandedDual`, `twoHanded`. |

---

### 3.6 `EnvelopmentDefinition`
Located at `data/<namespace>/scripts/envelopments/<name>.hns`. Configures weapon coatings and magical blade envelopments (e.g. flaming swords, poison drippings).

| Field | Location | Type | Description |
|---|---|---|---|
| `layers` | `setup` (Required) | `List<TrailLayer>` | List of visual aura and trail layers applied along the blade surface. |

---

### 3.7 `weapon_vfx` (`TrailDefinition`)
Located at `data/<namespace>/scripts/weapon_vfx/<name>.hns`. High-fidelity weapon VFX (`weapon_vfx`) scripts controlling slash ribbon trails, impact effects, and visual behaviors during combat swings.

| Field | Location | Type | Description | Default |
|---|---|---|---|---|
| `layers` | `setup` (Required) | `List<TrailLayer>` | Primary slash trail visual layers (may be `[]` for particle-only trails). | `[]` |
| `thicknessLayers` | Root Component (`TrailExtrasComponent`) | `List<TrailLayer>` | Inner core ribbon layers for bloom and intensity. | `[]` |
| `impactParticle(s)` | Root Component (`TrailExtrasComponent`) | `TrailLayer` / `List` | Particles emitted along the blade upon hitting a target. | `[]` |
| `terrainSliceParticle(s)`| Root Component (`TrailExtrasComponent`) | `TrailLayer` / `List` | Sparks/debris emitted when the blade collides with blocks. | `[]` |
| `uvMode` | Root Component (`TrailExtrasComponent`) | `TrailUvMode` | UV mapping technique: `ARC_PROGRESS`, `NORMALIZED_STEP`, `STRETCH`. | `ARC_PROGRESS` |
| `referenceLength` | Root Component (`TrailExtrasComponent`) | `Float` | Reference arc length in blocks for texture wrapping. | Optional |

---

### 3.8 `ScriptLibrary` (`library` / `utils`)
Located at `data/<namespace>/libraries/<name>.hns`. Exports reusable parameterized procedural actions (`action` / `func`) using `param var` inputs with optional default values.

```hns
static var default_pitch = 1.0

library {
    setup {
        id = "combatUtils"
    }

    action burstFlash {
        param var soundId = "hackersandslashers:player_parry"
        param var volume = 1.0
        local var effectivePitch = default_pitch * 1.1

        playSound for all {
            sound = soundId
            volume = volume
            pitch = effectivePitch
        }
    }
}
```

Invoke exported actions inside any `events { ... }` block using named key-value arguments (`{ ... }`, omitting optional params to use defaults) or positional arguments (`(...)`):

```hns
events {
    onDefenseHit {
        combatUtils.burstFlash { volume = 0.8 }
        // Or positional: combatUtils.burstFlash("hackersandslashers:player_parry", 0.8)
    }
}
```

| Rule | Description |
|---|---|
| `setup.id` (Required) | Lookup identifier / alias used before `.` in calls (e.g. `combatUtils`). Reserved `event` namespace cannot be used. |
| `param var name [= default]` | Allowed only at top level of a library `action`/`func`. Bound per call in an isolated local frame. |
| Inherited Context | Library functions inherit the caller's read-only `event.*` parameters and active `at <target>` subject. |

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

| Domain | Supported Phases | Default Subject | Execution Side | Common Aliases & Parameters |
|---|---|---|---|---|
| **`Attack`** | `Input`, `Pre`, `During`, `Post`, `Hit`, `Crit` | `player` | `Client` (`Input`), `Server` (`Hit`/`Crit`), `Both` (`Pre`/`During`/`Post`) | `onAttackInput` (`isJumping`, `onGround`, `isMounted`, `isGuarding`, `isSprinting`, `isCrouching`, `isInWater`, `isGrappling`, `isDualWielding`, `weaponStyle`, `handedness`, `energy`, `comboIndex`); `onAttackHit`, `onAttackCrit`, `onAttackRelease` (`player`, `attacker`, `target`, `damage`, `isCrit`, `critType`, `critTypes`, `critMultiplier`, `attackTag`) |
| **`Charge`** | `Pre`, `During`, `Post` | `player` | `Both` | `onChargeStart`, `onCharging`, `onChargeRelease` — `player`, `step`, `chargeTicks`, `chargeRatio` |
| **`Defense`** | `Pre`, `Hit`, `Break`, `Post` | `defender` (`Hit`), `player` (`Pre`/`Break`/`Post`) | `Server` | `onDefenseStart`, `onDefenseHit`, `onDefenseBreak`, `onDefenseEnd` — `defender`, `attacker`, `breaker`, `damage`, `mitigatedDamage`, `defenseElapsedTicks`, `isProjectile`, `isMelee` |
| **`Dodge`** | `Pre`, `During`, `Post` | `player` | `Both` | `onDodge` — `player`, `direction` |
| **`Dash`** | `Pre`, `During`, `Post` | `player` | `Both` | `onDash` — `player`, `distance` |
| **`Grapple`** | `Pre`, `Hit`, `Pull`, `Post` | `player` | `Server` (`Hit`/`Pull`), `Both` (`Pre`/`Post`) | `onGrappleHit`, `onGrapplePull` — `player`, `target`, `distance` |
| **`Posture`** | `Break`, `Recover` | `target` | `Server` | `onPostureBreak` — `target`, `attacker`, `posture` |
| **`Kill`** | `Instant` | `attacker` | `Server` | `onKill` — `attacker`, `target`, `damage` |
| **`Keybind`** | `Pre`, `During`, `Post` | `player` | `Both` | `onKeyPress`, `onKeyRelease` — `player`, `key` |
| **`Ability`** | `Pre`, `During`, `Post`, `Success`, `Fail` | `player` | `Server` (`Pre`/`Post`/`Success`/`Fail`), `Both` (`During`) | `onAbilityStart`, `onAbilitySuccess` — `player`, `target`, `abilityId` |

---

### 5.2 Event Phases
- `Pre` (`Start`, `Press`, `Begin`, `Windup`): Initial trigger before execution starts.
- `During` (`Active`, `Tick`, `Hold`, `Loop`): Continuous trigger during every tick of the action.
- `Post` (`Release`, `End`, `Finish`, `Recovery`): Triggered when the action completes or is released.
- `Hit` (`Impact`): Triggered when the weapon connects with a target entity (or when a defensive stance absorbs an incoming hit).
- `Crit` (`Critical`): Triggered specifically when an attack lands as a critical strike.
- `Success`: Triggered when an interaction succeeds (e.g. ability activation or parry-like window).
- `Fail` (`Failure`): Triggered when an interaction fails.
- `Pull`: Triggered when a grapple reel-in starts.
- `Break`: Triggered when posture resets or a defensive stance is broken.
- `Recover`: Triggered when posture resets back to full.
- `Instant`: Immediate trigger with no duration (e.g. kill).
- `Input`: Triggered immediately on combat attack input before selecting the base combo sequence (`onAttackInput`). Using `performAttack { ... }` inside `onAttackInput` starts the custom step (if its animation exists and resources/cooldown allow) and consumes the input so the base combo does not execute underneath.

### Parameterized Abilities (`param var` in `setup` & `"id" { ... }`)
`passive_ability`, `basic_ability`, and `ultimate` may declare default input parameters inside `setup { ... }` using `param var name [= defaultValue]`:

```hns
passive_ability {
    setup {
        id = "hackersandslashers:jump_attack"
        param var attack = "hackersandslashers:hnsattack_one_handed_mace_slam"
        param var haste = 1.0
    }
    // ...
}
```

When attaching abilities to a `fightstyle`, `combat_item`, or `augment`, pass overrides cleanly using `"id" { ... }` (keeping `id` outside braces as an immutable identifier):

```hns
abilities = [
    "hackersandslashers:parry",
    "hackersandslashers:jump_attack" {
        haste = 1.5
        weaponVfx = "hackersandslashers:trail_smash"
    }
]
```

---

### 5.3 Cadence & Chance Modifiers

You can prefix any event name with cadence numbers or random probability percentages:

- **Cadence Prefix (`on<N>...` or `every<N>...`):**
  - `on3AttackHit` — Triggers on every 3rd attack hit (1st, 2nd hit do nothing; 3rd hit triggers and resets count).
  - `every5DefenseHit` — Triggers on every 5th blocked/defended hit.
- **Chance Prefix (`random<Pct>` or `chance<Pct>`):**
  - `on50RandomAttackHit` — Has a 50% probability to trigger on hit.
  - `onChance25Crit` — Has a 25% probability to trigger on critical strikes.
- **Combined Cadence & Chance:**
  - `on3Random50AttackHit` — On every 3rd attack hit, has a 50% chance to execute.

---

### 5.4 Event Parameters (`event.<param>`) & Target Scoping (`at <param> { ... }`)

Every event injects its schema-defined parameters (such as `attacker`, `defender`, `target`, `player`, `damage`, `mitigatedDamage`, `defenseElapsedTicks`, `isMelee`, `isProjectile`) into a dedicated read-only **`event`** namespace validated against `CombatEventRegistry` at parse time:
- Always read event parameters with the **`event.<param>`** prefix inside expressions and conditions (e.g., `if event.isMelee && event.damage > 10 { ... }`). Unprefixed names resolve strictly as script variables (`local`, `persistent`, or `static`).
- Assigning to `event.*` (such as `event.damage = 0`) or referencing an unknown `event.<param>` for that event fails at parse time.
- Rebind the active entity subject for nested statements using lowercase **`at <param> { ... }`** or **`at event.<param> { ... }`** (validates at parse time that `<param>` is an entity target on that event, or `self`/`subject`):

```hns
onDefenseHit {
    if event.isMelee && event.defenseElapsedTicks <= 10 && event.attacker {
        at attacker {
            applyFlinch { duration = 20 }
            knockback { strength = [0.0, 0.2, 1.0] }
        }
        at defender {
            spawnVfxEntity for self {
                model = "hackersandslashers:vfx/parry_flash"
                duration = 12
            }
            playSound for all {
                sound = "minecraft:item.shield.block"
                volume = 1.0
                pitch = 1.2
            }
        }
    }
}
```

---

## 6. Built-in Action Callbacks (Functions)

Configured inside an event listener block (or inside an `at <param> { ... }` scope). Handled by `ActionExecutor`.

### Audience Scoping (`for self` / `for all`)
Audiovisual actions that can either be broadcast globally or shown strictly to the local/owning player accept an optional lowercase **`for self`** or **`for all`** modifier before `{ ... }`:
- **Supported (multi-audience):** `playSound`, `spawnParticle`, `spawnParticleShape`, `spawnSingleParticle`, `spawnVfxEntity`, `playAnimation` (defaults to `for all` when omitted).
- **Disallowed:** Pure server gameplay mutations (`heal`, `healPlayer`, `knockback`, `applyFlinch`, `applyEffect`, `igniteTarget`, `applyImpulse`, `applySuspendedGravity`, `applyCollisionModifier`, `applyAttributeModifier`, `redirectFightstyle`, `resetFightstyle`) and inherently client-local actions (`replaceCrosshair`, `triggerAutoAttack`, `applyEnvelopment`) reject `for` at parse time.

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

### 6.14 `knockback`
Applies a directional, physics-based knockback or impulse to the target entity. Operates in local player space (relative to the attacker's look direction): `+Z` is forward (away from attacker), `-Z` is backward (pulls towards attacker), `+X` is right, `-X` is left, and `+Y`/`-Y` is vertical elevation or downward spike. Player attacks in HnS have 0% vanilla knockback by default, allowing creators to sculpt exact knockback per strike or finisher.

| Parameter | Type | Required | Description |
| :--- | :--- | :--- | :--- |
| `strength` | Array [x, y, z] / Number | Yes | 3D local knockback impulse vector `[lateral, vertical, forward]`, or single float for forward push. |
| `ignoreResistance` | Boolean | No | Whether to ignore target's `generic.knockback_resistance` (e.g. for ultimate attacks). Default: `false`. |

```hns
// Uppercut / Slam launcher (launches enemy into the air)
knockback {
    strength = [0.0, 1.4, 0.2]
    ignoreResistance = false
}

// Forward finisher push
knockback {
    strength = [0.0, 0.15, 1.5]
}

// Scythe pull (pulls target towards player)
knockback {
    strength = [0.0, 0.1, -1.2]
}
```

---

## 7. Comprehensive `.hns` Example

Below is a complete, production-ready combat script demonstrating how all components integrate into an `.hns` preset:

```hns
# ==========================================================
# Hackers & Slashers - Katana Combat Script & Preset
# ==========================================================

combat_item {
    setup {
        applyTo {
            byIdentifier = ["minecraft:iron_sword", "hackersandslashers:steel_katana"]
            byKeywords = ["katana"]
        }
        itemCategory = "WEAPON"
        weaponCategory = "MELEE"
        weaponStyle = "KATANA"
        handedness = "TWO_HANDED"
        fightstyle = "hackersandslashers:katana"
    }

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
- `weapon_vfx { ... }` - Weapon VFX (`weapon_vfx`) scripts: slashing trail geometry, colors, textures, impact effects, and spark effects.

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
        +String weaponStyle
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

# 9. Ability System, VFX, SFX & Dynamic Asset Architecture

## 9.1 Object Hierarchy & Polymorphic Foundations

The ability and effect framework expands upon the engine's core `ScriptableObject` model to ensure complete polymorphism, extensible skill behaviors, and decoupling from weapon fightstyles.

```mermaid
classDiagram
    class ScriptableObject {
        +ResourceLocation id
        +Map~String, Object~ staticVariables
        +Map~String, Map~String, JsonObject~~ events
        +hasEvents()
        +getEventActions(eventName)
    }
    class Ability {
        +int durationTicks
        +Map~String, Object~ properties
        +onCast(context)
        +onTick(context)
        +onEnd(context)
    }
    class UltimateAbility {
        +int requiredStylePoints
        +boolean consumeAllStyle
        +boolean freezeEnergyDecay
    }
    class ScriptableEffect {
        +ResourceLocation id
        +String assetPath
    }
    class ScriptableSoundEffect {
        +float volume
        +float pitch
        +String attenuation
        +String subtitle
        +byte[] audioData
    }
    class ScriptableVisualEffect {
        +ResourceLocation texture
        +List~ParticleShapeData~ particleShapes
        +List~SingleParticleData~ singleParticles
        +List~DummyEntityData~ dummyEntities
        +ScreenEffectData screenEffect
    }

    ScriptableObject <|-- Ability
    Ability <|-- UltimateAbility
    ScriptableObject <|-- ScriptableEffect
    ScriptableEffect <|-- ScriptableSoundEffect
    ScriptableEffect <|-- ScriptableVisualEffect
```

### Core Design Rules
1. **Generic Base (`Ability`):** Handles duration tracking, tick execution, and event callbacks. Serves as the base for future active weapon skills, spellcasting abilities, and dash skills.
2. **Specialized Extension (`UltimateAbility`):** Inherits from `Ability`, introducing combat Style Points requirements (defaults to 100 style points), HUD meter integration (pod highlighting), and docked energy decay locking.
3. **Decoupled Effects (`ScriptableVisualEffect` & `ScriptableSoundEffect`):** Standalone asset-driven effect definitions that can be triggered across any combat event (`onAbilityCast`, `onAttackHit`, `onParrySuccess`, `onDodge`).
4. **Native Static Variable Substitution:** Static variables (`static var`) are supported natively across all declarations in abilities, VFX, and SFX without requiring custom parser modifications:
```hns
static var sfxId = "hackersandslashers:katana_ultimate"
static var sfxPath = "sounds/katana_ult.ogg"

soundEffect {
    id = sfxId
    filePath = sfxPath
}
```

---

## 9.2 Dynamic Asset Pipeline & Virtual In-Memory Resource Pack

To eliminate the Minecraft restriction requiring sound registrations (`sounds.json`) and audio files (`.ogg`) to exist in client-side Resource Packs, HnS features an in-memory runtime asset bridge.

```mermaid
flowchart TD
    subgraph ServerSide ["Server (Datapack Loading & Network Sync)"]
        DP["Datapack Files (Physical .ogg/.png or inline Base64)"] --> Loader["DynamicAssetLoader"]
        Loader --> Registry["DynamicAssetRegistry (Server Memory)"]
        Registry --> Packet["S2C_PacketSyncDynamicAssets"]
    end

    Packet --> ClientSync["Client Network Receiver"]

    subgraph ClientSide ["Client (Runtime Virtual Engine)"]
        ClientSync --> Cache["DynamicAssetManager (RAM Cache)"]
        Cache -->|Textures .png| VRAM["NativeImage -> OpenGL VRAM (DynamicTexture)"]
        Cache -->|Audio .ogg| VRP["HnS Virtual Resource Pack (PackResources)"]
        VRP --> SM["SoundManager.registry Injection"]
        SM --> OpenAL["Minecraft SoundManager / OpenAL Audio Device"]
    end
```

### Key Advantages
- **Dual Loading Modes:**
  - **Physical File Mode (Recommended):** Datapack creators simply drop `.ogg` or `.png` files directly inside `data/<namespace>/scripting/assets/` (or relative paths). The server loader reads raw bytes automatically. **No manual Base64 conversion required.**
  - **Inline Base64 Mode:** Creators can provide inline Base64 payloads directly in scripts for single-file self-contained distribution.
- **In-Memory Virtual Resource Pack (`PackResources`):** NeoForge client intercepts `ResourceManager.getResource()` queries for dynamic sounds and feeds byte streams directly from memory via `ByteArrayInputStream`.
- **Dynamic SoundManager Injection:** Newly synchronized sound IDs are registered into `SoundManager.registry` in memory, allowing them to play immediately upon connection or `/reload` without triggering slow F3+T client reloads.

---

## 9.3 Directory Discovery & Flexible Layout

Scripts and assets are discovered under `data/<namespace>/scripting/`. The engine supports both strict folder hierarchies and flat unified layouts.

```
data/<namespace>/
  └── scripting/
        ├── fightstyles/          (Optional categorized folder)
        ├── ultimates/            (Optional categorized folder)
        ├── effects/              (Optional categorized folder)
        ├── assets/
        │     ├── sounds/         (.ogg audio files)
        │     └── textures/       (.png texture files)
        └── katana_domain.hns     (Or all .hns files placed directly at the root)
```

The reload listener derives script identity from the declared root block (`ultimate`, `ability`, `soundEffect`, `visualEffect`) rather than the directory path, giving datapack creators complete structural freedom.

---

## 9.4 Sound Effect Definition (`soundEffect`)

Defines an external audio asset with playback metadata and volume attenuation.

```hns
static var sfxId = "hackersandslashers:katana_ultimate"

soundEffect {
    id = sfxId
    filePath = "assets/sounds/katana_ult.ogg" // Relative to datapack root or namespace
    volume = 1.0
    pitch = 1.0
    attenuation = "LINEAR"                    // LINEAR, EXPONENTIAL, NONE (UI sound)
    subtitle = "subtitles.hackersandslashers.katana_ultimate"
}
```

---

## 9.5 Visual Effect Suite (`visualEffect`)

A comprehensive declarative visual suite supporting spatial shapes, ground contour snapping, spritesheet particle animations, and lightweight visual dummy entities.

```hns
visualEffect {
    id = "hackersandslashers:demonic_rift"
    texture = "hackersandslashers:textures/vfx/demonic_slash.png"

    // 1. Geometric particle emission along a trajectory
    spawnParticleShape {
        shape = "LINE"                       // LINE, CIRCLE, CONE, ARC, BURST, BOX
        startOffset = [0.0, 0.1, 0.0]        // Starts at player feet
        endOffset = [0.0, 0.1, 10.0]         // Projects 10 blocks forward
        density = 24                         // Total particles rendered across length
        durationTicks = 20
        snapToGround = true                  // Raycasts vertically to snap perfectly to terrain contours
        billboard = false                    // Flat on ground (false) or facing camera (true)

        animation {
            columns = 3
            rows = 2
            totalFrames = 6
            interpolate = true               // Smooth blending between frames
        }
    }

    // 2. Focused single particle / burst
    spawnSingleParticle {
        offset = [0.0, 2.5, 0.0]
        velocity = [0.0, -0.25, 0.0]
        scale = 1.5
        durationTicks = 12
        animation {
            columns = 3
            rows = 2
            totalFrames = 6
            interpolate = true
        }
    }

    // 3. Lightweight Client-Only Visual Dummy Entity (Blockbench / PAL model)
    spawnDummyEntity {
        modelId = "hackersandslashers:yone_spirit_vfx"
        offset = [0.0, 0.0, 0.0]
        inheritRotation = true               // Matches player yaw and pitch
        animation = "dash_forward"           // PAL / Blockbench animation identifier
        scale = 1.5
        durationTicks = 30                   // Automatically discarded after 1.5s (Zero server tick lag)
    }

    // 4. Client Screen Feedback
    screenEffect {
        type = "FLASH"                       // FLASH, VIGNETTE, SPEED_LINES, DISTORTION
        color = "#2A0044"                    // Hex color tint
        intensity = 0.8
        durationSeconds = 0.35
    }
}
```

---

## 9.6 Ultimate Ability Definition (`ultimate`)

Defines an ultimate ability, its lifecycle events, periodic actions, and dynamic combat stance redirection.

```hns
static var ultDuration = 300 // 15 seconds

ultimate {
    setup {
        id = "hackersandslashers:fate_sealed"
        icon = "hackersandslashers:textures/gui/icons/fate_sealed.png"
        duration = ultDuration
    }

    events {
        // Triggered immediately when the ultimate is cast
        onAbilityCast {
            // Screen feedback and initial SFX
            screenEffect { type = "FLASH", color = "#8400ffff", durationSeconds = 0.25 }
            playSoundEffect { sound = "hackersandslashers:katana_ultimate", volume = 1.0, pitch = 1.0 }

            // Spatial VFX rift projection along the dash path
            playVisualEffect { visualEffect = "hackersandslashers:demonic_rift" }

            // High-speed invulnerable dash traversing enemies
            dash {
                distance = 10.0
                durationTicks = 6
                passThroughEntities = true
                invulnerable = true
            }

            // Cinematic activation animation
            playAnimation { animation = "hackersandslashers:hnsattack_one_handed_katana_ultimate" }

            // Area of Effect damage & upward launch
            areaDamage {
                shape = "LINE"
                length = 10.0
                width = 2.5
                damageMultiplier = 4.0
                knockback = [0.0, 0.65, 0.0] // Lifts targets into the air
                applyEffect { effect = "slowness", duration = 3, amplifier = 2 }
            }
        }

        // Triggered every tick during ability duration
        onAbilityTick {
            // Parameterized periodic action (Interval-based execution)
            everyTick {
                interval = 20                // Executes once per second (every 20 ticks)
                healPlayer { amount = 2 }
            }

            // Temporary Stance & Moveset Redirection (Depth-1 Protected)
            redirectFightstyle {
                fightstyle = "hackersandslashers:katana_empowered_state"
            }
        }

        // Triggered upon expiration, weapon swap, death, or cancellation
        onAbilityEnd {
            screenEffect { type = "SPEED_LINES", intensity = 0.5, durationSeconds = 0.3 }
            healPlayer { amount = 4 }
        }
    }
}
```

---

## 9.7 Safety Guarantees & Edge Case Handling

1. **Depth-1 Fightstyle Redirection:**
   - The player's active fightstyle is stored in `baseFightstyle`.
   - `redirectFightstyle` applies a temporary `overrideFightstyle`.
   - While an override is active, nested redirection attempts are ignored or overwrite the existing layer (`max stack depth = 1`), preventing infinite redirection loops or recursive stack overflow.
   - Upon `onAbilityEnd`, weapon slot scroll, unequip, or death, `overrideFightstyle` is automatically discarded, restoring `baseFightstyle`.
2. **Zero-Lag Dummy Entities (`DummyVfxEntity`):**
   - Implemented as a client-side visual model entity without server-side AI, pathfinding, or block collision checks.
   - Automatically cleans up after `durationTicks` expire.
3. **Terrain Contour Snapping (`snapToGround`):**
   - Employs a low-cost vertical block raycast to adapt shape vertices to hill, stair, and slope geometry, preventing visual clipping into ground voxels.
4. **Failure Resiliency:**
   - Missing audio files fall back to silence without throwing exceptions.
   - Missing textures fall back to magenta error checkerboards while logging clean diagnostics through `FancyLogger`.
   - Missing models or animations abort rendering safely.

---

## 10 IDEIAS DE IMPLEMENTAÇÃO PARA O SISTEMA DE EVENTOS E INTEROPERABILIDADE E TESTE COM PARRY

10.1 REFATORAÇÃO DO PARRY E CRIAÇÃO DO SISTEMA DE DEFENSE

Atualmente, o parry é uma mecânica hardcoded, tendo toda a sua lógica exposta dentro de um ParryManager. A primeira fase de alteração consistiu em trocar o ParryManager e todas as referências de parry, incluindo as keybinds, para defense

Agora, a próxima fase será a implementação da nova lógica e a nova filosofia por trás do sistema de defense. Antes, o bloqueio era uma mecânica com parâmetros fixos: ao clicar com o botão direito, bloqueava com o item, e se o bloqueio fosse feito exatamente no momento do ataque inimigo (dentro de uma janela), o jogador recebia menos dano, e stunnava o alvo. Caso não fosse bloqueado dentro da janela definida, ele só reduzia o dano tomado.

Agora, o sistema de defense vai realmente atuar como um bloqueio simples, vai reduzir o dano em 100% (bem simples, o oposto do ataque básico, isso conta como uma "defesa básica"), e consumir a energia do jogador baseado no dano tomado após os calculos de modificação de dano (como armadura e outras resistências no geral), caso o dano passe da quantidade de energia que o jogador possui, então o jogador recebe um efeito de guard break e é stunnado, sendo impossibilitado de executar ações. Ao soltar o botão de bloqueio, o jogador para de bloquear (o jogador precisa manter o botão pressionado para continuar bloqueando)

Além disso, o defense possuía um hard cap de tempo. Agora ele não terá mais, será possível se defender infinitamente.

A lógica de redução de dano, consumo de energia e TODAS as coisas do defense base, devem ser mantidas no código (por se tratarem de mecânicas base), com a possibilidade de alterarmos isso via .hns no futuro através de modificações de parÂmetros. Mas por enquanto, vamos manter sem a possibilidade de alterar os parâmetros numéricos

O defense bloqueará apenas dano vindo de frente, danos atrás, em área, ou abaixo do jogador, não são bloqueáveis (inclusive dano de queda, não é bloqueável)

A deflexão de projéteis agora se tornará um augment, posteriormente, portanto, não adicionar essa feature ainda

O defense não tem distinção de damagesource mais. As pessoas podem se defender de qualquer coisa que venha da direção do ataque (fazendo com que, por exemplo, sonic boom seja bloqueável, mas dano de queda não)

Esse sistema emitirá alguns eventos:

- onDefenseStart: é chamado a partir do momento em que um jogador pressiona o botão de defense (precisamos registrar)
- onDefenseHit: é chamado no momento que um jogador toma dano durate o bloqueio
- onDefenseBreak: é chamado no momento em que um jogador possui a defesa interrompida, por um guard break ou algo assim
- onDefenseEnd: é chamado quando o jogador solta o botão de bloquear


Dessa forma, vamos criar uma Ability built-in(que vai servir tanto para alteração quanto para exemplo de implementação) para que o jogador consiga anexá-la dentro dos combat_items, contendo a implementação da mecânica de parry

Para a Ability ser possível, teríamos que implementar um sistema de parâmetros dentro dos eventos. Por enquanto, podemos adicionar apenas os mais importantes:

- onDefenseStart (possuirá apenas o parâmetro player)
- onDefenseHit (possuirá o parâmetro defensor e attacker)
- onDefesneBreak (possuirá apenas o parâmetro player e breaker)
- onDefenseEnd (possuirá apenas o parãmetro player)

Além disso, também precisaremos padronizar os eventos das habilidades, eu notei que agora temos alguns parâmetros hardcoded, como onAbilityCast, no caso, é melhor a gente usar qual dos dois? Fiquei confuso sobre por qual motivo devemos manter ambos eventos e por qual motivo usar qual. O parry então deve ser uma habilidade passiva ou ativa? Poruqe não usarmos o onAbilityCast? Precisamos discutir sobre esse ponto

Mas eu pensei em usarmos um parâmetro com um prefixo, e um sulfixo, onde o prefixo seria para definir qual seria o alvo do evento, "doAt" e o sulfixo seria o alvo daquela ação, por exemplo, doAtPlayer, ou doAtAttacker:

events {

    onDefenseHit {
        at defender {
            heal [...]
        }
    }

    // Também é possível executar coisas apenas para um ou vários jogadores

    onDefenseHit {
        playSound for all { ... }

        at defender {
            spawnVfxEntity for self {
                
            }
        }
    }


}

Para o parry, seria bem simples, usaríamos o sistema de loops e variáveis que temos para podermos construir uma lógica de repetição:

local var isParryWindow = false

events {
    onDefenseStart {
        isParryWindow = true
    }

    afterTicks {
        ticks = 7 // Essa seria a janela de parry

        isParryWindow = false
    }

    onDefenseHit {
       if isParryWindow == true {
              
       }
    }
}

10.3 EVENT_EMITTER

por HnScript consistir em uma linguagem de escopo fechado (serve para gerenciar elementos "prontos", chamados ScriptableObjects), não é possível criar um objeto solto aberto. Dessa forma, para lançar eventos, usaríamos um tipo de objeto chamado event_emitter, que consiste em um objeto responsável apenas por lançar eventos sem ter um ScriptableObject em anexado.

event_emitter {

    onAttack {
        // Comportamento
    }

}

Dessa forma, comportamentos globais podem ser criados