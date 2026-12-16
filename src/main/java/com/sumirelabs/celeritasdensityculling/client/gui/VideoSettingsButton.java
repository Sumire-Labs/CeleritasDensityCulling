package com.sumirelabs.celeritasdensityculling.client.gui;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * A "Density Culling..." button on the vanilla video settings screen, which opens {@link DensityCullingScreen}: the
 * settings stay where the original has them (in the video settings) when Celeritas, which replaces that screen and
 * gets the settings page instead, isn't installed. Registered by the mod entry only then.
 *
 * <p>The vanilla screen has its options in a list and only Done below it, so the button goes beside Done, which
 * becomes half as wide (as in other vanilla screens with two buttons at the bottom). If another mod already changed
 * that row, the button goes into the first free row above it instead.
 */
public final class VideoSettingsButton {
    private static final int DONE = 200;

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.getGui() instanceof GuiVideoSettings)) return;
        List<GuiButton> buttons = event.getButtonList();
        if (buttons.stream().anyMatch(OpenButton.class::isInstance)) return;
        int width = event.getGui().width, height = event.getGui().height;
        GuiButton done = buttons.stream().filter(b -> b.id == DONE).findFirst().orElse(null);
        if (done != null && done.width == 200 && done.x == width / 2 - 100 && done.y == height - 27) {
            done.x = width / 2 + 5;
            done.width = 150;
            buttons.add(new OpenButton(width / 2 - 155, height - 27, 150));
            return;
        }
        for (int y = height - 27; y >= 5; y -= 24) {
            int row = y;
            if (buttons.stream().noneMatch(b -> b.visible && b.y < row + 20 && b.y + b.height > row
                && b.x < width / 2 + 100 && b.x + b.width > width / 2 - 100)) {
                buttons.add(new OpenButton(width / 2 - 100, row, 200));
                return;
            }
        }
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!(event.getGui() instanceof GuiVideoSettings) || !(event.getButton() instanceof OpenButton)) return;
        event.setCanceled(true);
        Minecraft mc = Minecraft.getMinecraft();
        mc.gameSettings.saveOptions();   // as vanilla does when it leaves the screen
        mc.displayGuiScreen(new DensityCullingScreen(event.getGui()));
    }

    /** Its own class, so that no other mod's button id can open the screen. */
    static final class OpenButton extends GuiButton {
        OpenButton(int x, int y, int width) {
            super(-1, x, y, width, 20, I18n.format(CeleritasDensityCulling.MOD_ID + ".options.open"));
        }
    }
}
