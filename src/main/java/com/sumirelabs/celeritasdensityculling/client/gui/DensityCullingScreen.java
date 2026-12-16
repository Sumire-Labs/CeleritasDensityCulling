package com.sumirelabs.celeritasdensityculling.client.gui;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiSlider;
import org.lwjgl.input.Keyboard;

/**
 * The settings screen without Celeritas (vanilla rendering, Nothirium, ...), in the style of the vanilla options
 * screens: the same settings as the Celeritas page (compat/celeritas), grouped under the original's headings
 * (Entities, Sections). Opened from the vanilla video settings ({@link VideoSettingsButton}) and from the mod list
 * ({@link ConfigGuiFactory}). Like the Celeritas page, edits wait in a {@link SettingsDraft} until Done (or Escape);
 * Cancel drops them. The other settings are greyed out while Mode, as currently edited, is OFF. Excluded Entities
 * opens {@link ExcludedEntitiesScreen}, which saves on its own; the screen's other edits are kept meanwhile.
 */
public final class DensityCullingScreen extends GuiScreen {
    static final int MODE = 1, PER_TYPE = 2, ONLY_LIVING = 3, KEEP_NAMED = 4, EXCLUDED = 5, MARGIN = 6, DONE = 100, CANCEL = 101;
    private static final int ROW = 310, TOOLTIP_DELAY_MS = 500;

    private final GuiScreen parent;
    private final SettingsDraft draft = new SettingsDraft();
    /** Fixed while the screen is open, like the Celeritas page: CUSTOM only for custom tiers in the file. */
    private final Mode[] modes = SettingsDraft.allowedModes();
    private final List<Heading> headings = new ArrayList<>();
    private GuiSlider margin;
    private GuiButton hovered;
    private long hoverStart;

    public DensityCullingScreen(GuiScreen parent) {
        this.parent = parent;
    }

    private static String text(String key) {
        return I18n.format(CeleritasDensityCulling.MOD_ID + ".options." + key);
    }

    @Override
    public void initGui() {
        buttonList.clear();
        headings.clear();
        int x = width / 2 - ROW / 2;
        // 156 high: Mode, a heading and four rows, a heading and the slider; centered between the title and Done
        int y = Math.max(28, (height - 156) / 2 - 8);
        buttonList.add(new OptionButton(MODE, x, y, "mode"));
        y += 24;
        headings.add(new Heading(text("group.entities"), y));
        y += 14;
        buttonList.add(new OptionButton(PER_TYPE, x, y, "per_type"));
        buttonList.add(new OptionButton(ONLY_LIVING, x, y += 21, "only_living"));
        buttonList.add(new OptionButton(KEEP_NAMED, x, y += 21, "keep_named"));
        buttonList.add(new OptionButton(EXCLUDED, x, y += 21, "excluded_entities"));
        y += 24;
        headings.add(new Heading(text("group.sections"), y));
        y += 14;
        // in half blocks: 0 to 8 blocks; the label is set in update()
        margin = new MarginSlider(x, y);
        buttonList.add(margin);
        buttonList.add(new GuiButton(DONE, width / 2 - 155, height - 27, 150, 20, I18n.format("gui.done")));
        buttonList.add(new GuiButton(CANCEL, width / 2 + 5, height - 27, 150, 20, I18n.format("gui.cancel")));
        update();
    }

    /** Labels and greyed-out state from the edited settings. */
    private void update() {
        CullConfig c = draft.current();
        boolean on = c.mode() != Mode.OFF;
        for (GuiButton b : buttonList) {
            switch (b.id) {
                case MODE -> b.displayString = text("mode") + ": " + text("mode." + SettingsDraft.key(c.mode()));
                case PER_TYPE -> toggle(b, "per_type", c.perType());
                case ONLY_LIVING -> toggle(b, "only_living", c.onlyLiving());
                case KEEP_NAMED -> toggle(b, "keep_named", c.keepNamed());
                case EXCLUDED -> b.displayString = text("excluded_entities");
                case MARGIN -> b.displayString = text("boundary_margin") + ": "
                    + I18n.format(CeleritasDensityCulling.MOD_ID + ".options.blocks", SettingsDraft.blocksText(margin.getValueInt()));
                default -> { }
            }
            if (b.id != MODE && b.id < DONE) b.enabled = on;
        }
    }

    private static void toggle(GuiButton b, String key, boolean value) {
        b.displayString = text(key) + ": " + I18n.format(value ? "options.on" : "options.off");
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        CullConfig c = draft.current();
        switch (button.id) {
            case MODE -> {
                // Shift goes back, as in the vanilla options
                int i = Arrays.asList(modes).indexOf(c.mode());
                int step = isShiftKeyDown() ? modes.length - 1 : 1;
                draft.setMode(modes[(Math.max(i, 0) + step) % modes.length]);
            }
            case PER_TYPE -> draft.edit(x -> x.withPerType(!c.perType()), "per_type");
            case ONLY_LIVING -> draft.edit(x -> x.withOnlyLiving(!c.onlyLiving()), "only_living");
            case KEEP_NAMED -> draft.edit(x -> x.withKeepNamed(!c.keepNamed()), "keep_named");
            case EXCLUDED -> mc.displayGuiScreen(new ExcludedEntitiesScreen(this));
            case DONE -> done();
            case CANCEL -> {
                draft.discard();
                mc.displayGuiScreen(parent);
            }
            default -> { }
        }
        update();
    }

    private void done() {
        draft.save();
        mc.displayGuiScreen(parent);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) done();   // Escape saves, like the vanilla options screens
    }

    /** Unchanged; overridden so that the playtests in this package can click as a player would. */
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, text("page"), width / 2, 12, 0xFFFFFF);
        for (Heading h : headings) drawCenteredString(fontRenderer, h.text, width / 2, h.y, 0xA0A0A0);
        super.drawScreen(mouseX, mouseY, partialTicks);
        drawTooltip(mouseX, mouseY);
    }

    /** The setting's description after the mouse rests on it for a moment, as on the Celeritas page. */
    private void drawTooltip(int mouseX, int mouseY) {
        GuiButton over = null;
        for (GuiButton b : buttonList) if (b instanceof Described && b.isMouseOver()) over = b;
        if (over != hovered) {
            hovered = over;
            hoverStart = System.currentTimeMillis();
        }
        if (hovered == null || System.currentTimeMillis() - hoverStart < TOOLTIP_DELAY_MS) return;
        String key = ((Described) hovered).tooltipKey(draft.current());
        drawHoveringText(fontRenderer.listFormattedStringToWidth(text(key), 220), mouseX, mouseY);
    }

    // --- for the playtests (src/playtest), which click the buttons as a player would ---

    List<GuiButton> buttons() {
        return buttonList;
    }

    SettingsDraft draft() {
        return draft;
    }

    GuiSlider marginSlider() {
        return margin;
    }

    void slideMargin(int halfBlocks) {
        margin.setValue(halfBlocks);
        margin.updateSlider();
    }

    // --- widgets ---

    private interface Described {
        String tooltipKey(CullConfig current);
    }

    private record Heading(String text, int y) {
    }

    /** A full-width button for one setting. */
    private static final class OptionButton extends GuiButton implements Described {
        private final String key;

        OptionButton(int id, int x, int y, String key) {
            super(id, x, y, ROW, 20, "");
            this.key = key;
        }

        @Override
        public String tooltipKey(CullConfig current) {
            // each mode explains itself
            return key.equals("mode") ? "mode." + SettingsDraft.key(current.mode()) + ".tooltip" : key + ".tooltip";
        }
    }

    /** The section border margin, in half blocks. */
    private final class MarginSlider extends GuiSlider implements Described {
        MarginSlider(int x, int y) {
            super(MARGIN, x, y, ROW, 20, "", "", 0, 16, draft.marginHalves(), false, false, null);
        }

        @Override
        public void updateSlider() {
            super.updateSlider();
            // snap to half blocks, and leave a margin from the file that isn't one as it is until the slider moves
            setValue(getValueInt());
            draft.setMarginHalves(getValueInt());
            update();
        }

        @Override
        public String tooltipKey(CullConfig current) {
            return "boundary_margin.tooltip";
        }
    }
}
