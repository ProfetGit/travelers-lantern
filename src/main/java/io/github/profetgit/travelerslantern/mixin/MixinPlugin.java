package io.github.profetgit.travelerslantern.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/**
 * Sodium and Embeddium changed the parameters of their light pipelines' calculate between builds (three directions and a
 * boolean, two directions and two booleans, or two directions and a boolean), and a handler that doesn't match fails the
 * mixin with "Invalid descriptor" even with require = 0, which crashes the game. Each mixin has one variant per signature;
 * only the one that matches the installed mod is applied, none if it's something else.
 *
 * <p>The signature is matched by its shape: on Fabric before 26.1 the game's class names in a running jar are not the
 * ones in this source (BlockPos is class_2338), so a descriptor written out here would never match.
 */
public final class MixinPlugin implements IMixinConfigPlugin {
    /** After the quad: o = an object, z = a boolean. */
    private static final String THREE_DIRECTIONS = "oooooz";
    private static final String TWO_DIRECTIONS = "oooozz";
    private static final String OLD = "ooooz";

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        boolean old = name.startsWith("SodiumLegacy") || name.startsWith("Embeddium");
        if (!old && !name.startsWith("SodiumFlat") && !name.startsWith("SodiumSmooth")) return true;
        String wanted = old ? OLD : name.endsWith("MixinB") ? TWO_DIRECTIONS : THREE_DIRECTIONS;
        try {
            ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
            for (MethodNode m : node.methods) {
                if (m.name.equals("calculate") && wanted.equals(shape(m.desc))) return true;
            }
        } catch (Throwable absent) {
        }
        return false;
    }

    /** The shape of a calculate(quad, ...)V descriptor after its quad, or null for any other method. */
    static String shape(String desc) {
        Type[] args = Type.getArgumentTypes(desc);
        if (args.length == 0 || Type.getReturnType(desc).getSort() != Type.VOID || !args[0].getClassName().endsWith(".model.quad.ModelQuadView")) return null;
        StringBuilder shape = new StringBuilder();
        for (int i = 1; i < args.length; i++) shape.append(args[i].getSort() == Type.OBJECT ? 'o' : args[i].getSort() == Type.BOOLEAN ? 'z' : '?');
        return shape.toString();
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
    }
}
