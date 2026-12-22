package com.sumirelabs.celeritasdensityculling;

import com.sumirelabs.celeritasdensityculling.client.gui.VideoSettingsButton;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The mod entry. The mod only changes what the client draws, so it is client side only: FML doesn't load it on a
 * dedicated server, and a server doesn't need it ({@code acceptableRemoteVersions = "*"}).
 *
 * <p>Celeritas is optional. The culling hooks the vanilla per-entity "draw this?" check, which Celeritas's entity
 * render loop calls too (and RenderLib's, see the mixins); Celeritas only adds the settings page (compat/celeritas),
 * which is never loaded without it. Without Celeritas the vanilla video settings get a button for the same settings
 * (client/gui), and the mod list's Config button opens them in either case.
 */
@Mod(modid = Reference.MOD_ID, name = Reference.MOD_NAME, version = Reference.VERSION, updateJSON = "@{MOD_UPDATE_JSON}",
    clientSideOnly = true, acceptableRemoteVersions = "*",
    guiFactory = "com.sumirelabs.celeritasdensityculling.client.gui.ConfigGuiFactory")
public final class CeleritasDensityCulling {
    public static final String MOD_ID = Reference.MOD_ID;
    public static final String NAME = Reference.MOD_NAME;
    public static final Logger LOG = LogManager.getLogger(NAME);

    public static final String CELERITAS = "celeritas";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LOG.info("{} loaded", NAME);
        DensityCuller.init(event.getModConfigurationDirectory().toPath());
        // a separate class, so that Celeritas's classes are only resolved when it is installed. On Pintonium (a fork
        // with an older settings API) it adds the page through that API; Actinium has no celeritas id at all
        boolean celeritasPage = Loader.isModLoaded(CELERITAS)
            && com.sumirelabs.celeritasdensityculling.compat.celeritas.CeleritasCompat.init();
        if (!celeritasPage) {
            // Celeritas replaces the vanilla video settings, and puts the settings page in its own. Without that page,
            // a button on the vanilla screen (if it's still the one shown; the mod list's Config button always is)
            MinecraftForge.EVENT_BUS.register(new VideoSettingsButton());
        }
        LOG.info("{} client ready", NAME);
    }
}
