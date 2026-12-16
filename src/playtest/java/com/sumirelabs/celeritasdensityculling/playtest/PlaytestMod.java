package com.sumirelabs.celeritasdensityculling.playtest;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The playtest director, as a mod of its own inside the playtest jar (gradle/scripts/playtest.gradle.kts). It does
 * nothing unless the game was started with {@code -Dceleritas_density_culling.playtest=<script>}, which the Gradle
 * run tasks add for {@code -Pplaytest=<script>}. Never part of a release jar.
 */
@Mod(modid = PlaytestMod.MOD_ID, name = "Celeritas Density Culling Playtest", version = "playtest", clientSideOnly = true,
    acceptableRemoteVersions = "*", dependencies = "required-after:celeritas_density_culling")
public final class PlaytestMod {
    public static final String MOD_ID = "celeritas_density_culling_playtest";
    static final String PROPERTY = "celeritas_density_culling.playtest";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        String script = System.getProperty(PROPERTY, "").trim();
        if (!script.isEmpty()) MinecraftForge.EVENT_BUS.register(new Director(script));
    }
}
