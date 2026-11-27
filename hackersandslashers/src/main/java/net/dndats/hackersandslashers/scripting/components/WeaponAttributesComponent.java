package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.List;

/**
 * Component holding specialized combat weapon attributes (critical multiplier, reach, armor penetration, lethality).
 */
@HnsComponent(
        value = "weaponAttributes",
        targets = {CombatItem.class, FightStyle.class},
        scope = PropertyScope.ROOT_ONLY
)
public class WeaponAttributesComponent implements ScriptComponent {

    private CombatItem.WeaponAttributes weaponAttributes;

    public WeaponAttributesComponent() {
        this.weaponAttributes = new CombatItem.WeaponAttributes();
    }

    public WeaponAttributesComponent(CombatItem.WeaponAttributes weaponAttributes) {
        this.weaponAttributes = weaponAttributes != null ? weaponAttributes : new CombatItem.WeaponAttributes();
    }

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        this.weaponAttributes = HnsComponentSchema.of(CombatItem.WeaponAttributes.class).instantiateAndPopulate(json, null);
    }

    @Override
    public String getComponentId() {
        return "weaponAttributes";
    }

    public CombatItem.WeaponAttributes getWeaponAttributes() {
        return this.weaponAttributes;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.weaponAttributes = this.weaponAttributes;
            AttributesComponent attrComp = item.getComponent(AttributesComponent.class);
            if (attrComp == null) {
                attrComp = new AttributesComponent();
                item.addComponent(attrComp);
            }
            addIfSet(item, attrComp, "critical_multiplier", this.weaponAttributes.criticalMultiplier);
            addIfSet(item, attrComp, "attack_reach", this.weaponAttributes.attackRange);
            addIfSet(item, attrComp, "armor_penetration", this.weaponAttributes.armorPenetration);
            addIfSet(item, attrComp, "lethality", this.weaponAttributes.lethality);
        }
    }

    private static void addIfSet(CombatItem item, AttributesComponent attrComp, String path, Float value) {
        if (value == null) {
            return;
        }
        ResourceLocation attrId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, path);
        ItemScriptableObject.ScriptAttributeModifier mod = new ItemScriptableObject.ScriptAttributeModifier(
                attrId, value, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND
        );
        upsertAttribute(attrComp.getModifiers(), mod);
        upsertAttribute(item.attributes, mod);
    }

    private static void upsertAttribute(
            List<ItemScriptableObject.ScriptAttributeModifier> target,
            ItemScriptableObject.ScriptAttributeModifier mod
    ) {
        for (int i = 0; i < target.size(); i++) {
            ItemScriptableObject.ScriptAttributeModifier existing = target.get(i);
            if (existing.attribute.equals(mod.attribute) && existing.slot == mod.slot) {
                target.set(i, mod);
                return;
            }
        }
        target.add(mod);
    }
}
