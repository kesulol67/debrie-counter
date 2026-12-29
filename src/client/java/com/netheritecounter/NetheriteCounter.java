package com.netheritecounter;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;


public class NetheriteCounter implements ClientModInitializer {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("netheritecounter.properties");
    private int mined = 0;
    private int goal = 500;

    @Override
    public void onInitializeClient() {
        load();

        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
            if (state.is(Blocks.ANCIENT_DEBRIS) && !player.isCreative()) {
                mined++;
                save();
            }
        });

        KeyMapping editKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.netheritecounter.edit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (editKey.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new EditScreen());
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("netheritecounter", "bar"),
            (graphics, delta) -> draw(graphics));
    }

    private void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        float progress = Math.min(1f, (float) mined / goal);
        int color = progress < 0.34f ? 0xFFE0524D : progress < 0.67f ? 0xFFE8C547 : 0xFF5CBF60;

        int width = 150;
        int x = 6;
        int y = g.guiHeight() - 42;

        g.fill(x, y, x + width, y + 36, 0xB0101010);
        g.fill(x, y, x + 2, y + 36, color);
        g.drawString(mc.font, "Ancient Debris", x + 7, y + 4, 0xFFFFFFFF);
        String count = mined + " / " + goal;
        g.drawString(mc.font, count, x + 7, y + 15, color);

        int barX = x + 7;
        int barWidth = width - 12;
        g.fill(barX, y + 27, barX + barWidth, y + 32, 0xFF333333);
        g.fill(barX, y + 27, barX + (int) (barWidth * progress), y + 32, color);
    }

    private class EditScreen extends Screen {
        private EditBox minedBox;
        private EditBox goalBox;

        EditScreen() {
            super(Component.literal("Ancient Debris Counter"));
        }

        @Override
        protected void init() {
            int left = width / 2 - 75;
            int top = height / 2 - 55;
            minedBox = box(left, top + 12, mined);
            goalBox = box(left, top + 48, goal);
            addRenderableWidget(Button.builder(Component.literal("Save"), button -> {
                mined = number(minedBox, mined);
                goal = Math.max(1, number(goalBox, goal));
                save();
                onClose();
            }).bounds(left, top + 78, 150, 20).build());
        }

        private EditBox box(int x, int y, int value) {
            EditBox box = new EditBox(font, x, y, 150, 18, Component.empty());
            box.setMaxLength(7);
            box.setFilter(text -> text.matches("\\d*"));
            box.setValue(String.valueOf(value));
            return addRenderableWidget(box);
        }

        private int number(EditBox box, int fallback) {
            return box.getValue().isEmpty() ? fallback : Integer.parseInt(box.getValue());
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
            super.render(g, mouseX, mouseY, delta);
            int left = width / 2 - 75;
            int top = height / 2 - 55;
            g.drawCenteredString(font, title, width / 2, top - 18, 0xFFFFFFFF);
            g.drawString(font, "Already mined", left, top, 0xFFAAAAAA);
            g.drawString(font, "Goal", left, top + 36, 0xFFAAAAAA);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    private void load() {
        if (!Files.exists(FILE)) return;
        try (Reader reader = Files.newBufferedReader(FILE)) {
            Properties p = new Properties();
            p.load(reader);
            mined = Integer.parseInt(p.getProperty("mined", "0"));
            goal = Math.max(1, Integer.parseInt(p.getProperty("goal", "500")));
        } catch (IOException | NumberFormatException e) {
            System.err.println("Netherite Counter could not load: " + e.getMessage());
        }
    }

    private void save() {
        Properties p = new Properties();
        p.setProperty("mined", String.valueOf(mined));
        p.setProperty("goal", String.valueOf(goal));
        try (Writer writer = Files.newBufferedWriter(FILE)) {
            p.store(writer, "Ancient Debris Counter");
        } catch (IOException e) {
            System.err.println("Netherite Counter could not save: " + e.getMessage());
        }
    }
}
