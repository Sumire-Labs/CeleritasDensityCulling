package com.sumirelabs.celeritasdensityculling.mixin;

import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client tick and frame hooks without any loader API: the culling update (every few ticks) and the end of each
 * frame. In 1.12 {@code runTick} is the game tick (20 per second) and {@code runGameLoop} one frame.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void celeritas_density_culling$tick(CallbackInfo ci) {
        DensityCuller.tick((Minecraft) (Object) this);
    }

    @Inject(method = "runGameLoop", at = @At("TAIL"))
    private void celeritas_density_culling$frame(CallbackInfo ci) {
        DensityCuller.endFrame();
    }
}
