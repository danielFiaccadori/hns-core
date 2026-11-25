package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.List;

/**
 * Component holding specialized combat weapon attributes (critical multiplier, reach, armor penetration, lethality).
 */
public class WeaponAttributesComponent implements ScriptComponent {

    private final CombatItem.WeaponAttributes weaponAttributes;

    public WeaponAttributesComponent(CombatItem.WeaponAttributes weaponAttributes) {
        this.weaponAttributes = weaponAttributes != null ? weaponAttributes : new CombatItem.WeaponAttributes();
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

    public static WeaponAttributesComponent fromJson(JsonObject attrJson) {
        CombatItem.WeaponAttributes attrs = new CombatItem.WeaponAttributes();
        if (attrJson.has("criticalMultiplier")) {
            attrs.criticalMultiplier = attrJson.get("criticalMultiplier").getAsFloat();
        }
        if (attrJson.has("attackRange")) {
            attrs.attackRange = attrJson.get("attackRange").getAsFloat();
        }
        if (attrJson.has("armorPenetration")) {
            attrs.armorPenetration = attrJson.get("armorPenetration").getAsFloat();
        }
        if (attrJson.has("lethality")) {
            attrs.lethality = attrJson.get("lethality").getAsFloat();
        }
        if (attrJson.has("bashKnockbackMultiplier")) {
            attrs.bashKnockbackMultiplier = attrJson.get("bashKnockbackMultiplier").getAsFloat();
        }
        return new WeaponAttributesComponent(attrs);
    }
}
