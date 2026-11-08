# Player Animation Guide (HnS Core)

Comprehensive technical reference and authoring guide for player animations in **Hackers and Slashers (HnS)**.

---

## 1. Tool Workflow: Blender vs. Blockbench

The mod relies on two distinct animation formats and workflows, tailored to the mechanical requirements of each animation category:

| Animation Type | Primary Tool | Target Format | Why This Tool? |
| :--- | :--- | :--- | :--- |
| **Attacks & Slams** (`hnsattack_...`) | **Blender** | Emote (`.json`) | Requires complex multi-axis spline interpolation, dynamic weapon arc trajectories, weapon trails, and multi-axis root motion (`torso`/`root` translation and yaw). |
| **Stances / Idles** (`_idle`, `_idle_fp`) | **Blockbench** | GeckoLib / PAL 1.8.0 (`.json`) | Stances and idle states require straightforward looping rules (`hold_on_last_frame`, `loop`), first-person view offset calibration, and clean bone rotation channels. |
| **Defense & Parries** (`_parry`, `_block`) | **Blockbench** | GeckoLib / PAL 1.8.0 (`.json`) | Short, reactive animations that align tightly with the camera crosshair and require precise aim modifiers. |
| **Utility & Movement** (`_walk`, `_sprint`, `_dash`, `_vault`) | **Blockbench** | GeckoLib / PAL 1.8.0 (`.json`) | Directional movements that layer over procedural leg modifiers and player physics. |

---

## 2. Player Rig & Bone Reference

Every player model animation must operate strictly on the supported bone identifiers recognized by the Player Animation Library (PAL):

| Bone Identifier | Anatomical Part | Notes & Engine Behavior |
| :--- | :--- | :--- |
| `body` | Lower Spine / Hips | Carries vertical displacement, crouch posture adjustments, and primary root tilt. |
| `torso` | Chest / Upper Spine | Modulated dynamically by the aim-pitch system during vertical crosshair aiming. |
| `head` | Head / Neck | Compensated automatically by `AdjustmentModifier` to maintain eye-line alignment. |
| `right_arm` | Right Arm | Primary weapon-bearing limb for main-hand weapons. |
| `left_arm` | Left Arm | Offhand limb; animated in two-handed, dual-wield, and shield postures. |
| `right_leg` | Right Leg | Handled by procedural leg modifiers during walking, dashing, and horse-riding. |
| `left_leg` | Left Leg | Handled by procedural leg modifiers during walking, dashing, and horse-riding. |
| `right_item` | Main-hand Held Item | Pivot bone for weapon rotation independent of arm bones. |
| `left_item` | Off-hand Held Item | Pivot bone for offhand weapon or shield rotation. |
| `cape` | Cape | Animated dynamically for cloaks and capes. |
| `elytra` | Elytra Wings | Animated during flight or specialized gliding stances. |

> [!NOTE]
> During attack animations, upper-body bones (`body`, `torso`, `right_arm`, `left_arm`, `head`) are dynamically pitched by the internal spine-bending modifier to naturally track the player's crosshair.

---

## 3. Layer Stack & Priority Hierarchy

The animation engine evaluates layers from **lowest priority to highest priority**. Layers with higher priority override bones animated by lower layers:

```
[PARKOUR_LAYER]         Priority 2100  (Dashes, Vaults, Rolls)
       ↑
[ACTION_LAYER]          Priority 2000  (Shield Bashes, Power Charges, Ground Slams)
       ↑
[DEFENSE_LAYER]         Priority 1750  (Parries, Guards, Blocks)
       ↑
[ATTACK_LAYER]          Priority 1500  (Weapon Combos, Light & Heavy Attacks)
       ↑
[POSE_ACTION_LAYER]     Priority 1250  (Ultimate Stance Activation / Deactivation)
       ↑
[FIRST_PERSON_POSE]     Priority 1050  (Active First-Person Weapon Stance)
       ↑
[POSE_LAYER]            Priority 1000  (Active Third-Person Weapon Stance & Locomotion)
```

* When an attack is played, `ATTACK_LAYER` (1500) overrides the arms, torso, and item bones.
* In **Third Person**, the underlying `POSE_LAYER` (1000) continues running beneath it.
* In **First Person**, `FIRST_PERSON_POSE_LAYER` (1050) runs beneath it, displaying the arms in camera view.

---

## 4. First-Person vs. Third-Person Stances (`_fp`)

To ensure first-person combat feels responsive and visually unobstructed, stances are split into two files or animation clips:

1. **Third-Person Clip (`third_person`):**
   * Example: `"hackersandslashers:hns_katana_idle"`
   * The character's weapon rests naturally near the waist, back, or shoulder so it looks grounded to other players in multiplayer.
2. **First-Person Clip (`first_person`):**
   * Example: `"hackersandslashers:hns_katana_idle_fp"`
   * The arms and weapon are positioned within the camera viewport (FPS view), angled slightly outward to ensure crosshair visibility.
   * Runs inside `HnSPlayerFirstPersonPoseController` with `FirstPersonMode.THIRD_PERSON_MODEL`.
   * Automatically synchronizes with inertial camera sway, head pitch, and FOV scaling.

---

## 5. Timeline Instructions Reference

Animations can define timeline instructions inside the `"timeline"` block of the JSON. Timestamps are formatted as decimal strings representing **seconds** from the start of the animation (e.g. `"0.2"`, `"0.7"`, `"2.0"`).

### 5.1 Combat & Attack Instructions (Blender)

Used inside attack animations (`hnsattack_...`):

| Instruction Tag | Recommended Timing | Engine Action |
| :--- | :--- | :--- |
| `attack_window_start` | Frame of active swing impact start | Activates the weapon's physical hitbox, begins raycast sweep detection, emits the weapon trail particle, and plays the swing sound. |
| `attack_window_end` | Frame where the active hitbox closes | Deactivates the weapon hitbox, consumes temporary attack charge, unlocks combo buffering, and signals that the attack has reached recovery. |
| `item_dettach` | Frame of weapon toss or spin | Visually unparents the weapon from the hand bone, allowing custom world or torso tracking. |
| `item_attach` | Frame of weapon catch | Re-attaches the weapon to the player's hand bone. |
| `<namespace>:<sound_id>` | Any keyframe | Plays the specified sound event directly at that timestamp (e.g. `"hackersandslashers:katana_unsheathe"`). |

```json
"timeline": {
    "0.2": "attack_window_start",
    "0.5": "attack_window_end",
    "0.3": "hackersandslashers:blade_swing_whoosh"
}
```

---

### 5.2 Stance & Sheathe Lifecycle Instructions (Blockbench / GeckoLib)

Used inside stance and idle animations (`_idle`, `_idle_fp`) to control weapon draw, combat guard hold, and automatic sheathing:

| Instruction Tag | Purpose | Engine Behavior |
| :--- | :--- | :--- |
| `unsheathe_start` | Start of the draw motion | When the player equips or swaps to the weapon, playback begins at this timestamp (typically `0.0s`), playing the full draw movement from the scabbard/hip. |
| `unsheathe_end` | End of the draw motion / Start of combat guard | When returning from an attack combo, playback begins directly at this timestamp, seamlessly placing the character into combat guard without replaying the draw motion. |
| `sheathe_start` | Start of the sheathe motion | Defines the timestamp where the character begins putting the weapon back into the scabbard/holster after standing idle. |
| `sheathe_end` | End of the sheathe motion / Lock | Marks where the weapon is fully seated in the scabbard. From this point forward, the animation holds on the last frame (`hold_on_last_frame`). |

```json
"timeline": {
    "0.0": "unsheathe_start",
    "0.7": "unsheathe_end",
    "2.0": "sheathe_start",
    "3.2": "sheathe_end"
}
```

#### Hybrid Fallback Behavior
* **If `unsheathe_end` is defined:** After an attack, the stance immediately starts from `unsheathe_end` (e.g., `0.7s`) with a smooth 5-tick cubic fade, avoiding any dip to the waist or pop.
* **If `unsheathe_end` is NOT defined:** The stance falls back to restarting from `0.0s` with a smooth 5-tick cubic fade. Existing weapons without timeline tags remain 100% functional.

---

### 5.3 Jump Cycle Instructions (Blockbench / GeckoLib)

Used inside jump stance animations (`onJump`) to create seamless 3-part jump arcs in a single timeline:

| Instruction Tag | Purpose | Engine Behavior |
| :--- | :--- | :--- |
| `jump_start` | Takeoff / Crouch Anticipation | Plays when the player jumps from the ground (`0.0s`), executing the compression and launch impulse. |
| `jump_vertex` | Jump Apex / Air Pose | Marks the peak of the jump. Playback **freezes** at this timestamp while airborne, allowing procedural arm lift and weapon inertia to dynamically blend over the silhouette. |
| `jump_end` | Landing Recovery / Squash | Triggered on ground contact (`onGround`). Playback unfreezes and executes landing compression and recovery back to neutral. |

```json
"timeline": {
    "0.0": "jump_start",
    "0.25": "jump_vertex",
    "0.50": "jump_end"
}
```

---

## 6. Complete Authoring Examples

### 6.1 Blockbench GeckoLib Stance (`hns_katana_pose.json`)

```json
{
    "format_version": "1.8.0",
    "animations": {
        "hns_katana_idle_fp": {
            "loop": "hold_on_last_frame",
            "animation_length": 5.3,
            "timeline": {
                "0.0": "unsheathe_start",
                "0.7": "unsheathe_end",
                "2.0": "sheathe_start",
                "3.2": "sheathe_end"
            },
            "bones": {
                "right_arm": {
                    "rotation": {
                        "0.0": { "vector": [18.57, -7.92, 18.51] },
                        "0.5": { "vector": [-92.05, -7.92, 18.51], "easing": "easeInOutCubic" },
                        "0.7": { "vector": [-71.42, 2.07, -3.98], "easing": "easeOutBack" },
                        "2.0": { "vector": [-71.42, 2.07, -3.98], "easing": "easeOutBack" },
                        "3.2": { "vector": [-157.55, -8.24, 133.62], "easing": "easeInOutBack" }
                    }
                }
            }
        }
    }
}
```

### 6.2 Blender Attack Emote (`hnsattack_example.json`)

```json
{
    "name": "hnsattack_example",
    "author": "DnDats",
    "description": "Example attack animation",
    "emote": {
        "isLoop": "false",
        "returnTick": 2,
        "beginTick": 0,
        "endTick": 22,
        "stopTick": 30,
        "degrees": false,
        "timeline": {
            "0.2": "attack_window_start",
            "0.6": "attack_window_end"
        },
        "moves": [
            {
                "tick": 4,
                "easing": "EASEINOUTQUAD",
                "rightArm": { "pitch": -0.85, "yaw": 0.35, "roll": 0.12 }
            },
            {
                "tick": 12,
                "easing": "EASEINOUTQUAD",
                "rightArm": { "pitch": 1.25, "yaw": -0.45, "roll": -0.30 }
            }
        ]
    }
}
```

---

## 7. Animation Checklist for Creators

- [ ] **Attack animations** created in Blender with proper `beginTick`, `endTick`, and `stopTick`.
- [ ] `attack_window_start` and `attack_window_end` declared in the attack timeline.
- [ ] **Stance/Idle animations** created in Blockbench with `hold_on_last_frame`.
- [ ] First-person version created with `_fp` suffix and hands positioned in front of camera.
- [ ] For weapons with unsheathe/sheathe transitions, include `unsheathe_start`, `unsheathe_end`, `sheathe_start`, and `sheathe_end` in the `"timeline"` block.
- [ ] All bone names match the canonical PAL bone list (`right_arm`, `left_arm`, `torso`, `body`, `head`, `right_item`, `left_item`).

