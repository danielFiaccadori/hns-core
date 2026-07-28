---
trigger: always_on
---

# Tech Stack & Environment

- **Language:** Java 21+
- **Game Version:** Minecraft 1.21.1
- **Modding API:** NeoForge 1.21.1
- **Mappings:** Official Mojang Mappings
- **Animation library:** Player Animation Library (PAL), from ZiggyTheBird (not the one from KosmX)

## Architecture Restrictions
- Strictly maintain the separation between Client-side (animations, rendering, inputs, UI) and Server-side (combat logic, damage calculation, mob AI, state management).
- Never call Client-only code from common or server packages.