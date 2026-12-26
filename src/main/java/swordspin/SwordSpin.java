package swordspin;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public class SwordSpin implements ClientModInitializer {
    private static final float LENGTH = 30; // ticks (1.5 seconds)
    private static int age = -1;
    private static ItemStack spinning = ItemStack.EMPTY;

    @Override
    public void onInitializeClient() {
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Spin sword", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("swordspin", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) { age = -1; return; }
            ItemStack held = mc.player.getMainHandItem();
            while (key.consumeClick()) {
                if (held.is(ItemTags.SWORDS)) { age = 0; spinning = held; }
            }
            // cancel on attack or item switch
            if (age >= 0 && (++age > LENGTH || mc.player.swinging || held.getItem() != spinning.getItem())) age = -1;
        });
    }

    public static void apply(PoseStack pose, ItemStack stack, float partial, int side) {
        if (age < 0 || stack.getItem() != spinning.getItem()) return;
        float t = Mth.clamp((age + partial) / LENGTH, 0, 1);
        float toss = Mth.sin(t * Mth.PI);                      // up and back down
        float face = Math.min(1, Math.min(t, 1 - t) * 6);      // turn blade to camera
        float ease = t * t * t * (t * (t * 6 - 15) + 10);      // slow, fast, slow

        float px = side * 0.63f, py = -0.32f, pz = -0.65f;        // middle of the sword
        pose.translate(px - side * 0.22f * toss, py + 0.28f * toss, pz);
        pose.mulPose(Axis.YP.rotationDegrees(side * 65 * face));
        pose.mulPose(Axis.XP.rotationDegrees(-1440 * ease));   // four full spins
        pose.translate(-px, -py, -pz);
    }
}
