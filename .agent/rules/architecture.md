---
trigger: always_on
---

# Software Architecture & Design Patterns

## The Manager/Handler Pattern
The codebase strictly follows a separation of concerns using the Manager/Handler pattern. The AI must respect this structure when generating or modifying code.

### 1. Managers (Core Logic & State)
- **Role:** Managers centralize the core functionality, mathematical calculations, state management, and mechanic execution (e.g., `ComboManager`, `StealthManager`).
- **Rule:** Managers should contain pure logic. They do NOT subscribe directly to NeoForge events. They are designed to be called by Handlers or other Managers.
- **Goal:** Keep the core business logic independent, easily testable, and clean.

### 2. Handlers (Event Interception & Delegation)
- **Role:** Handlers are strictly responsible for listening to NeoForge events (e.g., `CombatEventHandler`, `PlayerTickHandler`) using `@SubscribeEvent`.
- **Rule:** Handlers must NEVER contain heavy logic, damage calculations, or complex state modifications. 
- **Execution Flow:** A Handler's only job is to intercept a game event, extract the necessary context (player, entity, level, damage source), and delegate the execution to the appropriate method inside a Manager.

### 3. Helpers & Utilities (DRY Principle)
- **Role:** Centralize generic, reusable, and stateless logic (e.g., math calculations, vector manipulations, generic entity state checks, target validation).
- **Rule:** If you (the AI) detect that a function, method, or calculation is generic enough to be used by multiple Managers or systems, you MUST extract it and move it to an appropriate `Helper` or `Util` class.
- **Execution:** Keep Managers clean. Do not bloat them with utility functions. Always suggest moving generic logic to a Helper class.

### 4. Documentation
- **Comments:** Only do comments and other documentations in En-US. If you find any documentation in portuguese or another language, translate it to english.