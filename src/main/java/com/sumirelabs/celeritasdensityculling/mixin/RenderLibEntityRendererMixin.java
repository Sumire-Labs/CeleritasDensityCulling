package com.sumirelabs.celeritasdensityculling.mixin;

import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The render gate of RenderLib (Meldexun's library, required by Meldexun's Entity Culling). RenderLib rewrites
 * {@code RenderGlobal.renderEntities} to draw entities with a loop of its own, which replaces vanilla's and Celeritas's
 * and never asks {@code RenderManager.shouldRender} (see {@link RenderManagerMixin}). This private method is that
 * loop's "draw this?" check, so the same culling happens here. A hidden entity is left out before Entity Culling's
 * occlusion test, as with the other loops. Only applied when RenderLib is installed (see ModMixinConfigPlugin).
 */
@Pseudo
@Mixin(targets = "meldexun.renderlib.renderer.entity.EntityRenderer", remap = false)
public abstract class RenderLibEntityRendererMixin {
    @Inject(method = "shouldRender(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;DDDD)Z",
        at = @At("HEAD"), cancellable = true)
    private void celeritas_density_culling$cull(Entity entity, ICamera camera, double partialTicks, double camX, double camY, double camZ,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (DensityCuller.isHidden(entity)) cir.setReturnValue(false);
    }

    /** Debugging only: counts what is really drawn, as in {@link RenderManagerMixin}. */
    @Inject(method = "shouldRender(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;DDDD)Z",
        at = @At("RETURN"))
    private void celeritas_density_culling$count(Entity entity, ICamera camera, double partialTicks, double camX, double camY, double camZ,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (DensityCuller.counting() && cir.getReturnValueZ()) DensityCuller.countDrawn(entity);
    }
}
