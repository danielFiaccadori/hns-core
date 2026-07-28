package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class HnSConfigScreen extends Screen {

    private final Screen parent;
    
    // Config state
    private StealthoMeterStyle stealthoMeterStyle;
    private boolean enableCustomDamageFlash;
    private boolean enableAttackParticles;
    private boolean enableCriticalBurst;
    private boolean debugMobDetection;

    private String flashCriticalHex;
    private String flashFireHex;
    private String flashMagicHex;
    private String flashDefaultHex;
    
    // UI elements
    private EditBox criticalColorBox;
    private EditBox fireColorBox;
    private EditBox magicColorBox;
    private EditBox defaultColorBox;

    public HnSConfigScreen(Screen parent) {
        super(Component.literal("Hackers & Slashers Configuration"));
        this.parent = parent;
        
        // Load config state
        this.stealthoMeterStyle = ClientConfig.STEALTHO_METER_STYLE.get();
        this.enableCustomDamageFlash = ClientConfig.ENABLE_CUSTOM_DAMAGE_FLASH.get();
        this.enableAttackParticles = ClientConfig.ENABLE_ATTACK_PARTICLES.get();
        this.enableCriticalBurst = ClientConfig.ENABLE_CRITICAL_BURST.get();
        this.debugMobDetection = ClientConfig.DEBUG_MOB_DETECTION.get();
        
        this.flashCriticalHex = Integer.toHexString(ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.get()).toUpperCase();
        this.flashFireHex = Integer.toHexString(ClientConfig.DAMAGE_FLASH_FIRE.get()).toUpperCase();
        this.flashMagicHex = Integer.toHexString(ClientConfig.DAMAGE_FLASH_MAGIC.get()).toUpperCase();
        this.flashDefaultHex = Integer.toHexString(ClientConfig.DAMAGE_FLASH_DEFAULT.get()).toUpperCase();
    }

    @Override
    protected void init() {
        int startY = 40;
        int btnWidth = 150;
        int btnHeight = 20;
        int leftCol = this.width / 2 - 160;
        int rightCol = this.width / 2 + 10;
        
        // Left Column (Toggles & Enums)
        this.addRenderableWidget(new DungeonsButton(leftCol, startY, btnWidth, btnHeight, 
            Component.literal("Damage Flash: " + (enableCustomDamageFlash ? "ON" : "OFF")), btn -> {
            enableCustomDamageFlash = !enableCustomDamageFlash;
            btn.setMessage(Component.literal("Damage Flash: " + (enableCustomDamageFlash ? "ON" : "OFF")));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + 25, btnWidth, btnHeight, 
            Component.literal("Attack Particles: " + (enableAttackParticles ? "ON" : "OFF")), btn -> {
            enableAttackParticles = !enableAttackParticles;
            btn.setMessage(Component.literal("Attack Particles: " + (enableAttackParticles ? "ON" : "OFF")));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + 50, btnWidth, btnHeight, 
            Component.literal("Critical Burst: " + (enableCriticalBurst ? "ON" : "OFF")), btn -> {
            enableCriticalBurst = !enableCriticalBurst;
            btn.setMessage(Component.literal("Critical Burst: " + (enableCriticalBurst ? "ON" : "OFF")));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + 75, btnWidth, btnHeight, 
            Component.literal("Debug Mobs: " + (debugMobDetection ? "ON" : "OFF")), btn -> {
            debugMobDetection = !debugMobDetection;
            btn.setMessage(Component.literal("Debug Mobs: " + (debugMobDetection ? "ON" : "OFF")));
        }));
        
        this.addRenderableWidget(new DungeonsButton(leftCol, startY + 100, btnWidth, btnHeight, 
            Component.literal("Stealth UI: " + stealthoMeterStyle.name()), btn -> {
            StealthoMeterStyle[] vals = StealthoMeterStyle.values();
            int next = (stealthoMeterStyle.ordinal() + 1) % vals.length;
            stealthoMeterStyle = vals[next];
            btn.setMessage(Component.literal("Stealth UI: " + stealthoMeterStyle.name()));
        }));
        
        // Right Column (Colors - Hex Inputs)
        criticalColorBox = new EditBox(this.font, rightCol + 65, startY, 85, btnHeight, Component.empty());
        criticalColorBox.setValue(flashCriticalHex);
        this.addRenderableWidget(criticalColorBox);
        
        fireColorBox = new EditBox(this.font, rightCol + 65, startY + 25, 85, btnHeight, Component.empty());
        fireColorBox.setValue(flashFireHex);
        this.addRenderableWidget(fireColorBox);
        
        magicColorBox = new EditBox(this.font, rightCol + 65, startY + 50, 85, btnHeight, Component.empty());
        magicColorBox.setValue(flashMagicHex);
        this.addRenderableWidget(magicColorBox);
        
        defaultColorBox = new EditBox(this.font, rightCol + 65, startY + 75, 85, btnHeight, Component.empty());
        defaultColorBox.setValue(flashDefaultHex);
        this.addRenderableWidget(defaultColorBox);

        // Save / Cancel Buttons
        this.addRenderableWidget(new DungeonsButton(this.width / 2 - 105, this.height - 35, 100, 20, 
            Component.literal("Save"), btn -> saveAndClose()));
            
        this.addRenderableWidget(new DungeonsButton(this.width / 2 + 5, this.height - 35, 100, 20, 
            Component.literal("Cancel"), btn -> this.minecraft.setScreen(this.parent)));
    }

    private void saveAndClose() {
        ClientConfig.STEALTHO_METER_STYLE.set(stealthoMeterStyle);
        ClientConfig.ENABLE_CUSTOM_DAMAGE_FLASH.set(enableCustomDamageFlash);
        ClientConfig.ENABLE_ATTACK_PARTICLES.set(enableAttackParticles);
        ClientConfig.ENABLE_CRITICAL_BURST.set(enableCriticalBurst);
        ClientConfig.DEBUG_MOB_DETECTION.set(debugMobDetection);
        
        try { ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.set(Integer.parseInt(criticalColorBox.getValue(), 16)); } catch (Exception e) {}
        try { ClientConfig.DAMAGE_FLASH_FIRE.set(Integer.parseInt(fireColorBox.getValue(), 16)); } catch (Exception e) {}
        try { ClientConfig.DAMAGE_FLASH_MAGIC.set(Integer.parseInt(magicColorBox.getValue(), 16)); } catch (Exception e) {}
        try { ClientConfig.DAMAGE_FLASH_DEFAULT.set(Integer.parseInt(defaultColorBox.getValue(), 16)); } catch (Exception e) {}
        
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        
        // Dark panel in the center
        int panelWidth = 340;
        int panelHeight = 150;
        int startX = (this.width - panelWidth) / 2;
        int startY = 30;
        
        graphics.fill(startX, startY, startX + panelWidth, startY + panelHeight, 0xAA000000);
        graphics.renderOutline(startX, startY, panelWidth, panelHeight, 0xFF88631B);
        
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFF1B72A);
        
        int rightCol = this.width / 2 + 10;
        int textY = 40;
        graphics.drawString(this.font, "Crit Hex:", rightCol, textY + 6, 0xFFFFFF);
        graphics.drawString(this.font, "Fire Hex:", rightCol, textY + 31, 0xFFFFFF);
        graphics.drawString(this.font, "Magic Hex:", rightCol, textY + 56, 0xFFFFFF);
        graphics.drawString(this.font, "Dflt Hex:", rightCol, textY + 81, 0xFFFFFF);
    }
}
