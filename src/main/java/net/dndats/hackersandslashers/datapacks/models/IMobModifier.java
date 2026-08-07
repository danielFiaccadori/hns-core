package net.dndats.hackersandslashers.datapacks.models;

@FunctionalInterface
public interface IMobModifier {

    void apply(MobModifiersOverride.PerceptionConfig config);

}
