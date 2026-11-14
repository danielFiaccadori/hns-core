package net.dndats.hackersandslashers.common.setup;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

public class ModKeybinds {

    /**
     * This class creates the instances of keybinds
     */

    public static final KeyMapping DEFENSE = new KeyMapping(
            "key.hackersandslashers.defense",
            InputConstants.Type.MOUSE,
            InputConstants.MOUSE_BUTTON_RIGHT,
            "key.categories.hackersandslashers"
    );

    public static final KeyMapping ROLL = new KeyMapping(
            "key.hackersandslashers.roll",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_LALT,
            "key.categories.hackersandslashers"
    );

    public static final KeyMapping ULTIMATE = new KeyMapping(
            "key.hackersandslashers.ultimate",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_R,
            "key.categories.hackersandslashers"
    );

    public static final KeyMapping DASH = new KeyMapping(
            "key.hackersandslashers.dash",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_X,
            "key.categories.hackersandslashers"
    );

    public static final KeyMapping ABILITY_1 = new KeyMapping(
            "key.hackersandslashers.ability_1",
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            "key.categories.hackersandslashers"
    );

    public static final KeyMapping ABILITY_2 = new KeyMapping(
            "key.hackersandslashers.ability_2",
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            "key.categories.hackersandslashers"
    );

    public static final KeyMapping ABILITY_3 = new KeyMapping(
            "key.hackersandslashers.ability_3",
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            "key.categories.hackersandslashers"
    );

    public static final KeyMapping ABILITY_4 = new KeyMapping(
            "key.hackersandslashers.ability_4",
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            "key.categories.hackersandslashers"
    );

}
