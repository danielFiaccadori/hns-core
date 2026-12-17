package net.dndats.hnscript.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.HnsEventBinding;
import net.dndats.hnscript.api.SimpleHnsContext;
import net.dndats.hnscript.api.annotations.HnsEvent;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.components.ScriptComponentRegistry;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.HnsEventDispatcher;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.RecordComponent;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public abstract class ScriptableObject {

    protected ResourceLocation id;
    protected final Map<String, Object> staticVariables = new HashMap<>();
    protected final Map<String, Object> initialLocalVariables = new HashMap<>();
    protected final Map<String, Object> persistentVariables = new HashMap<>();
    protected final Set<String> publicVariables = new HashSet<>();
    protected final Map<String, ScriptEventBlock> eventBlocks = new HashMap<>();
    protected final Map<String, Map<String, JsonObject>> events = new HashMap<>();
    protected transient Map<Class<? extends ScriptComponent>, ScriptComponent> components = new LinkedHashMap<>();

    public ScriptableObject() {
    }

    public ScriptableObject(ResourceLocation id) {
        this.id = id;
    }

    public ResourceLocation getId() {
        return this.id;
    }

    public ResourceLocation id() {
        return this.id;
    }

    public void setId(ResourceLocation id) {
        this.id = id;
    }

    public Map<String, Object> getStaticVariables() {
        return this.staticVariables;
    }

    public Map<String, Object> staticVariables() {
        return this.staticVariables;
    }

    public Map<String, Object> getInitialLocalVariables() {
        return this.initialLocalVariables;
    }

    public Map<String, Object> initialLocalVariables() {
        return this.initialLocalVariables;
    }

    public Map<String, Object> getPersistentVariables() {
        return this.persistentVariables;
    }

    public Map<String, Object> persistentVariables() {
        return this.persistentVariables;
    }

    public Set<String> getPublicVariables() {
        return this.publicVariables;
    }

    public Set<String> publicVariables() {
        return this.publicVariables;
    }

    public Map<String, Object> getDeclaredParameters() {
        return Collections.emptyMap();
    }

    public Map<String, ScriptEventBlock> getEventBlocks() {
        return this.eventBlocks;
    }

    public Map<String, ScriptEventBlock> eventBlocks() {
        return this.eventBlocks;
    }

    public ScriptEventBlock getEventBlock(String eventName) {
        if (eventName == null) {
            return null;
        }
        return this.eventBlocks.get(eventName);
    }

    public boolean hasEventBlocks() {
        return !this.eventBlocks.isEmpty();
    }

    public Map<String, Map<String, JsonObject>> getEvents() {
        return this.events;
    }

    public Map<String, Map<String, JsonObject>> events() {
        return this.events;
    }

    public boolean hasEvents() {
        return !this.events.isEmpty() || !this.eventBlocks.isEmpty();
    }

    public Map<String, JsonObject> getEventActions(String eventName) {
        if (eventName == null) {
            return Collections.emptyMap();
        }
        return this.events.getOrDefault(eventName, Collections.emptyMap());
    }

    public void populateFromParsedScript(ParsedHnsScript script) {
        if (script == null) {
            return;
        }
        if (script.staticVariables() != null) {
            this.staticVariables.putAll(script.staticVariables());
        }
        if (script.initialLocalVariables() != null) {
            this.initialLocalVariables.putAll(script.initialLocalVariables());
        }
        if (script.persistentVariables() != null) {
            this.persistentVariables.putAll(script.persistentVariables());
        }
        if (script.publicVariables() != null) {
            this.publicVariables.addAll(script.publicVariables());
        }
        if (script.eventBlocks() != null) {
            this.eventBlocks.putAll(script.eventBlocks());
        }
    }

    public void parseEventsFromJson(JsonObject json) {
        if (json == null || !json.has("events") || !json.get("events").isJsonObject()) {
            return;
        }
        JsonObject eventsObj = json.getAsJsonObject("events");
        for (String eventName : eventsObj.keySet()) {
            if (eventsObj.get(eventName).isJsonObject()) {
                JsonObject actionsObj = eventsObj.getAsJsonObject(eventName);
                Map<String, JsonObject> actions = new HashMap<>();
                for (String actionName : actionsObj.keySet()) {
                    if (actionsObj.get(actionName).isJsonObject()) {
                        actions.put(actionName, actionsObj.getAsJsonObject(actionName));
                    }
                }
                this.events.put(eventName, actions);
            }
        }
    }

    private Map<Class<? extends ScriptComponent>, ScriptComponent> ensureComponentsMap() {
        if (this.components == null) {
            this.components = new LinkedHashMap<>();
        }
        return this.components;
    }

    public <T extends ScriptComponent> void addComponent(T component) {
        if (component == null) {
            return;
        }
        ensureComponentsMap().put(component.getClass(), component);
        component.applyTo(this);
    }

    @SuppressWarnings("unchecked")
    public <T extends ScriptComponent> T getComponent(Class<T> type) {
        if (type == null || this.components == null) {
            return null;
        }
        return (T) this.components.get(type);
    }

    public boolean hasComponent(Class<? extends ScriptComponent> type) {
        return type != null && this.components != null && this.components.containsKey(type);
    }

    public void removeComponent(Class<? extends ScriptComponent> type) {
        if (type != null && this.components != null) {
            this.components.remove(type);
        }
    }

    public Collection<ScriptComponent> getComponents() {
        return Collections.unmodifiableCollection(ensureComponentsMap().values());
    }

    public void copyComponentsFrom(ScriptableObject other) {
        if (other == null) {
            return;
        }
        for (ScriptComponent component : other.getComponents()) {
            addComponent(component);
        }
    }

    public void populateLooseComponents(JsonObject rootJson) {
        ScriptComponentRegistry.populateLooseComponents(this, rootJson);
    }

    public ScriptEventCapability getEventCapability() {
        HnsObject meta = getClass().getAnnotation(HnsObject.class);
        return meta != null ? meta.capability() : ScriptEventCapability.BIDIRECTIONAL;
    }

    public final void fire(String eventAlias, @Nullable Player player) {
        fire(eventAlias, player, null, null);
    }

    public final void fire(String eventAlias, @Nullable Player player, @Nullable Entity target) {
        fire(eventAlias, player, target, null);
    }

    public final void fire(
            String eventAlias,
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable Map<String, ?> params
    ) {
        fire(eventAlias, new SimpleHnsContext(player, target, player, null, mergeEventParams(params)));
    }

    public final void fire(String eventAlias, @Nullable HnsActionContext context) {
        if (!hasEventBlocks()) {
            return;
        }
        ScriptEventRegistry.ResolvedEventTrigger resolved = ScriptEventRegistry.resolveByAlias(eventAlias);
        if (resolved == null) {
            return;
        }
        HnsActionContext effectiveContext = withMergedPropertyParams(context);
        dispatchTrigger(resolved.domain(), resolved.phase(), effectiveContext);
    }

    public final void fire(String eventAlias, HnsEventBinding binding) {
        if (binding == null) {
            return;
        }
        Map<String, Object> merged = mergeEventParams(binding.toEventParams());
        HnsActionContext ctx = new SimpleHnsContext(
                binding.getEventPlayer(),
                binding.getEventTarget(),
                binding.getEventSubject(),
                binding.getEventWeapon(),
                merged
        );
        fire(eventAlias, ctx);
    }

    public final void fire(Object event) {
        if (event == null || !hasEventBlocks()) {
            return;
        }
        HnsEvent meta = event.getClass().getAnnotation(HnsEvent.class);
        EventDomain domain = null;
        EventPhase phase = EventPhase.INSTANT;

        if (meta != null) {
            domain = ScriptEventRegistry.getDomain(HnsAnnotationManager.resolveEventDomainName(event.getClass(), meta));
            phase = meta.phase();
        }
        if (domain == null && meta != null && meta.aliases().length > 0) {
            ScriptEventRegistry.ResolvedEventTrigger resolved = ScriptEventRegistry.resolveByAlias(meta.aliases()[0]);
            if (resolved != null) {
                domain = resolved.domain();
                phase = resolved.phase();
            }
        }
        if (domain == null) {
            return;
        }

        HnsActionContext ctx = buildContextFromEventObject(event);
        dispatchTrigger(domain, phase, ctx);
    }

    private void dispatchTrigger(EventDomain domain, EventPhase phase, @Nullable HnsActionContext context) {
        Player player = context != null ? context.player() : null;
        Entity target = context != null ? context.target() : null;
        ItemStack weapon = context != null ? context.weapon() : null;
        Level level = player != null ? player.level() : (target != null ? target.level() : null);
        String sourceKey = getClass().getSimpleName() + "_" + (this.id != null ? this.id : "anonymous");

        HnsEventDispatcher.dispatchScriptableObject(
                player,
                target,
                weapon,
                level,
                context,
                sourceKey,
                this,
                domain,
                phase,
                null,
                null
        );
    }

    private HnsActionContext withMergedPropertyParams(@Nullable HnsActionContext context) {
        Map<String, Object> baseParams = context != null ? context.parameters() : Collections.emptyMap();
        Map<String, Object> merged = mergeEventParams(baseParams);
        if (context == null) {
            return new SimpleHnsContext(null, null, null, null, merged);
        }
        return new SimpleHnsContext(context.player(), context.target(), context.subject(), context.weapon(), merged);
    }

    private Map<String, Object> mergeEventParams(@Nullable Map<String, ?> extraParams) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (getClass().isAnnotationPresent(HnsObject.class)) {
            merged.putAll(HnsObjectSchema.of(getClass()).extractPropertyValues(this));
        }
        if (extraParams != null && !extraParams.isEmpty()) {
            merged.putAll(extraParams);
        }
        return merged;
    }

    private HnsActionContext buildContextFromEventObject(Object event) {
        if (event instanceof HnsEventBinding binding) {
            return new SimpleHnsContext(
                    binding.getEventPlayer(),
                    binding.getEventTarget(),
                    binding.getEventSubject(),
                    binding.getEventWeapon(),
                    mergeEventParams(binding.toEventParams())
            );
        }
        Player player = null;
        Entity target = null;
        Entity subject = null;
        ItemStack weapon = null;
        Map<String, Object> extracted = mergeEventParams(null);

        if (event.getClass().isRecord()) {
            for (RecordComponent component : event.getClass().getRecordComponents()) {
                try {
                    Object value = component.getAccessor().invoke(event);
                    String name = component.getName();
                    if ("player".equals(name) && value instanceof Player p) {
                        player = p;
                    } else if ("target".equals(name) && value instanceof Entity e) {
                        target = e;
                    } else if ("subject".equals(name) && value instanceof Entity e) {
                        subject = e;
                    } else if ("weapon".equals(name) && value instanceof ItemStack stack) {
                        weapon = stack;
                    } else if (value != null) {
                        extracted.put(name, value);
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return new SimpleHnsContext(player, target, subject != null ? subject : player, weapon, extracted);
    }
}
