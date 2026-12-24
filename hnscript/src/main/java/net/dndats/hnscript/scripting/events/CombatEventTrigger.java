package net.dndats.hnscript.scripting.events;

import net.dndats.hnscript.scripting.events.EventPhase;

public record CombatEventTrigger(EventDomain domain, EventPhase phase, int everyCount, float chance) {

    public CombatEventTrigger(EventDomain domain, EventPhase phase) {
        this(domain, phase, 1, 1.0f);
    }

    public CombatEventTrigger(EventDomain domain, EventPhase phase, int everyCount) {
        this(domain, phase, everyCount, 1.0f);
    }

    public boolean matches(EventDomain targetDomain, EventPhase targetPhase) {
        if (targetDomain == null || targetPhase == null) {
            return false;
        }
        return this.domain.getName().equalsIgnoreCase(targetDomain.getName()) && this.phase == targetPhase;
    }

    public String toCanonicalString() {
        String phaseStr = this.phase.name().substring(0, 1).toUpperCase() + this.phase.name().substring(1).toLowerCase();
        StringBuilder sb = new StringBuilder("on");
        if (this.everyCount > 1) {
            sb.append(this.everyCount);
        }
        if (this.chance < 1.0f) {
            sb.append("Random").append(Math.round(this.chance * 100));
        }
        sb.append(this.domain.getName()).append(phaseStr);
        return sb.toString();
    }
}
