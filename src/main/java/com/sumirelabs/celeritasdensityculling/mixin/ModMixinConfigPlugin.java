package com.sumirelabs.celeritasdensityculling.mixin;

import java.util.List;
import java.util.Set;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Extension point for conditional Mixins; avoid initializing game classes here. */
public class ModMixinConfigPlugin implements IMixinConfigPlugin {

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        // The baseline playtest (-Pplaytest=baseline) times the game as if the mod were not installed.
        if (Boolean.getBoolean("celeritas_density_culling.playtest.nohooks")) return false;
        // RenderLib's entity loop (RenderLibEntityRendererMixin): only when RenderLib is there. It is a coremod, so its
        // classes are on the class path already; only look for the class file, never load it here.
        if (mixinClassName.endsWith(".RenderLibEntityRendererMixin")) return hasClass(targetClassName);
        return true;
    }

    private static boolean hasClass(String name) {
        return ModMixinConfigPlugin.class.getClassLoader().getResource(name.replace('.', '/') + ".class") != null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

}
