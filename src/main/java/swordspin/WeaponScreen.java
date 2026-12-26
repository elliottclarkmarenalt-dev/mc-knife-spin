package swordspin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** One button per weapon; click to cycle through every animation. */
public class WeaponScreen extends Screen {
    private static final String[] WEAPONS = {
        "wooden_sword", "stone_sword", "copper_sword", "iron_sword", "golden_sword", "diamond_sword", "netherite_sword",
        "wooden_axe", "stone_axe", "copper_axe", "iron_axe", "golden_axe", "diamond_axe", "netherite_axe",
        "mace", "density_mace", "breach_mace",
    };
    private final Screen parent;

    public WeaponScreen(Screen parent) {
        super(Component.literal("Weapon animations"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        for (int i = 0; i < WEAPONS.length; i++) {
            String id = WEAPONS[i];
            int x = width / 2 + (i < 9 ? -185 : 5), y = 10 + (i % 9) * 22;
            addRenderableWidget(Button.builder(label(id), b -> {
                Config.set("anim." + id, (SwordSpin.styleFor(id) + 1) % SwordSpin.NAMES.length);
                b.setMessage(label(id));
            }).bounds(x, y, 180, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
                .bounds(width / 2 + 5, 10 + 8 * 22, 180, 20).build());
    }

    private static Component label(String id) {
        return Component.literal(id.replace('_', ' ') + ": " + SwordSpin.NAMES[SwordSpin.styleFor(id)]);
    }

    @Override
    public void onClose() {
        Config.save();
        minecraft.gui.setScreen(parent);
    }
}
