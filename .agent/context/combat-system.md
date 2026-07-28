# Combat System Architecture

## Core Philosophy
- The entire combat system is a deep refactoring of vanilla mechanics, strictly inspired by traditional RPG and MMORPG games.
- Calculations for damage, entity state, and threat/aggro must account for RPG-style scaling, timings, and interaction flows.
- The codebase strictly enforces a Manager/Handler separation pattern, keeping business logic independent from Forge events.

## Core Mechanics

### 1. Stealth System (`StealthManager`)
- **Logic:** A dynamic state based on player visibility, distance, and complex sight calculations.
- **Implementation:** Mobs use a `Sight Level` (0-100) to determine if they can see the player. The `StealthManager` intercepts `LivingChangeTargetEvent` and cancels it if the alert level is too low.
- Detection is calculated incrementally via `mobVisualPerception`. It also features a "Patience" attribute that drops to 0 when aggro is fully achieved.
- Includes a "True Vision" mechanic (ignoring stealth) and local sight propagation (where one mob can alert nearby mobs).

### 2. Parry/Block System (`ParryManager`)
- **Logic:** A precision-based defensive maneuver requiring strict timing windows when an incoming attack is detected.
- **Implementation:**
  - **Parry (Perfect Timing):** Consumes NO energy. It completely negates or drastically reduces damage, damages the blocker's weapon, and triggers a Stagger effect on the attacker. It can also deflect incoming projectiles.
  - **Block (Held/Missed Timing):** Absorbs a percentage of the damage but consumes energy dynamically based on the amount of damage absorbed.
  - Features a Hard Cap (`blockHardCap`), which forcibly drops the block state if held for too long.

### 3. Bash System (`BashManager`)
- **Logic:** An active offensive/defensive hybrid action used to break enemy guards, interrupt attacks, and apply crowd control.
- **Implementation:** Activated via `PlayerBashEvent`. When hitting a target, it calculates strength based on the player's Max Health and Absorption, knocking the enemy back.
- It actively breaks guards by forcing `disableShield()` on shield users and calling `ParryManager.cancel()` on parrying targets. It can also apply Slowness and armor-scaled damage based on config.

### 4. Combo System (`ComboManager`)
- **Logic:** A satisfying rhythmic attack system, where each attack from a combo has its own animation, damage multiplier, and speed.
- **Implementation:** Handled by intercepting `InputEvent.MouseButton.Pre`. It relies on a `ClientCombatState` to track consecutive hits.
- It dynamically reads JSON presets to determine the next swing.
- Includes a "Break Free" mechanic: If the player is staggered, clicking during the attack input triggers a break-free action instead of a regular attack.

### 5. Critical Hit System
- **Logic:** A situational damage multiplier system dependent on specific conditions rather than RNG.
- **Implementation:** Split into dedicated logic classes (e.g., `SneakAttackLogic`, `HeadshotLogic`, `RiposteLogic`).
  - **Headshot:** Activated by precise aiming at an entity's head hitbox.
  - **Sneak Attack:** Triggered when attacking an entity that has low/no sight level of the player (integrates heavily with the `StealthManager`).
  - **Riposte:** Activated when attacking a target that currently holds the Stagger effect (usually resulting from a successful parry).
- Each critical hit type spawns its own distinct particle effects (e.g., `CritMagic`, `CritGeneric`) and network packets.

### 6. Target Selector and Dynamic Aggro
- **Logic:** An MMO-style threat system that dictates whom enemies should attack, overriding vanilla random targeting.
- **Implementation:** Enemies maintain an "aggro list" of targets. `TargetSelectorManager` (or helper) adds targets to this list based on interactions (e.g., attacking or reaching 100% sight level).
- Threat is updated constantly. Mobs will prioritize the entity with the highest threat score on their table, completely redefining how vanilla AI reacts in multi-player or multi-mob scenarios.