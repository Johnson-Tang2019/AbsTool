package com.abyssredemption.abstool.smoke;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.slf4j.LoggerFactory;

/** Opt-in development mod; never packaged in release artifacts. */
public final class SettingsSmoke {
    private final SocialServerSmoke social = new SocialServerSmoke();
    private final FurnaceServerSmoke furnace = new FurnaceServerSmoke();
    private int ticks;
    private Screen settings;
    private Screen parent;

    public void tick(Minecraft client, Function<Screen, Screen> factory) {
        if (Boolean.getBoolean("abstool.socialTests")) { social.tick(client,factory); return; }
        if (Boolean.getBoolean("abstool.externalServuxTests")) { furnace.tick(client); return; }
        if (!client.isGameLoadFinished() || client.gui.overlay() != null) return;
        ticks++;
        if (ticks == 20) {
            parent = client.gui.screen();
            settings = factory.apply(parent);
            if (settings == null) throw new AssertionError("Settings factory returned null");
            client.gui.setScreen(settings);
            try {
                Class.forName("com.abyssredemption.abstool.client.vault.client.VaultRenderTypes");
            } catch (ReflectiveOperationException error) {
                throw new AssertionError("Render pipeline initialization failed", error);
            }
        }
        if (ticks == 40) {
            var schematicStatus = com.abyssredemption.abstool.client.schematic.SchematicShaderStatus.get();
            LoggerFactory.getLogger("abstool-smoke").info("ABSTOOL_SCHEMATIC_STARTUP {}", schematicStatus);
            String expectedState = System.getProperty("abstool.expectedSchematicState");
            if (expectedState != null && !schematicStatus.state().name().equals(expectedState)) {
                throw new AssertionError("Unexpected schematic startup state: " + schematicStatus);
            }
            var config = (me.shedaniel.clothconfig2.gui.AbstractConfigScreen) settings;
            var categories = config.getCategorizedEntries();
            var keys = java.util.List.copyOf(categories.keySet());
            var expected = new java.util.ArrayList<net.minecraft.network.chat.Component>();
            for (String key : java.util.List.of("all", "tracking", "optimization")) expected.add(net.minecraft.network.chat.Component.translatable("text.abstool.category." + key));
            expected.add(net.minecraft.network.chat.Component.translatable("text.abstool.boat.category"));
            expected.add(net.minecraft.network.chat.Component.translatable("text.abstool.serverstats.category"));
            expected.add(net.minecraft.network.chat.Component.translatable("text.abstool.waypoint.category"));
            if (Boolean.getBoolean("abstool.quickSettingsTest")) expected.add(net.minecraft.network.chat.Component.translatable("text.abstool.category.quick"));
            if (!keys.equals(expected)) throw new AssertionError("Missing settings/statistics tabs: " + keys);
            if (!categories.get(keys.get(0)).containsAll(categories.get(keys.get(1)))
                    || !categories.get(keys.get(0)).containsAll(categories.get(keys.get(2)))) {
                throw new AssertionError("All tab must share category editors to preserve pending edits");
            }
            config.getCategorizedEntries().values().forEach(entries -> entries.forEach(entry -> {
                if (entry instanceof me.shedaniel.clothconfig2.gui.entries.BooleanListEntry
                        || entry instanceof me.shedaniel.clothconfig2.gui.entries.EnumListEntry) {
                    for (var child : entry.children()) {
                        if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
                            if (widget.getY() > 0 && widget.getMessage().getString().isBlank()) {
                                throw new AssertionError("A laid-out configuration button has no label");
                            }
                        }
                    }
                }
            }));
            if (Boolean.getBoolean("abstool.quickSettingsTest")) {
                settings = QuickSettingsSmoke.check(client, factory, parent, config);
            }
            Screenshot.grab(client.gameDirectory, "abstool-settings-smoke.png",
                    client.gameRenderer.mainRenderTarget(), 1,
                    message -> LoggerFactory.getLogger("abstool-smoke").info(message.getString()));
        }
        if (ticks == 45 && !Boolean.getBoolean("abstool.quickSettingsTest")) {
            var widget = settings.children().stream()
                    .filter(child -> child instanceof net.minecraft.client.gui.components.AbstractWidget button
                            && button.getMessage().equals(net.minecraft.network.chat.Component.translatable("text.abstool.serverstats.category")))
                    .map(child -> (net.minecraft.client.gui.components.AbstractWidget) child).findFirst().orElseThrow();
            var event = new net.minecraft.client.input.MouseButtonEvent(widget.getX() + widget.getWidth() / 2.0,
                    widget.getY() + widget.getHeight() / 2.0, new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
            settings.mouseMoved(event.x(), event.y());
            if (!settings.mouseClicked(event, false)) throw new AssertionError("Statistics click was ignored");
            settings.mouseReleased(event);
        }
        if (ticks == 50 && !Boolean.getBoolean("abstool.quickSettingsTest")) {
            var config = (me.shedaniel.clothconfig2.gui.ClothConfigScreen) settings;
            if (client.gui.screen() != settings || !config.getSelectedCategory().equals(net.minecraft.network.chat.Component.translatable("text.abstool.serverstats.category"))) {
                throw new AssertionError("Statistics must remain in the settings navigation, selected " + config.getSelectedCategory());
            }
            Screenshot.grab(client.gameDirectory, "abstool-stats-smoke.png", client.gameRenderer.mainRenderTarget(), 1,
                    message -> LoggerFactory.getLogger("abstool-smoke").info(message.getString()));
        }
        if (ticks == 50 && Boolean.getBoolean("abstool.quickSettingsTest")) {
            Screenshot.grab(client.gameDirectory, "abstool-quick-settings.png",
                    client.gameRenderer.mainRenderTarget(), 1,
                    message -> LoggerFactory.getLogger("abstool-smoke").info(message.getString()));
        }
        if (ticks == 60) {
            if (client.gui.screen() != settings || settings.children().isEmpty()) {
                throw new AssertionError("Settings screen was not initialized and displayed");
            }
            settings.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 27, 0, false));
            if (client.gui.screen() != parent) throw new AssertionError("Settings did not return to parent");
            LoggerFactory.getLogger("abstool-smoke").info("ABSTOOL_SETTINGS_SMOKE_PASS");
            client.stop();
        }
        if (ticks > 200) throw new AssertionError("Client smoke test timed out");
    }
}
