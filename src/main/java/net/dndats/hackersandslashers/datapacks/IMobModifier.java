package net.dndats.hackersandslashers.datapacks;

@FunctionalInterface
public interface IMobModifier {

    void apply(MobModifiersOverride.PerceptionConfig config);

}
