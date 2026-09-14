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

    public enum Category {
        VISUALS("👁 VISUALS"),
        STEALTH("🗡 STEALTH"),
        DEBUG("⚙ DEBUG");

        private final String title;
        Category(String title) { this.title = title; }
        public String getTitle() { return title; }
    }

    private Category currentCategory = Category.VISUALS;
    
    private final java.util.List<net.minecraft.client.gui.components.AbstractWidget> visualsWidgets = new java.util.ArrayList<>();
    private final java.util.List<net.minecraft.client.gui.components.AbstractWidget> stealthWidgets = new java.util.ArrayList<>();
    private final java.util.List<net.minecraft.client.gui.components.AbstractWidget> debugWidgets = new java.util.ArrayList<>();
    private final java.util.List<SidebarButton> sidebarButtons = new java.util.ArrayList<>();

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
        visualsWidgets.clear();
        stealthWidgets.clear();
        debugWidgets.clear();
        sidebarButtons.clear();

        int sidebarWidth = 120;
        int sidebarBtnWidth = 120;
        int sidebarBtnHeight = 28;
        int sidebarStartX = 10;
        int sidebarStartY = 60;
        
        // Sidebar Buttons
        int ySpacingSidebar = sidebarBtnHeight + sidebarStartX; // 28 + 10 = 38

        SidebarButton visBtn = new SidebarButton(sidebarStartX, sidebarStartY, sidebarBtnWidth, sidebarBtnHeight, 
            Component.literal(Category.VISUALS.getTitle()), btn -> setCategory(Category.VISUALS));
        this.addRenderableWidget(visBtn);
        sidebarButtons.add(visBtn);
        
        SidebarButton stealthBtn = new SidebarButton(sidebarStartX, sidebarStartY + ySpacingSidebar, sidebarBtnWidth, sidebarBtnHeight, 
            Component.literal(Category.STEALTH.getTitle()), btn -> setCategory(Category.STEALTH));
        this.addRenderableWidget(stealthBtn);
        sidebarButtons.add(stealthBtn);
        
        SidebarButton dbgBtn = new SidebarButton(sidebarStartX, sidebarStartY + (ySpacingSidebar * 2), sidebarBtnWidth, sidebarBtnHeight, 
            Component.literal(Category.DEBUG.getTitle()), btn -> setCategory(Category.DEBUG));
        this.addRenderableWidget(dbgBtn);
        sidebarButtons.add(dbgBtn);

        // Content Area setup
        int rightAreaStart = sidebarWidth + 10;
        int rightAreaWidth = this.width - rightAreaStart;
        int col1 = rightAreaStart + (rightAreaWidth / 4) - 75;
        int col2 = rightAreaStart + (rightAreaWidth * 3 / 4) - 75;
        int contentStartY = 60;
        int ySpacing = 30;

        // --- VISUALS WIDGETS ---
        visualsWidgets.add(this.addRenderableWidget(new DungeonsButton(col1, contentStartY, 150, 20, 
            Component.literal("Damage Flash: " + (enableCustomDamageFlash ? "ON" : "OFF")), btn -> {
            enableCustomDamageFlash = !enableCustomDamageFlash;
            btn.setMessage(Component.literal("Damage Flash: " + (enableCustomDamageFlash ? "ON" : "OFF")));
        })));
        
        visualsWidgets.add(this.addRenderableWidget(new DungeonsButton(col1, contentStartY + ySpacing, 150, 20, 
            Component.literal("Attack Particles: " + (enableAttackParticles ? "ON" : "OFF")), btn -> {
            enableAttackParticles = !enableAttackParticles;
            btn.setMessage(Component.literal("Attack Particles: " + (enableAttackParticles ? "ON" : "OFF")));
        })));
        
        visualsWidgets.add(this.addRenderableWidget(new DungeonsButton(col1, contentStartY + ySpacing * 2, 150, 20, 
            Component.literal("Critical Burst: " + (enableCriticalBurst ? "ON" : "OFF")), btn -> {
            enableCriticalBurst = !enableCriticalBurst;
            btn.setMessage(Component.literal("Critical Burst: " + (enableCriticalBurst ? "ON" : "OFF")));
        })));
        
        visualsWidgets.add(this.addRenderableWidget(new DungeonsButton(col1, contentStartY + ySpacing * 3, 150, 20, 
            Component.literal("Speed Lines: " + (enableSpeedlines ? "ON" : "OFF")), btn -> {
            enableSpeedlines = !enableSpeedlines;
            btn.setMessage(Component.literal("Speed Lines: " + (enableSpeedlines ? "ON" : "OFF")));
        })));

        visualsWidgets.add(this.addRenderableWidget(new DungeonsButton(col1, contentStartY + ySpacing * 4, 150, 20, 
            Component.literal("Health Bar: " + (enableHealthBar ? "ON" : "OFF")), btn -> {
            enableHealthBar = !enableHealthBar;
            btn.setMessage(Component.literal("Health Bar: " + (enableHealthBar ? "ON" : "OFF")));
        })));

        visualsWidgets.add(this.addRenderableWidget(new DungeonsButton(col1, contentStartY + ySpacing * 5, 150, 20, 
            Component.literal("Damage Numbers: " + (enableDamageNumbers ? "ON" : "OFF")), btn -> {
            enableDamageNumbers = !enableDamageNumbers;
            btn.setMessage(Component.literal("Damage Numbers: " + (enableDamageNumbers ? "ON" : "OFF")));
        })));

        // Hex Colors in Col2 for Visuals
        criticalColorBox = new EditBox(this.font, col2 + 65, contentStartY, 85, 20, Component.empty());
        criticalColorBox.setValue(flashCriticalHex);
        visualsWidgets.add(this.addRenderableWidget(criticalColorBox));
        
        fireColorBox = new EditBox(this.font, col2 + 65, contentStartY + ySpacing, 85, 20, Component.empty());
        fireColorBox.setValue(flashFireHex);
        visualsWidgets.add(this.addRenderableWidget(fireColorBox));
        
        magicColorBox = new EditBox(this.font, col2 + 65, contentStartY + ySpacing * 2, 85, 20, Component.empty());
        magicColorBox.setValue(flashMagicHex);
        visualsWidgets.add(this.addRenderableWidget(magicColorBox));
        
        defaultColorBox = new EditBox(this.font, col2 + 65, contentStartY + ySpacing * 3, 85, 20, Component.empty());
        defaultColorBox.setValue(flashDefaultHex);
        visualsWidgets.add(this.addRenderableWidget(defaultColorBox));

        // --- STEALTH WIDGETS ---
        stealthWidgets.add(this.addRenderableWidget(new DungeonsButton(col1, contentStartY, 150, 20, 
            Component.literal("Stealth UI: " + stealthoMeterStyle.name()), btn -> {
            StealthoMeterStyle[] vals = StealthoMeterStyle.values();
            int next = (stealthoMeterStyle.ordinal() + 1) % vals.length;
            stealthoMeterStyle = vals[next];
            btn.setMessage(Component.literal("Stealth UI: " + stealthoMeterStyle.name()));
        })));

        // --- DEBUG WIDGETS ---
        debugWidgets.add(this.addRenderableWidget(new DungeonsButton(col1, contentStartY, 150, 20, 
            Component.literal("Debug Mobs: " + (debugMobDetection ? "ON" : "OFF")), btn -> {
            debugMobDetection = !debugMobDetection;
            btn.setMessage(Component.literal("Debug Mobs: " + (debugMobDetection ? "ON" : "OFF")));
        })));

        // --- BOTTOM RIGHT BUTTONS ---
        int bottomY = this.height - 35;
        this.addRenderableWidget(new ConfigButton(this.width - 150, bottomY, 61, 21, 
            Component.literal("Save"), net.dndats.hackersandslashers.common.setup.ModSounds.UI_CONFIG_BUTTON_SAVE, btn -> saveAndClose()));
            
        this.addRenderableWidget(new ConfigButton(this.width - 80, bottomY, 61, 21, 
            Component.literal("Cancel"), net.dndats.hackersandslashers.common.setup.ModSounds.UI_CONFIG_BUTTON_CANCEL, btn -> this.minecraft.setScreen(this.parent)));

        // Apply initial visibility
        setCategory(currentCategory);
    }

    private void setCategory(Category category) {
        this.currentCategory = category;
        
        // Update Sidebar Selected States
        for (SidebarButton btn : sidebarButtons) {
            btn.setSelected(btn.getMessage().getString().contains(category.getTitle()));
        }

        // Toggle Visibility
        visualsWidgets.forEach(w -> w.visible = (category == Category.VISUALS));
        stealthWidgets.forEach(w -> w.visible = (category == Category.STEALTH));
        debugWidgets.forEach(w -> w.visible = (category == Category.DEBUG));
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
    public void renderBlurredBackground(float partialTick) {
        // Do nothing to disable the blur effect in this screen
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Chamamos os fundos padrões manualmente sem o blur
        if (this.minecraft.level != null) {
            graphics.fillGradient(0, 0, this.width, this.height, -1072689136, -804253680); // Fundo escuro padrão
        } else {
            this.renderBackground(graphics, mouseX, mouseY, partialTick); // Fallback para menu
        }
        
        // Full screen semitransparent background
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.7F);
        graphics.blit(BACKGROUND_TEXTURE, 0, 0, 0, 0, this.width, this.height, this.width, this.height);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        
        // Sidebar opaque background to cover the blur completely
        int sidebarWidth = 140; // 10 (startX) + 120 (btnWidth) + 10 (margin)
        graphics.fill(0, 0, sidebarWidth, this.height, 0xFF121212); // Opaque dark gray
        
        super.render(graphics, mouseX, mouseY, partialTick);
        
        // Render Text Labels for hex inputs only if VISUALS is selected
        if (currentCategory == Category.VISUALS) {
            int rightAreaStart = 190;
            int rightAreaWidth = this.width - rightAreaStart;
            int col2 = rightAreaStart + (rightAreaWidth * 3 / 4) - 75;
            
            int textY = 60;
            int ySpacing = 30;
            graphics.drawString(this.font, "Crit Hex:", col2, textY + 6, 0xFFFFFF);
            graphics.drawString(this.font, "Fire Hex:", col2, textY + 6 + ySpacing, 0xFFFFFF);
            graphics.drawString(this.font, "Magic Hex:", col2, textY + 6 + ySpacing * 2, 0xFFFFFF);
            graphics.drawString(this.font, "Dflt Hex:", col2, textY + 6 + ySpacing * 3, 0xFFFFFF);
        }
    }
}
