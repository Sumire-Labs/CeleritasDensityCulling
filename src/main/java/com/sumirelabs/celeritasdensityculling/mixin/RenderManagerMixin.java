package com.sumirelabs.celeritasdensityculling.mixin;

import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The per-entity, per-frame "draw this?" gate the world renderer asks before it draws an entity: 1.12's counterpart of
 * {@code EntityRenderDispatcher.shouldRender}. Both vanilla's {@code RenderGlobal.renderEntities} and the entity render
 * loop Celeritas replaces it with call it first, so a hidden entity costs nothing more: no model, no shadow, no name
 * tag, no hitbox, and Celeritas's own section visibility test is skipped too. It still ticks and can still be hit, so
 * gameplay is unchanged.
 */
@Mixin(RenderManager.class)
public abstract class RenderManagerMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void celeritas_density_culling$cull(Entity entity, ICamera camera, double camX, double camY, double camZ,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (DensityCuller.isHidden(entity)) cir.setReturnValue(false);
    }

    /** Debugging only: counts what is really drawn, after the culling and the game's own frustum and distance checks. */
    @Inject(method = "shouldRender", at = @At("RETURN"))
    private void celeritas_density_culling$count(Entity entity, ICamera camera, double camX, double camY, double camZ,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (DensityCuller.counting() && cir.getReturnValueZ()) DensityCuller.countDrawn(entity);
    }
}
