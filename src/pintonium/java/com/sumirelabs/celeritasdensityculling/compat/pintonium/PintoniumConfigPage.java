package com.sumirelabs.celeritasdensityculling.compat.pintonium;

import com.google.common.collect.ImmutableList;
import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import com.sumirelabs.celeritasdensityculling.client.gui.ExcludedEntitiesScreen;
import com.sumirelabs.celeritasdensityculling.client.gui.SettingsDraft;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionImpl;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.OptionStorage;

/**
 * The page of the Celeritas settings ({@code compat.celeritas.CeleritasConfigPage}) built with Pintonium's API: the
 * same rows, and the same {@link SettingsDraft} behind them, so Apply writes only the changed settings to the file.
 * One instance per settings screen.
 */
final class PintoniumConfigPage implements OptionStorage<PintoniumConfigPage> {
    static final String MOD = CeleritasDensityCulling.MOD_ID;

    private final SettingsDraft draft = new SettingsDraft();

    OptionPage build() {
        PintoniumModeOption mode = new PintoniumModeOption(this, SettingsDraft.allowedModes(), () -> draft.current().mode(), draft::setMode);
        // the other settings are greyed out while Mode, as currently edited on the screen, is OFF
        BooleanSupplier cullingOn = () -> mode.getValue() != Mode.OFF;

        OptionGroup culling = OptionGroup.createBuilder()
            .setId(OptionIdentifier.create(MOD, "culling"))
            .add(mode)
            .build();

        OptionGroup entities = OptionGroup.createBuilder()
            .setId(OptionIdentifier.create(MOD, "entities"))
            .add(OptionImpl.createBuilder(boolean.class, this)
                .setId(OptionIdentifier.create(MOD, "per_type", boolean.class))
                .setName(text("per_type"))
                .setTooltip(text("per_type.tooltip"))
                .setControl(TickBoxControl::new)
                .setEnabledPredicate(cullingOn)
                .setBinding((s, v) -> draft.edit(c -> c.withPerType(v), "per_type"), s -> draft.current().perType())
                .build())
            .add(OptionImpl.createBuilder(boolean.class, this)
                .setId(OptionIdentifier.create(MOD, "only_living", boolean.class))
                .setName(text("only_living"))
                .setTooltip(text("only_living.tooltip"))
                .setControl(TickBoxControl::new)
                .setEnabledPredicate(cullingOn)
                .setBinding((s, v) -> draft.edit(c -> c.withOnlyLiving(v), "only_living"), s -> draft.current().onlyLiving())
                .build())
            .add(OptionImpl.createBuilder(boolean.class, this)
                .setId(OptionIdentifier.create(MOD, "keep_named", boolean.class))
                .setName(text("keep_named"))
                .setTooltip(text("keep_named.tooltip"))
                .setControl(TickBoxControl::new)
                .setEnabledPredicate(cullingOn)
                .setBinding((s, v) -> draft.edit(c -> c.withKeepNamed(v), "keep_named"), s -> draft.current().keepNamed())
                .build())
            // opens ExcludedEntitiesScreen, which saves on its own; the option itself never holds an edit
            .add(OptionImpl.createBuilder(boolean.class, this)
                .setId(OptionIdentifier.create(MOD, "excluded_entities", boolean.class))
                .setName(text("excluded_entities"))
                .setTooltip(text("excluded_entities.tooltip"))
                .setControl(o -> new PintoniumScreenButtonControl(o, () -> {
                    Minecraft mc = Minecraft.getMinecraft();
                    mc.displayGuiScreen(new ExcludedEntitiesScreen(mc.currentScreen));
                }))
                .setEnabledPredicate(cullingOn)
                .setBinding((s, v) -> { }, s -> false)
                .build())
            .build();

        OptionGroup sections = OptionGroup.createBuilder()
            .setId(OptionIdentifier.create(MOD, "sections"))
            // in half blocks: 0 to 8 blocks
            .add(OptionImpl.createBuilder(int.class, this)
                .setId(OptionIdentifier.create(MOD, "boundary_margin", int.class))
                .setName(text("boundary_margin"))
                .setTooltip(text("boundary_margin.tooltip"))
                .setControl(o -> new SliderControl(o, 0, 16, 1, v -> TextComponent.translatable(MOD + ".options.blocks", SettingsDraft.blocksText(v))))
                .setEnabledPredicate(cullingOn)
                // a margin from the file that isn't a half block stays as it is until the slider is moved
                .setBinding((s, v) -> draft.setMarginHalves(v), s -> draft.marginHalves())
                .build())
            .build();

        return new OptionPage(OptionIdentifier.create(MOD, "page"), new TextComponentTranslation(MOD + ".options.page"),
            ImmutableList.of(culling, entities, sections));
    }

    @Override
    public PintoniumConfigPage getData() {
        return this;
    }

    /** Pintonium calls this once after applying the changed options. */
    @Override
    public void save() {
        draft.save();
    }

    static ITextComponent text(String key) {
        return new TextComponentTranslation(MOD + ".options." + key);
    }
}
