package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.systems.RenderSystem;

public class HnSConfigScreen extends Screen {

    private final Screen parent;
    
    // Config state
    private StealthoMeterStyle stealthoMeterStyle;
    private boolean enableCustomDamageFlash;
    private boolean enableAttackParticles;
    private boolean enableCriticalBurst;
    private boolean enableSpeedlines;
    private boolean debugMobDetection;
    private boolean enableHealthBar;
    private boolean enableDamageNumbers;

    private String flashCriticalHex;
    private String flashFireHex;
    private String flashMagicHex;
    private String flashDefaultHex;
    
    // UI elements
    private EditBox criticalColorBox;
    private EditBox fireColorBox;
    private EditBox magicColorBox;
    private EditBox defaultColorBox;

    private static final ResourceLocation BACKGROUND_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/config_background.png");
    private static final ResourceLocation LOGO_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/logo.png");

    public HnSConfigScreen(Screen parent) {
        super(Component.literal("Hackers & Slashers Configuration"));
        this.parent = parent;
        
        // Load config state
        this.stealthoMeterStyle = ClientConfig.STEALTHO_METER_STYLE.get();
        this.enableCustomDamageFlash = ClientConfig.ENABLE_CUSTOM_DAMAGE_FLASH.get();
        this.enableAttackParticles = ClientConfig.ENABLE_ATTACK_PARTICLES.get();
        this.enableCriticalBurst = ClientConfig.ENABLE_CRITICAL_BURST.get();
        this.enableSpeedlines = ClientConfig.ENABLE_SPEEDLINES.get();
        this.debugMobDetection = ClientConfig.DEBUG_MOB_DETECTION.get();
        this.enableHealthBar = ClientConfig.ENABLE_HEALTH_BAR.get();
        this.enableDamageNumbers = ClientConfig.ENABLE_DAMAGE_NUMBERS.get();
        
        this.flashCriticalHex = Integer.toHexString(ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.get()).toUpperCase();
        this.flashFireHex = Integer.toHexString(ClientConfig.DAMAGE_FLASH_FIRE.get()).toUpperCase();
        this.flashMagicHex = Integer.toHexString(ClientConfig.DAMAGE_FLASH_MAGIC.get()).toUpperCase();
        this.flashDefaultHex = Integer.toHexString(ClientConfig.DAMAGE_FLASH_DEFAULT.get()).toUpperCase();
    }

    @Override
    protected void init() {
        int startY = 75; // Descendo os botões para dar espaço para a logo
        int btnWidth = 150;
        int btnHeight = 20;
        int leftCol = this.width / 2 - 160;
        int rightCol = this.width / 2 + 10;
        int ySpacing = 25;
        
        // Left Column (Toggles & Enums)
        this.addRenderableWidget(new DungeonsButton(leftCol, startY, btnWidth, btnHeight, 
            Component.literal("Damage Flash: " + (enableCustomDamageFlash ? "ON" : "OFF")), btn -> {
            enableCustomDamageFlash = !enableCustomDamageFlash;
            btn.setMessage(Component.literal("Damage Flash: " + (enableCustomDamageFlash ? "ON" : "OFF")));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + ySpacing, btnWidth, btnHeight, 
            Component.literal("Attack Particles: " + (enableAttackParticles ? "ON" : "OFF")), btn -> {
            enableAttackParticles = !enableAttackParticles;
            btn.setMessage(Component.literal("Attack Particles: " + (enableAttackParticles ? "ON" : "OFF")));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + ySpacing * 2, btnWidth, btnHeight, 
            Component.literal("Critical Burst: " + (enableCriticalBurst ? "ON" : "OFF")), btn -> {
            enableCriticalBurst = !enableCriticalBurst;
            btn.setMessage(Component.literal("Critical Burst: " + (enableCriticalBurst ? "ON" : "OFF")));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + ySpacing * 3, btnWidth, btnHeight, 
            Component.literal("Debug Mobs: " + (debugMobDetection ? "ON" : "OFF")), btn -> {
            debugMobDetection = !debugMobDetection;
            btn.setMessage(Component.literal("Debug Mobs: " + (debugMobDetection ? "ON" : "OFF")));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + ySpacing * 4, btnWidth, btnHeight, 
            Component.literal("Stealth UI: " + stealthoMeterStyle.name()), btn -> {
            StealthoMeterStyle[] vals = StealthoMeterStyle.values();
            int next = (stealthoMeterStyle.ordinal() + 1) % vals.length;
            stealthoMeterStyle = vals[next];
            btn.setMessage(Component.literal("Stealth UI: " + stealthoMeterStyle.name()));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + ySpacing * 5, btnWidth, btnHeight, 
            Component.literal("Speed Lines: " + (enableSpeedlines ? "ON" : "OFF")), btn -> {
            enableSpeedlines = !enableSpeedlines;
            btn.setMessage(Component.literal("Speed Lines: " + (enableSpeedlines ? "ON" : "OFF")));
        }));

        this.addRenderableWidget(new DungeonsButton(leftCol, startY + ySpacing * 6, btnWidth, btnHeight, 
            Component.literal("Health Bar: " + (enableHealthBar ? "ON" : "OFF")), btn -> {
            enableHealthBar = !enableHealthBar;
            btn.setMessage(Component.literal("Health Bar: " + (enableHealthBar ? "ON" : "OFF")));
        }));

        this.addRenderableWidget(new DungeonsButton(leftCol, startY + ySpacing * 7, btnWidth, btnHeight, 
            Component.literal("Damage Numbers: " + (enableDamageNumbers ? "ON" : "OFF")), btn -> {
            enableDamageNumbers = !enableDamageNumbers;
            btn.setMessage(Component.literal("Damage Numbers: " + (enableDamageNumbers ? "ON" : "OFF")));
        }));
        
        // Right Column (Colors - Hex Inputs)
        criticalColorBox = new EditBox(this.font, rightCol + 65, startY, 85, btnHeight, Component.empty());
        criticalColorBox.setValue(flashCriticalHex);
        this.addRenderableWidget(criticalColorBox);
        
        fireColorBox = new EditBox(this.font, rightCol + 65, startY + ySpacing, 85, btnHeight, Component.empty());
        fireColorBox.setValue(flashFireHex);
        this.addRenderableWidget(fireColorBox);
        
        magicColorBox = new EditBox(this.font, rightCol + 65, startY + ySpacing * 2, 85, btnHeight, Component.empty());
        magicColorBox.setValue(flashMagicHex);
        this.addRenderableWidget(magicColorBox);
        
        defaultColorBox = new EditBox(this.font, rightCol + 65, startY + ySpacing * 3, 85, btnHeight, Component.empty());
        defaultColorBox.setValue(flashDefaultHex);
        this.addRenderableWidget(defaultColorBox);

        // Save / Cancel Buttons
        this.addRenderableWidget(new ConfigButton(this.width / 2 - 66, this.height - 35, 61, 21, 
            Component.literal("Save"), net.dndats.hackersandslashers.common.setup.ModSounds.UI_CONFIG_BUTTON_SAVE, btn -> saveAndClose()));
            
        this.addRenderableWidget(new ConfigButton(this.width / 2 + 5, this.height - 35, 61, 21, 
            Component.literal("Cancel"), net.dndats.hackersandslashers.common.setup.ModSounds.UI_CONFIG_BUTTON_CANCEL, btn -> this.minecraft.setScreen(this.parent)));
    }

    private void saveAndClose() {
        ClientConfig.STEALTHO_METER_STYLE.set(stealthoMeterStyle);
        ClientConfig.ENABLE_CUSTOM_DAMAGE_FLASH.set(enableCustomDamageFlash);
        ClientConfig.ENABLE_ATTACK_PARTICLES.set(enableAttackParticles);
        ClientConfig.ENABLE_CRITICAL_BURST.set(enableCriticalBurst);
        ClientConfig.ENABLE_SPEEDLINES.set(enableSpeedlines);
        ClientConfig.DEBUG_MOB_DETECTION.set(debugMobDetection);
        ClientConfig.ENABLE_HEALTH_BAR.set(enableHealthBar);
        ClientConfig.ENABLE_DAMAGE_NUMBERS.set(enableDamageNumbers);
        
        try { ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.set(Integer.parseInt(criticalColorBox.getValue(), 16)); } catch (Exception e) {}
        try { ClientConfig.DAMAGE_FLASH_FIRE.set(Integer.parseInt(fireColorBox.getValue(), 16)); } catch (Exception e) {}
        try { ClientConfig.DAMAGE_FLASH_MAGIC.set(Integer.parseInt(magicColorBox.getValue(), 16)); } catch (Exception e) {}
        try { ClientConfig.DAMAGE_FLASH_DEFAULT.set(Integer.parseInt(defaultColorBox.getValue(), 16)); } catch (Exception e) {}
        
        ClientConfig.SPEC.save();
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        
        // Full screen semitransparent background
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.7F);
        graphics.blit(BACKGROUND_TEXTURE, 0, 0, 0, 0, this.width, this.height, this.width, this.height);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        
        super.render(graphics, mouseX, mouseY, partialTick);
        
        int rightCol = this.width / 2 + 10;
        int textY = 75;
        graphics.drawString(this.font, "Crit Hex:", rightCol, textY + 6, 0xFFFFFF);
        graphics.drawString(this.font, "Fire Hex:", rightCol, textY + 31, 0xFFFFFF);
        graphics.drawString(this.font, "Magic Hex:", rightCol, textY + 56, 0xFFFFFF);
        graphics.drawString(this.font, "Dflt Hex:", rightCol, textY + 81, 0xFFFFFF);
    }
}
