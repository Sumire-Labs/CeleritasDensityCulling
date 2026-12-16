package com.sumirelabs.celeritasdensityculling.client.gui;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

/**
 * The excluded_entities setting as a text field (Celeritas's options have no text option): opened from the row on the
 * Density Culling settings page (Celeritas's, or {@link DensityCullingScreen}), saved to the properties file on Done
 * or Escape; Cancel leaves it unchanged.
 */
public final class ExcludedEntitiesScreen extends GuiScreen {
    private static final int DONE = 0, CANCEL = 1;

    private final GuiScreen parent;
    private GuiTextField field;
    private int fieldX, fieldY, fieldWidth;

    public ExcludedEntitiesScreen(GuiScreen parent) {
        this.parent = parent;
    }

    private static String text(String key) {
        return I18n.format(CeleritasDensityCulling.MOD_ID + ".options." + key);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        fieldWidth = Math.min(400, width - 40);
        fieldX = (width - fieldWidth) / 2;
        fieldY = height / 2 - 40;
        // kept across a resize, which calls initGui again
        String value = field != null ? field.getText() : CullConfig.formatIds(DensityCuller.config().excluded());
        field = new GuiTextField(0, fontRenderer, fieldX, fieldY, fieldWidth, 20);
        field.setMaxStringLength(4096);
        field.setText(value);
        field.setFocused(true);
        buttonList.clear();
        buttonList.add(new GuiButton(DONE, width / 2 - 154, fieldY + 40, 150, 20, I18n.format("gui.done")));
        buttonList.add(new GuiButton(CANCEL, width / 2 + 4, fieldY + 40, 150, 20, I18n.format("gui.cancel")));
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void updateScreen() {
        field.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawString(fontRenderer, text("excluded_entities.title"), fieldX, fieldY - 30, 0xFFFFFF);
        drawString(fontRenderer, text("excluded_entities.hint"), fieldX, fieldY - 15, 0xA0A0A0);
        field.drawTextBox();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            done();   // Escape saves, like Done
            return;
        }
        field.textboxKeyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        field.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == DONE) done();
        else if (button.id == CANCEL) mc.displayGuiScreen(parent);
    }

    private void done() {
        Set<String> ids = CullConfig.parseIds(field.getText());
        if (!ids.equals(DensityCuller.config().excluded())) DensityCuller.save(Map.of("excluded_entities", CullConfig.formatIds(ids)));
        mc.displayGuiScreen(parent);
    }
}
