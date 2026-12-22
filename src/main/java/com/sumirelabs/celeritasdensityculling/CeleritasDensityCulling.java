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
    public static final String ACTINIUM = "actinium";
    /** Compiled against Actinium in its own source set (src/actinium), so it's only reached by name. */
    private static final String ACTINIUM_COMPAT = "com.sumirelabs.celeritasdensityculling.compat.actinium.ActiniumCompat";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LOG.info("{} loaded", NAME);
        DensityCuller.init(event.getModConfigurationDirectory().toPath());
        // a separate class, so that Celeritas's classes are only resolved when it is installed. On Pintonium (a fork
        // with an older settings API) it adds the page through that API; Actinium has no celeritas id, but a copy of
        // the API under other packages (compat/actinium)
        boolean celeritasPage = Loader.isModLoaded(CELERITAS)
            && com.sumirelabs.celeritasdensityculling.compat.celeritas.CeleritasCompat.init();
        if (!celeritasPage && Loader.isModLoaded(ACTINIUM)) celeritasPage = registerActinium();
        if (!celeritasPage) {
            // Celeritas replaces the vanilla video settings, and puts the settings page in its own. Without that page,
            // a button on the vanilla screen (if it's still the one shown; the mod list's Config button always is)
            MinecraftForge.EVENT_BUS.register(new VideoSettingsButton());
        }
        LOG.info("{} client ready", NAME);
    }

    /** Adds the settings page to Actinium's video settings; false (with the reason logged) when its API doesn't match. */
    private static boolean registerActinium() {
        String problem;
        try {
            problem = (String) Class.forName(ACTINIUM_COMPAT).getMethod("register").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            problem = e.toString();
        }
        if (problem == null) {
            LOG.info("The settings page goes into Actinium's video settings");
            return true;
        }
        LOG.warn("The installed Actinium has another settings API ({}), so {} adds no page to its video settings; the "
            + "settings are in the mod list (Config) and the config file", problem, NAME);
        return false;
    }
}
