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