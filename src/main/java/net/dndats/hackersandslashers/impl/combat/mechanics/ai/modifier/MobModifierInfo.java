package net.dndats.hackersandslashers.impl.combat.mechanics.ai.modifier;

import net.dndats.hackersandslashers.scripting.script_classes.IMobModifier;

public record MobModifierInfo(IMobModifier modifier, String asciiIcon, MobModifierType type) {}
