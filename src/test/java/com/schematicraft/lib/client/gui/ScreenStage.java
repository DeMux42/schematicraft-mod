package com.schematicraft.lib.client.gui;

import net.minecraft.client.GameNarrator;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import sun.misc.Unsafe;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;

final class ScreenStage {
    record Draw(String kind, String text, int x, int y, int right, int bottom, int color) {}

    private static final Unsafe UNSAFE = unsafe();

    static final List<String> SPOKEN = new ArrayList<>();
    static final List<Screen> OPENED = new ArrayList<>();

    private ScreenStage() {}

    static void open(IntUnaryOperator glyphWidth) {
        Font font = make(Font.class);
        set(Font.class, font, StringSplitter.class,
                new StringSplitter((glyph, style) -> glyphWidth.applyAsInt(glyph)));
        FakeGame game = make(FakeGame.class);
        set(Minecraft.class, game, Font.class, font);
        set(Minecraft.class, game, GameNarrator.class, make(FakeNarrator.class));
        set(Minecraft.class, game, Options.class, make(Options.class));
        set(Minecraft.class, game, InputType.class, InputType.NONE);
        set(Minecraft.class, null, Minecraft.class, game);
    }

    static List<Draw> draw(Screen screen, int mouseX, int mouseY) {
        return record(graphics -> screen.render(graphics, mouseX, mouseY, 0));
    }

    static List<Draw> record(Consumer<GuiGraphics> drawing) {
        Recorder recorder = new Recorder();
        drawing.accept(recorder);
        return recorder.draws;
    }

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T> T make(Class<T> type) {
        try {
            return type.cast(UNSAFE.allocateInstance(type));
        } catch (InstantiationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("removal")
    private static void set(Class<?> owner, @Nullable Object target, Class<?> type, Object value) {
        for (Field field : owner.getDeclaredFields()) {
            if (field.getType() != type
                    || Modifier.isStatic(field.getModifiers()) != (target == null)) continue;
            if (target == null) {
                UNSAFE.putObject(UNSAFE.staticFieldBase(field),
                        UNSAFE.staticFieldOffset(field), value);
            } else {
                UNSAFE.putObject(target, UNSAFE.objectFieldOffset(field), value);
            }
            return;
        }
        throw new IllegalStateException(owner + " has no " + type);
    }

    private static final class FakeGame extends Minecraft {
        private FakeGame() {
            super(null);
        }

        @Override
        public void setScreen(@Nullable Screen screen) {
            OPENED.add(screen);
        }

        @Override
        public void execute(Runnable task) {
            task.run();
        }
    }

    private static final class FakeNarrator extends GameNarrator {
        private FakeNarrator() {
            super(null);
        }

        @Override
        public boolean isActive() {
            return false;
        }

        @Override
        public void sayNow(Component message) {
            SPOKEN.add(message.getString());
        }

        @Override
        public void sayNow(String message) {
            SPOKEN.add(message);
        }
    }

    private static final class Recorder extends GuiGraphics {
        private final List<Draw> draws = new ArrayList<>();

        private Recorder() {
            super(Minecraft.getInstance(), null);
        }

        private int text(Font font, String text, int x, int y, int color) {
            draws.add(new Draw("text", text, x, y, x + font.width(text), y + 8, color));
            return x + font.width(text);
        }

        @Override
        public void fill(int x, int y, int right, int bottom, int color) {
            draws.add(new Draw("fill", "", x, y, right, bottom, color));
        }

        @Override
        public void fill(RenderType type, int x, int y, int right, int bottom, int color) {
            fill(x, y, right, bottom, color);
        }

        @Override
        public int drawString(Font font, @Nullable String text, int x, int y, int color,
                              boolean shadow) {
            return text(font, text, x, y, color);
        }

        @Override
        public int drawString(Font font, FormattedCharSequence text, int x, int y, int color,
                              boolean shadow) {
            StringBuilder plain = new StringBuilder();
            text.accept((index, style, glyph) -> {
                plain.appendCodePoint(glyph);
                return true;
            });
            return text(font, plain.toString(), x, y, color);
        }

        @Override
        public void blitSprite(ResourceLocation sprite, int x, int y, int w, int h) {
            draws.add(new Draw("sprite", sprite.getPath(), x, y, x + w, y + h, 0));
        }

        @Override
        public void renderItem(ItemStack stack, int x, int y) {
            draws.add(new Draw("item", stack.getItem().toString(), x, y, x + 16, y + 16, 0));
        }

        @Override
        public void renderComponentTooltip(Font font, List<Component> lines, int x, int y) {
            for (Component line : lines) {
                draws.add(new Draw("tooltip", line.getString(), x, y, x, y, 0));
            }
        }

        @Override
        public void enableScissor(int x, int y, int right, int bottom) {
            draws.add(new Draw("clip", "", x, y, right, bottom, 0));
        }

        @Override
        public void disableScissor() {
            draws.add(new Draw("unclip", "", 0, 0, 0, 0, 0));
        }

        @Override
        public void flush() { }
    }
}
