package net.dndats.hackersandslashers.scripting.script_classes;

@FunctionalInterface
public interface IMobModifier {

    void apply(MobModifiersOverride.PerceptionConfig config);

}
