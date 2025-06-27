package net.dndats.hackersandslashers.datapacks;

@FunctionalInterface
public interface IStealthModifier {

    void apply(MobBehaviorOverride.PerceptionConfig config);

}
