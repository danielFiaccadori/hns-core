package net.dndats.hackersandslashers.impl.combat.events.providers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.events.CombatEventSourceProvider;
import net.dndats.hackersandslashers.impl.combat.events.ResolvedEventSource;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Provides the active weapon {@link CombatItem} and its resolved or redirected {@link FightStyle}
 * as weapon-bound {@link ResolvedEventSource} entries.
 */
public final class WeaponStyleSourceProvider implements CombatEventSourceProvider {

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public boolean isWeaponBound() {
        return true;
    }

    @Override
    public void collectSources(@Nullable Player player, @Nullable ItemStack weapon, List<ResolvedEventSource> out) {
        if (player == null || weapon == null || weapon.isEmpty()) {
            return;
        }
        CombatItem rawWeaponItem = ItemHelper.resolveScriptStats(weapon, player);
        CombatItem weaponItem = SynergyHelper.resolveEffectivePairedStats(weapon, rawWeaponItem);
        if (weaponItem == null) {
            return;
        }

        Set<ScriptableObject> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        String itemKey = BuiltInRegistries.ITEM.getKey(weapon.getItem()).toString();
        visited.add(weaponItem);

        ResourceLocation redirectedId = FightStyleManager.getRedirectedStyle(player);
        ResourceLocation styleId = redirectedId;
        if (styleId == null && weaponItem.fightstyle != null && !weaponItem.fightstyle.isBlank()) {
            styleId = weaponItem.fightstyle.contains(":")
                    ? ResourceLocation.parse(weaponItem.fightstyle)
                    : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, weaponItem.fightstyle);
        }
        FightStyle resolvedStyle = styleId != null ? FightStyleLoader.INSTANCE.getStyle(styleId) : null;

        // Evaluate redirected styles before the base weapon so temporary overrides can intercept input cleanly.
        if (redirectedId != null && resolvedStyle != null && visited.add(resolvedStyle)) {
            out.add(new ResolvedEventSource("fightstyle_" + styleId, resolvedStyle, null, true));
            out.add(new ResolvedEventSource("weapon_" + itemKey, weaponItem, null, true));
        } else {
            out.add(new ResolvedEventSource("weapon_" + itemKey, weaponItem, null, true));
            if (resolvedStyle != null && visited.add(resolvedStyle)) {
                out.add(new ResolvedEventSource("fightstyle_" + styleId, resolvedStyle, null, true));
            }
        }
    }
}
