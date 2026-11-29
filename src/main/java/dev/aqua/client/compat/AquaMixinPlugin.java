package dev.aqua.client.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps Aqua's mixins from fighting other mods.
 *
 * <ul>
 *   <li>Skips an Aqua mixin when a mod that does the same job on the same method is installed (for
 *       example Dynamic FPS owns the background frame-rate limiter). The matching Aqua module then
 *       says which mod handles it instead.</li>
 *   <li>Checks, as each mixin is applied, that every Aqua hook really landed. Aqua's mixins are not
 *       "required", so if another mod has rewritten a method Aqua hooks, the game keeps running and
 *       only that one Aqua feature stops working. The hooks that did not land are listed by
 *       {@link #missingHooks()} and reported in Aqua's problem list.</li>
 * </ul>
 *
 * <p>This class is loaded while mixins are being prepared, before Minecraft starts, so it must not
 * touch any Minecraft or Aqua game class.
 */
public final class AquaMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("Aqua");

    /** A mod that already does what one of Aqua's features does, on the very same code. */
    public record Rule(String mixin, String feature, List<String> modIds, String why) {}

    private static final List<Rule> RULES = List.of(
            new Rule("InactivityFpsLimiterMixin", "unfocused_fps", List.of("dynamic_fps"),
                    "Dynamic FPS controls the frame rate while the game is in the background"),
            new Rule("WeightedBlockStateModelMixin", "no_block_rotation", List.of("notexturerotations"),
                    "NoTextureRotations already removes the random block rotation"),
            new Rule("CameraMixin", "freelook", List.of("freelook", "perspective", "perspectivemod"),
                    "another freelook mod is installed and turns the camera on the same code"),
            new Rule("EntityLookMixin", "freelook", List.of("freelook", "perspective", "perspectivemod"),
                    "another freelook mod is installed and turns the camera on the same code"));

    /** Annotations that mark an injector handler in a mixin class. */
    private static final Set<String> INJECTORS = Set.of(
            "Lorg/spongepowered/asm/mixin/injection/Inject;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArg;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;",
            "Lorg/spongepowered/asm/mixin/injection/Redirect;",
            "Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;",
            "Lcom/llamalad7/mixinextras/injector/ModifyExpressionValue;",
            "Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;",
            "Lcom/llamalad7/mixinextras/injector/WrapWithCondition;",
            "Lcom/llamalad7/mixinextras/injector/v2/WrapWithCondition;",
            "Lcom/llamalad7/mixinextras/injector/ModifyReceiver;");

    /** Feature id -> the reason it is handled by another mod. */
    private static final Map<String, String> HANDLED_ELSEWHERE = new ConcurrentHashMap<>();
    /** Skipped mixin -> why. */
    private static final Map<String, String> SKIPPED = new ConcurrentHashMap<>();
    /** "Mixin.handler" for every hook that did not land. */
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();
    /** Mixins that were applied to their target. */
    private static final Set<String> APPLIED = ConcurrentHashMap.newKeySet();
    /**
     * Hooks to check once their class has finished loading. MixinExtras wires its hooks (wraps,
     * expression changes) after this plugin hears about the mixin, so the check has to wait.
     */
    private record Pending(String mixin, String target, ClassNode node, List<String> handlers, long queuedAt) {}

    private static final java.util.concurrent.ConcurrentLinkedQueue<Pending> PENDING = new java.util.concurrent.ConcurrentLinkedQueue<>();

    private String mixinPackage = "";

    @Override
    public void onLoad(String mixinPackage) {
        this.mixinPackage = mixinPackage + ".";
        boolean force = Boolean.getBoolean("aqua.mixins.ignoreOtherMods");
        for (Rule r : RULES) {
            for (String id : r.modIds()) {
                if (!force && FabricLoader.getInstance().isModLoaded(id)) {
                    String name = FabricLoader.getInstance().getModContainer(id)
                            .map(c -> c.getMetadata().getName()).orElse(id);
                    SKIPPED.put(r.mixin(), name + ": " + r.why());
                    HANDLED_ELSEWHERE.put(r.feature(), name);
                    LOG.info("[Aqua] Not applying {} because {} is installed ({}).", r.mixin(), name, r.why());
                    break;
                }
            }
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return !SKIPPED.containsKey(simple(mixinClassName));
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        String mixin = simple(mixinClassName);
        APPLIED.add(mixin);
        try {
            List<String> handlers = new ArrayList<>();
            for (MethodNode handler : mixinInfo.getClassNode(0).methods) {
                if (isInjector(handler)) {
                    handlers.add(handler.name);
                }
            }
            if (!handlers.isEmpty()) {
                PENDING.add(new Pending(mixin, targetClassName, targetClass, handlers, System.nanoTime()));
            }
        } catch (Throwable t) {
            // The check is only a diagnostic; never let it break class loading.
            LOG.debug("[Aqua] Could not read hooks of {}", mixin, t);
        }
    }

    /**
     * Checks the hooks of classes that have finished loading (called every client tick, and before
     * {@link #missingHooks()} answers). Classes are checked a second after their mixins applied, by
     * which time the class has long finished loading.
     */
    public static void checkPending() {
        long now = System.nanoTime();
        List<Pending> young = new ArrayList<>();
        Pending p;
        while ((p = PENDING.poll()) != null) {
            if (now - p.queuedAt() < 1_000_000_000L) {
                young.add(p);
                continue;
            }
            for (String handler : p.handlers()) {
                if (!called(p.node(), handler)) {
                    String hook = p.mixin() + "." + handler;
                    if (MISSING.add(hook)) {
                        LOG.warn("[Aqua] Hook {} did not land in {} (another mod probably changed that code); that Aqua feature is off.",
                                hook, p.target());
                    }
                }
            }
        }
        PENDING.addAll(young);
    }

    private static boolean isInjector(MethodNode m) {
        if (m.visibleAnnotations != null) {
            for (AnnotationNode a : m.visibleAnnotations) {
                if (INJECTORS.contains(a.desc)) {
                    return true;
                }
            }
        }
        if (m.invisibleAnnotations != null) {
            for (AnnotationNode a : m.invisibleAnnotations) {
                if (INJECTORS.contains(a.desc)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Whether the target class calls the merged handler. Mixin renames merged handlers to
     * {@code <kind>$<id>$<original name>}, so the call is found by that suffix.
     */
    private static boolean called(ClassNode target, String handlerName) {
        String suffix = "$" + handlerName;
        for (MethodNode m : target.methods) {
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(target.name)
                        && (call.name.equals(handlerName) || call.name.endsWith(suffix))) {
                    return true;
                }
            }
        }
        return false;
    }

    private String simple(String mixinClassName) {
        return mixinClassName.startsWith(mixinPackage) ? mixinClassName.substring(mixinPackage.length()) : mixinClassName;
    }

    // ------------------------------------------------------------------ read by Aqua and its tests

    /** The name of the mod that handles this Aqua feature instead, or null. */
    public static String handledBy(String featureId) {
        return HANDLED_ELSEWHERE.get(featureId);
    }

    /** Aqua mixins that were skipped because another mod does the same job, with the reason. */
    public static Map<String, String> skipped() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(SKIPPED));
    }

    /** Hooks ("Mixin.handler") that did not land because another mod changed the code they hook. */
    public static List<String> missingHooks() {
        checkPending();
        List<String> l = new ArrayList<>(MISSING);
        Collections.sort(l);
        return l;
    }

    /** Mixins (simple class names) that have been applied so far. */
    public static Set<String> applied() {
        return Collections.unmodifiableSet(APPLIED);
    }
}
