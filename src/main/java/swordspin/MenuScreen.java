package swordspin;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public class MenuScreen extends Screen {
    public MenuScreen() { super(Component.literal("Sword Spin")); }

    @Override
    protected void init() {
        int left = width / 2 - 155, right = width / 2 + 5;

        // left column: sword images
        for (int i = 0; i < Config.SWORDS.length; i++) {
            String sword = Config.SWORDS[i];
            addRenderableWidget(Button.builder(imageLabel(sword), b -> {
                Config.nextImage(sword);
                b.setMessage(imageLabel(sword));
            }).bounds(left, 20 + i * 22, 150, 20).build());
        }
        button("Open images folder", left, 176, () -> Util.getPlatform().openPath(Config.IMAGES));
        button("Apply images", left, 198, () -> {
            Config.writePack();
            Config.save();
            minecraft.reloadResourcePacks();
        });

        // right column: animation
        addRenderableWidget(Button.builder(styleLabel(), b -> {
            Config.set("style", (style() + 1) % SwordSpin.NAMES.length);
            b.setMessage(styleLabel());
        }).bounds(right, 20, 150, 20).build());
        slider("Speed", "speed", right, 42, 0.5f, 2f, 1f);
        slider("Twirls", "spins", right, 64, 1, 5, 1);
        slider("Size", "size", right, 86, 0.5f, 1.5f, 1f);
        slider("Move to center", "center", right, 108, 0f, 2f, 1f);
        slider("Height", "height", right, 130, 0f, 2f, 1f);
        slider("Blade turn", "turn", right, 152, 0f, 1.5f, 1f);
        button("Test", right, 176, () -> { onClose(); SwordSpin.start(); });
        button("Done", right, 198, this::onClose);
    }

    private static int style() { return (int) Config.get("style", 0) % SwordSpin.NAMES.length; }
    private static Component styleLabel() { return Component.literal("Style: " + SwordSpin.NAMES[style()]); }
    private static Component imageLabel(String sword) {
        String file = Config.image(sword);
        return Component.literal(sword + ": " + (file.isEmpty() ? "default" : file));
    }

    private void button(String text, int x, int y, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, 150, 20).build());
    }

    private void slider(String text, String key, int x, int y, float min, float max, float fallback) {
        double start = (Config.get(key, fallback) - min) / (max - min);
        AbstractSliderButton s = new AbstractSliderButton(x, y, 150, 20, Component.empty(), start) {
            { updateMessage(); }
            private float current() {
                float v = min + (float) value * (max - min);
                return key.equals("spins") ? Math.round(v) : Math.round(v * 10) / 10f;
            }
            @Override protected void updateMessage() { setMessage(Component.literal(text + ": " + current())); }
            @Override protected void applyValue() { Config.set(key, current()); }
        };
        addRenderableWidget(s);
    }

    @Override
    public void onClose() {
        Config.save();
        minecraft.gui.setScreen(null);
    }
}
