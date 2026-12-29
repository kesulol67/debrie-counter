package com.netheritecounter;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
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
import java.util.Locale;
import java.util.Properties;


public class NetheriteCounter implements ClientModInitializer {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("netheritecounter.properties");
    private int mined = 0;
    private int goal = 500;

    private boolean running = false;
    private long sessionTicks = 0;
    private int sessionMined = 0;
    private long partyStart = 0;
    private int partyNumber = 0;

    @Override
    public void onInitializeClient() {
        load();

        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
            if (state.is(Blocks.ANCIENT_DEBRIS) && !player.isCreative()) {
                mined++;
                if (running) sessionMined++;
                if (mined % 100 == 0) celebrate(mined);
                save();
            }
        });

        KeyMapping editKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.netheritecounter.edit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (running && mc.level != null && !mc.isPaused()) sessionTicks++;
            while (editKey.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new EditScreen());
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("netheritecounter", "bar"),
            (graphics, delta) -> {
                draw(graphics);
                drawParty(graphics);
            });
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

    private void celebrate(int number) {
        partyNumber = number;
        partyStart = System.currentTimeMillis();
        Minecraft.getInstance().getSoundManager().play(
            SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f));
    }

    private void drawParty(GuiGraphics g) {
        long age = System.currentTimeMillis() - partyStart;
        if (age > 5000) return;
        Minecraft mc = Minecraft.getInstance();
        float t = age / 1000f;
        int w = g.guiWidth();
        int h = g.guiHeight();
        int[] colors = {0xFFE0524D, 0xFFE8C547, 0xFF5CBF60};

        // falling confetti
        for (int i = 0; i < 160; i++) {
            int x = (int) ((i * 97 % w) + Math.sin(t * 3 + i) * 12);
            int y = (int) ((t * (60 + i % 7 * 18) + i * 53) % (h + 20)) - 10;
            int size = 2 + i % 3;
            g.fill(x, y, x + size, y + size + 2, colors[i % 3]);
        }

        // firework bursts
        for (int b = 0; b < 5; b++) {
            float life = t - b * 0.8f;
            if (life < 0 || life > 1.4f) continue;
            int cx = w * (b * 2 % 5 + 1) / 6;
            int cy = h / 5 + (b % 2) * h / 8;
            for (int i = 0; i < 28; i++) {
                double angle = i * Math.PI * 2 / 28;
                int x = cx + (int) (Math.cos(angle) * life * 60);
                int y = cy + (int) (Math.sin(angle) * life * 60 + life * life * 20);
                g.fill(x, y, x + 3, y + 3, colors[b % 3]);
            }
        }

        // big bouncing text
        float pop = Math.min(1f, t * 3);
        float scale = 3f * pop + (float) Math.sin(t * 10) * 0.25f * pop;
        big(g, mc, partyNumber + " DEBRIS!", w / 2f, h / 3f, scale, colors[(int) (t * 6) % 3]);
        big(g, mc, "LET'S GOOO!", w / 2f, h / 3f + 34, 1.8f * pop, 0xFFFFFFFF);
    }

    private void big(GuiGraphics g, Minecraft mc, String text, float x, float y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.drawString(mc.font, text, -mc.font.width(text) / 2, -4, color);
        g.pose().popMatrix();
    }

    private class EditScreen extends Screen {
        private EditBox minedBox;
        private EditBox goalBox;

        EditScreen() {
            super(Component.literal("Ancient Debris Counter"));
        }

        @Override
        protected void init() {
            int left = width / 2 - 155;
            int top = height / 2 - 55;
            int right = width / 2 + 5;
            addRenderableWidget(Button.builder(Component.literal(running ? "Stop" : "Start"), button -> {
                running = !running;
                button.setMessage(Component.literal(running ? "Stop" : "Start"));
            }).bounds(right, top + 78, 72, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Reset"), button -> {
                running = false;
                sessionTicks = 0;
                sessionMined = 0;
                rebuildWidgets();
            }).bounds(right + 78, top + 78, 72, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Test celebration"), button -> {
                onClose();
                celebrate((mined / 100 + 1) * 100);
            }).bounds(width / 2 - 75, top + 106, 150, 20).build());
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
            int left = width / 2 - 155;
            int top = height / 2 - 55;
            int right = width / 2 + 5;
            long seconds = sessionTicks / 20;
            double perMinute = seconds < 60 ? 0 : sessionMined * 60.0 / seconds;
            String time = String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
            g.drawString(font, "Mining time: " + time, right, top, running ? 0xFF5CBF60 : 0xFFE0524D);
            g.drawString(font, "Debris this time: " + sessionMined, right, top + 14, 0xFFFFFFFF);
            g.drawString(font, "Average per 1 min: " + rate(seconds, perMinute), right, top + 28, 0xFFE8C547);
            g.drawString(font, "Average per 10 min: " + rate(seconds, perMinute * 10), right, top + 42, 0xFFE8C547);
            g.drawString(font, "Netherite per 10 min: " + rate(seconds, perMinute * 10 / 4), right, top + 56, 0xFFAAAAAA);
            g.drawCenteredString(font, title, width / 2, top - 18, 0xFFFFFFFF);
            g.drawString(font, "Already mined", left, top, 0xFFAAAAAA);
            g.drawString(font, "Goal", left, top + 36, 0xFFAAAAAA);
        }

        private String rate(long seconds, double value) {
            return seconds < 60 ? "wait 1 min" : String.format(Locale.ROOT, "%.1f", value);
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
