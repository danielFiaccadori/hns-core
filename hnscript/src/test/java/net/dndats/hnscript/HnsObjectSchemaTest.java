package net.dndats.hnscript;

import com.google.gson.JsonElement;
import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.SimpleHnsContext;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.components.ScriptComponentRegistry;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.loaders.AnnotatedScriptObjectLoader;
import net.dndats.hnscript.scripting.registry.HnsObjectRegistry;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Unit tests for Step 8.1: {@link HnsObject}, {@link HnsComponent}, {@link HnsProperty},
 * {@link HnsPostLoad}, and {@link HnsObjectSchema} reflection binding.
 */
public class HnsObjectSchemaTest {

    public enum QuestRank {
        COMMON,
        RARE,
        EPIC
    }

    @HnsComponent(value = "rewards", targets = {QuestDefinition.class})
    public static final class QuestRewardsComponent implements ScriptComponent {

        @HnsProperty(value = "xp", defaultInt = 50)
        private int xp;

        @HnsProperty("items")
        private List<String> items = List.of();

        @HnsProperty("multipliers")
        private Map<String, Double> multipliers = Map.of();

        private boolean postLoadCalled;
        private ScriptableObject appliedOwner;

        public QuestRewardsComponent() {
        }

        @HnsPostLoad
        public void validate() {
            this.postLoadCalled = true;
            if (xp < 0) {
                throw new IllegalArgumentException("XP cannot be negative");
            }
        }

        @Override
        public void applyTo(ScriptableObject owner) {
            this.appliedOwner = owner;
        }

        public int getXp() {
            return xp;
        }

        public List<String> getItems() {
            return items;
        }

        public Map<String, Double> getMultipliers() {
            return multipliers;
        }

        public boolean isPostLoadCalled() {
            return postLoadCalled;
        }

        public ScriptableObject getAppliedOwner() {
            return appliedOwner;
        }
    }

    @HnsObject(
            value = "quest",
            capability = ScriptEventCapability.BIDIRECTIONAL,
            syncOrder = 85
    )
    public static final class QuestDefinition extends ScriptableObject {

        @HnsProperty(value = "title", scope = PropertyScope.SETUP_ONLY, required = true)
        private String title;

        @HnsProperty(value = "rank", scope = PropertyScope.SETUP_ONLY)
        private QuestRank rank = QuestRank.COMMON;

        @HnsProperty(value = "minLevel", scope = PropertyScope.SETUP_ONLY, defaultInt = 1)
        private int minLevel;

        @HnsProperty(value = "nextQuest", scope = PropertyScope.SETUP_ONLY, scriptRef = true)
        private ResourceLocation nextQuest;

        @HnsProperty(value = "repeatable", scope = PropertyScope.ROOT_ONLY)
        private boolean repeatable = false;

        @HnsComponent("rewards")
        private QuestRewardsComponent rewards = new QuestRewardsComponent();

        private boolean postLoadExecuted = false;

        public QuestDefinition() {
        }

        @HnsPostLoad
        private void onPostLoad() {
            this.postLoadExecuted = true;
        }

        public String getTitle() {
            return title;
        }

        public QuestRank getRank() {
            return rank;
        }

        public int getMinLevel() {
            return minLevel;
        }

        public ResourceLocation getNextQuest() {
            return nextQuest;
        }

        public boolean isRepeatable() {
            return repeatable;
        }

        public QuestRewardsComponent getRewards() {
            return rewards;
        }

        public boolean isPostLoadExecuted() {
            return postLoadExecuted;
        }
    }

    public static final class QuestActionHolder {
        static final AtomicReference<String> LAST_NOTE = new AtomicReference<>();

        @HnsAction("questLog")
        public static void questLog(@HnsParam("note") String note) {
            LAST_NOTE.set(note);
        }
    }

    @HnsComponent(value = "dialogue", targets = {QuestDefinition.class})
    public static final class QuestDialogueComponent implements ScriptComponent {

        @HnsProperty(value = "npc", required = true)
        private String npc;

        @HnsProperty(value = "greeting", defaultString = "Hello adventurer!")
        private String greeting;

        public String getNpc() {
            return npc;
        }

        public String getGreeting() {
            return greeting;
        }
    }

    @HnsComponent(value = "questVisuals", targets = {QuestDefinition.class}, rootLevel = true)
    public static final class QuestVisualsComponent implements ScriptComponent {

        @HnsProperty("tintColor")
        private int tintColor = 0xFFFFFFFF;

        @HnsProperty("scaleOverride")
        private List<Float> scaleOverride = List.of();

        public int getTintColor() {
            return tintColor;
        }

        public List<Float> getScaleOverride() {
            return scaleOverride;
        }
    }

    @HnsComponent(value = "tags", targets = {QuestDefinition.class})
    public static final class QuestTagsComponent implements ScriptComponent {

        private List<String> tags = List.of();

        @HnsPostLoad
        public void parseRaw(JsonElement raw) {
            if (raw != null && raw.isJsonArray()) {
                List<String> list = new java.util.ArrayList<>();
                raw.getAsJsonArray().forEach(el -> list.add(el.getAsString()));
                this.tags = List.copyOf(list);
            } else if (raw != null && raw.isJsonPrimitive()) {
                this.tags = List.of(raw.getAsString());
            }
        }

        public List<String> getTags() {
            return tags;
        }
    }

    @Test
    @DisplayName("HnsObjectSchema resolves metadata, binds properties/components, attaches ScriptComponent, and compiles events")
    public void testQuestDefinitionBindingAndEvents() {
        QuestActionHolder.LAST_NOTE.set(null);
        HnsAnnotationManager.registerAnnotatedClass(QuestActionHolder.class);

        HnsObjectSchema<QuestDefinition> schema = HnsObjectSchema.of(QuestDefinition.class);
        Assertions.assertEquals("quest", schema.getCanonicalRootType());
        Assertions.assertEquals("scripts/quests", schema.getDirectory());
        Assertions.assertEquals(85, schema.getSyncOrder());
        Assertions.assertEquals(ScriptEventCapability.BIDIRECTIONAL, schema.getCapability());

        String hns = """
                quest {
                    setup {
                        id = "my_rpg_mod:slay_goblins"
                        title = "Goblin Menace"
                        rank = "epic"
                        minLevel = 5
                        nextQuest = "goblin_king"
                    }
                    repeatable = true
                    rewards {
                        xp = 250
                        items = ["minecraft:emerald", "minecraft:diamond"]
                        multipliers {
                            gold = 1.5
                            reputation = 2.0
                        }
                    }
                    events {
                        onQuestComplete {
                            questLog {
                                note = "Completed Goblin Menace!"
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(hns, "slay_goblins.hns");
        Assertions.assertNotNull(parsed);

        ResourceLocation fileId = ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "quests/slay_goblins");
        QuestDefinition quest = schema.fromParsedScript(parsed, fileId);

        Assertions.assertEquals(ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "slay_goblins"), quest.getId());
        Assertions.assertEquals("Goblin Menace", quest.getTitle());
        Assertions.assertEquals(QuestRank.EPIC, quest.getRank());
        Assertions.assertEquals(5, quest.getMinLevel());
        Assertions.assertEquals(ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "goblin_king"), quest.getNextQuest());
        Assertions.assertTrue(quest.isRepeatable());
        Assertions.assertTrue(quest.isPostLoadExecuted());
        Assertions.assertEquals(ScriptEventCapability.BIDIRECTIONAL, quest.getEventCapability());

        QuestRewardsComponent rewards = quest.getRewards();
        Assertions.assertNotNull(rewards);
        Assertions.assertEquals(250, rewards.getXp());
        Assertions.assertEquals(List.of("minecraft:emerald", "minecraft:diamond"), rewards.getItems());
        Assertions.assertEquals(1.5, rewards.getMultipliers().get("gold"), 0.001);
        Assertions.assertEquals(2.0, rewards.getMultipliers().get("reputation"), 0.001);
        Assertions.assertTrue(rewards.isPostLoadCalled());
        Assertions.assertSame(quest, rewards.getAppliedOwner());
        Assertions.assertSame(rewards, quest.getComponent(QuestRewardsComponent.class));

        Assertions.assertEquals("rewards", rewards.getComponentId());
        ScriptEventBlock onComplete = quest.getEventBlocks().get("onQuestComplete");
        Assertions.assertNotNull(onComplete);
        HnsActionContext ctx = new SimpleHnsContext(null, null, null, null, Map.of());
        ScriptExecutionContext execCtx = new ScriptExecutionContext(
                null, null, null, null, ctx, null, Map.of(), quest.getStaticVariables(), quest.getPersistentVariables().keySet()
        );
        onComplete.execute(execCtx);
        Assertions.assertEquals("Completed Goblin Menace!", QuestActionHolder.LAST_NOTE.get());
    }

    @Test
    @DisplayName("HnsObjectSchema preserves Java field initializers and enforces required properties")
    public void testDefaultsAndRequiredValidation() {
        HnsObjectSchema<QuestDefinition> schema = HnsObjectSchema.of(QuestDefinition.class);

        String minimalHns = """
                quest {
                    setup {
                        id = "my_rpg_mod:starter_quest"
                        title = "First Steps"
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(minimalHns, "starter_quest.hns");
        ResourceLocation fileId = ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "starter_quest");
        QuestDefinition quest = schema.fromParsedScript(parsed, fileId);

        Assertions.assertEquals("First Steps", quest.getTitle());
        Assertions.assertEquals(QuestRank.COMMON, quest.getRank(), "Field initializer should be preserved");
        Assertions.assertEquals(1, quest.getMinLevel(), "Annotation defaultInt should be applied");
        Assertions.assertFalse(quest.isRepeatable());
        Assertions.assertNotNull(quest.getRewards());
        Assertions.assertSame(quest.getRewards(), quest.getComponent(QuestRewardsComponent.class));

        String missingTitleHns = """
                quest {
                    setup {
                        id = "my_rpg_mod:invalid_quest"
                    }
                }
                """;
        ParsedHnsScript invalidParsed = HnsExtensionInterpreter.interpretScript(missingTitleHns, "invalid_quest.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                schema.fromParsedScript(invalidParsed, fileId)
        );
    }

    @Test
    @DisplayName("HnsObjectRegistry, AnnotatedScriptObjectLoader, loose ScriptComponentRegistry, and GZIP sync work end-to-end")
    public void testRegistryLoaderLooseComponentsAndMultiplayerSync() {
        HnsAnnotationManager.registerAnnotatedClass(QuestDialogueComponent.class, QuestDefinition.class);
        Assertions.assertTrue(ScriptComponentRegistry.isComponentClassRegistered(QuestDialogueComponent.class));

        AnnotatedScriptObjectLoader<QuestDefinition> loader = HnsObjectRegistry.getLoader(QuestDefinition.class);
        Assertions.assertNotNull(loader);
        Assertions.assertSame(loader, HnsObjectRegistry.register(QuestDefinition.class));
        Assertions.assertSame(loader, HnsObjectRegistry.getLoaderByRootType("quest"));
        Assertions.assertNull(HnsObjectRegistry.getLoaderByRootType("quests"));

        loader.clear();
        try {
            String hnsSource = """
                    quest {
                        setup {
                            id = "my_rpg_mod:defend_village"
                            title = "Defend the Village"
                            rank = "rare"
                            minLevel = 10
                        }
                        rewards {
                            xp = 500
                        }
                        dialogue {
                            npc = "Elder Brom"
                            greeting = "Please save our village!"
                        }
                    }
                    """;

            ResourceLocation fileId = ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "defend_village");
            QuestDefinition loaded = loader.registerFromHnsSource(hnsSource, fileId);
            Assertions.assertNotNull(loaded);

            ResourceLocation canonicalId = ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "defend_village");
            Assertions.assertSame(loaded, HnsObjectRegistry.get(QuestDefinition.class, canonicalId));
            Assertions.assertEquals(1, HnsObjectRegistry.getAll(QuestDefinition.class).size());

            QuestDialogueComponent dialogue = loaded.getComponent(QuestDialogueComponent.class);
            Assertions.assertNotNull(dialogue, "Loose @HnsComponent registered in ScriptComponentRegistry should auto-attach");
            Assertions.assertEquals("Elder Brom", dialogue.getNpc());
            Assertions.assertEquals("Please save our village!", dialogue.getGreeting());
            Assertions.assertEquals("dialogue", dialogue.getComponentId());

            // Simulate server -> client GZIP sync bundle capture and application
            byte[] compressed = ScriptSyncHelper.compressBundle(ScriptSyncHelper.captureServerBundle());
            loader.replaceAll(Map.of());
            Assertions.assertNull(HnsObjectRegistry.get(QuestDefinition.class, canonicalId));

            ScriptSyncHelper.SyncBundle clientBundle = ScriptSyncHelper.decompressBundle(compressed);
            ScriptSyncHelper.applySyncedBundle(clientBundle);

            QuestDefinition synced = HnsObjectRegistry.get(QuestDefinition.class, canonicalId);
            Assertions.assertNotNull(synced);
            Assertions.assertEquals("Defend the Village", synced.getTitle());
            Assertions.assertEquals(QuestRank.RARE, synced.getRank());
            Assertions.assertEquals(10, synced.getMinLevel());
            Assertions.assertEquals(500, synced.getRewards().getXp());
            Assertions.assertNotNull(synced.getComponent(QuestDialogueComponent.class));
            Assertions.assertEquals("Elder Brom", synced.getComponent(QuestDialogueComponent.class).getNpc());
        } finally {
            loader.clear();
        }
    }

    @Test
    @DisplayName("Step 1 reflection supports hex colors, scalar-to-List coercion, rootLevel components, and raw JsonElement @HnsPostLoad")
    public void testStep1BinderAndComponentEnhancements() {
        HnsAnnotationManager.registerAnnotatedClass(QuestVisualsComponent.class, QuestTagsComponent.class);

        HnsObjectSchema<QuestDefinition> schema = HnsObjectSchema.of(QuestDefinition.class);
        String hns = """
                quest {
                    setup {
                        id = "my_rpg_mod:colored_quest"
                        title = "Color & Tags"
                    }
                    tintColor = "#FF8800"
                    scaleOverride = 1.75
                    tags = ["boss", "timed"]
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(hns, "colored_quest.hns");
        QuestDefinition quest = schema.fromParsedScript(parsed, ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "colored_quest"));
        Assertions.assertNotNull(quest);

        QuestVisualsComponent visuals = quest.getComponent(QuestVisualsComponent.class);
        Assertions.assertNotNull(visuals, "rootLevel component should instantiate when flat keys are present");
        Assertions.assertEquals(0xFFFF8800, visuals.getTintColor());
        Assertions.assertEquals(1, visuals.getScaleOverride().size());
        Assertions.assertEquals(1.75f, visuals.getScaleOverride().get(0), 0.001f);

        QuestTagsComponent tagsComp = quest.getComponent(QuestTagsComponent.class);
        Assertions.assertNotNull(tagsComp, "Array-backed component should parse via @HnsPostLoad(JsonElement)");
        Assertions.assertEquals(List.of("boss", "timed"), tagsComp.getTags());

        String minimalHns = """
                quest {
                    setup {
                        id = "my_rpg_mod:plain_quest"
                        title = "No Extras"
                    }
                }
                """;
        QuestDefinition plain = schema.fromParsedScript(
                HnsExtensionInterpreter.interpretScript(minimalHns, "plain_quest.hns"),
                ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "plain_quest")
        );
        Assertions.assertNull(plain.getComponent(QuestVisualsComponent.class),
                "rootLevel component must NOT attach when none of its properties are declared");
        Assertions.assertNull(plain.getComponent(QuestTagsComponent.class));
    }

    @Test
    @DisplayName("Strict schema rejects unknown keys, mis-scoped properties, root IDs, and removed aliases")
    public void testStrictSchemaRejectsInvalidKeysScopesAndAliases() {
        HnsObjectSchema<QuestDefinition> schema = HnsObjectSchema.of(QuestDefinition.class);
        ResourceLocation fileId = ResourceLocation.fromNamespaceAndPath("my_rpg_mod", "strict_quest");

        // 1. Removed root alias rejected
        String aliasScript = "quests { setup { id = \"my_rpg_mod:a\" title = \"X\" } }";
        Assertions.assertNull(HnsExtensionInterpreter.interpretScript(aliasScript, "alias.hns"));
        Assertions.assertThrows(HnsParseException.class, () -> HnsExtensionParser.parseScript(aliasScript, "alias.hns"));

        // 2. Unknown setup key rejected
        ParsedHnsScript unknownSetup = HnsExtensionInterpreter.interpretScript("""
                quest {
                    setup {
                        id = "my_rpg_mod:a"
                        title = "X"
                        unknownKey = 42
                    }
                }
                """, "unknown_setup.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> schema.fromParsedScript(unknownSetup, fileId));

        // 3. Unknown root key rejected
        ParsedHnsScript unknownRoot = HnsExtensionInterpreter.interpretScript("""
                quest {
                    setup {
                        id = "my_rpg_mod:a"
                        title = "X"
                    }
                    strayFlag = true
                }
                """, "unknown_root.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> schema.fromParsedScript(unknownRoot, fileId));

        // 4. SETUP_ONLY key placed at root rejected
        ParsedHnsScript wrongRootScope = HnsExtensionInterpreter.interpretScript("""
                quest {
                    setup {
                        id = "my_rpg_mod:a"
                        title = "X"
                    }
                    minLevel = 5
                }
                """, "wrong_root_scope.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> schema.fromParsedScript(wrongRootScope, fileId));

        // 5. ROOT_ONLY key placed in setup rejected
        ParsedHnsScript wrongSetupScope = HnsExtensionInterpreter.interpretScript("""
                quest {
                    setup {
                        id = "my_rpg_mod:a"
                        title = "X"
                        repeatable = true
                    }
                }
                """, "wrong_setup_scope.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> schema.fromParsedScript(wrongSetupScope, fileId));

        // 6. Unknown key inside structured component block rejected
        ParsedHnsScript unknownComponentKey = HnsExtensionInterpreter.interpretScript("""
                quest {
                    setup {
                        id = "my_rpg_mod:a"
                        title = "X"
                    }
                    rewards {
                        xp = 10
                        bogusReward = 99
                    }
                }
                """, "unknown_component_key.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> schema.fromParsedScript(unknownComponentKey, fileId));

        // 7. Root-level id outside setup rejected
        ParsedHnsScript rootId = HnsExtensionInterpreter.interpretScript("""
                quest {
                    setup {
                        title = "X"
                    }
                    id = "my_rpg_mod:a"
                }
                """, "root_id.hns");
        Assertions.assertThrows(IllegalArgumentException.class, () -> schema.fromParsedScript(rootId, fileId));
    }
}
