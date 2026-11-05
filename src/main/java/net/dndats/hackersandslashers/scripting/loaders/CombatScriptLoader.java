package net.dndats.hackersandslashers.scripting.loaders;

/**
 * @deprecated Legacy alias for {@link CombatItemLoader}. Use {@link CombatItemLoader#INSTANCE} instead.
 */
@Deprecated
public class CombatScriptLoader extends CombatItemLoader {

    public static final CombatScriptLoader INSTANCE = new CombatScriptLoader();

    public CombatScriptLoader() {
        super();
    }
}
