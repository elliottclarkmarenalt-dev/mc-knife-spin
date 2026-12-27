package swordspin;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import org.lwjgl.glfw.GLFW;

public class SwordSpin implements ClientModInitializer {
    private static int age = -1;
    private static ItemStack spinning = ItemStack.EMPTY;

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("swordspin", "main"));
        KeyMapping menu = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Sword Spin menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Spin sword", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V,
                category));

        KeyMapping hold = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Hold to spin", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) { age = -1; return; }
            tickHold(mc, hold.isDown());
            ItemStack held = mc.player.getMainHandItem();
            while (menu.consumeClick()) mc.gui.setScreen(new MenuScreen());
            while (key.consumeClick()) {
                start();
            }
            // hitting a mob or player mid-inspect plays the flourish; mining cancels
            if (age >= 0 && strike == null && mc.player.swinging) {
                if (mc.crosshairPickEntity != null) startStrike();
                else age = -1;
            }
            if (age >= 0 && (++age * Config.get("speed", 1) > keys()[keys().length - 1][0]
                    || held.getItem() != spinning.getItem())) age = -1;
        });
    }

    /** Flourish played when you hit something mid-inspect; starts from the current pose. */
    private static void startStrike() {
        if (styleFor(weaponId(spinning)) >= 12) { age = -1; return; } // recorded moves just cancel
        float[] v = sample(0);
        float angle = Mth.wrapDegrees(twirl(v));
        strike = new float[][] {
            {0, v[1], v[2], v[3], v[4], v[5], 0, angle},
            {4, .25f, .30f, -.10f, 40, -40, 0, -70},  // wind up
            {8, .48f, -.02f, -.42f, 10, 65, 0, 110},  // slash across
            {13, .22f, .18f, -.15f, 70, -10, 0, 360}, // flick round
            {17, 0, 0, 0, 0, 0, 0, 360},              // back to rest
        };
        age = 0;
    }

    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        if (canInspect(held)) { age = 0; spinning = held; strike = null; }
    }

    // hold-to-spin state
    private static float lift, lastLift, angle, lastAngle, speed;

    // R combo: {tick, hand x, hand y, blade angle}. Ends four turns later, so it loops cleanly.
    private static final float[][] COMBO = {
        {0, 0, 0, 110}, {7, 0, 0.02f, 470}, {10, -0.02f, 0.02f, 500},      // M9 roll, small settle
        {17, -0.03f, 0.14f, 860}, {21, 0, 0.14f, 815},                     // lift into ring spin, flick back
        {28, 0.02f, 0.03f, 1190}, {32, 0, 0.02f, 1160}, {40, 0, 0, 1550},  // roll, tilt, roll home
    };
    private static float dx, dy, lastDx, lastDy, holdTime, base;
    private static boolean wasDown;

    private static void tickHold(Minecraft mc, boolean down) {
        ItemStack held = mc.player.getMainHandItem();
        lastLift = lift;
        lastAngle = angle;
        lastDx = dx;
        lastDy = dy;
        if (mc.player.swinging || (lift > 0 && held.getItem() != spinning.getItem())) {
            lift = lastLift = dx = lastDx = dy = lastDy = 0;
            wasDown = false;
        } else if (down && canInspect(held)) {
            if (lift == 0) angle = lastAngle = 110;
            if (!wasDown) { holdTime = 0; base = angle - 110; }
            wasDown = true;
            spinning = held;
            age = -1;
            lift = Math.min(1, lift + 0.2f);
            holdTime += Config.get("speed", 1);
            float t = holdTime % 40;
            int i = 0;
            while (t > COMBO[i + 1][0]) i++;
            float[] a = COMBO[i], b = COMBO[i + 1];
            float u = (t - a[0]) / (b[0] - a[0]);
            u = u * u * (3 - 2 * u);
            dx = Mth.lerp(u, a[1], b[1]);
            dy = Mth.lerp(u, a[2], b[2]);
            angle = base + 1440 * (int) (holdTime / 40) + Mth.lerp(u, a[3], b[3]);
        } else if (lift > 0) { // let go: finish the current turn, then settle
            wasDown = false;
            float target = (float) Math.ceil((angle - 110) / 360) * 360 + 110;
            dx *= 0.6f;
            dy *= 0.6f;
            if (target - angle > 0.5f) angle = Math.min(target, angle + Math.max(14, (target - angle) * 0.35f));
            else lift = Math.max(0, lift - 0.2f);
        }
    }

    /** Position and angle of the R combo, in the same layout sample() uses. */
    private static float[] comboPose(float partial) {
        float[] v = new float[9];
        v[1] = Mth.lerp(partial, lastDx, dx);
        v[2] = Mth.lerp(partial, lastDy, dy);
        v[4] = Mth.lerp(partial, lastAngle, angle);
        v[8] = Mth.lerp(partial, lastLift, lift);
        return v;
    }

    private static boolean holding() { return lift > 0 || lastLift > 0; }

    public static final String[] NAMES = {"Inspect", "Quick spin", "Butterfly", "High toss", "Reverse present", "Reverse grip", "Toss to reverse",
            "Reap", "Axe flip", "Slam", "Spin jab", "Karambit", "M9 flip", "Ring spin"};
    // tick, toward centre, up, forward/back, turn, tilt, twirl
    private static final float[][][] STYLES = {
        {{0, 0, 0, 0, 0, 0, 0}, {9, .36f, .20f, -.12f, 75, 14, 0}, {26, .38f, .22f, -.12f, 88, 6, 0},
         {34, .34f, .24f, -.14f, -96, -16, 0}, {50, .36f, .22f, -.12f, -80, -6, 0}, {57, .28f, .28f, -.14f, 70, 0, 25},
         {68, .22f, .20f, -.08f, 70, 0, -372}, {76, 0, 0, 0, 0, 0, -360}},
        {{0, 0, 0, 0, 0, 0, 0}, {6, .20f, .22f, -.05f, 65, 0, 20}, {22, .22f, .28f, -.05f, 65, 0, -370},
         {30, 0, 0, 0, 0, 0, -360}},
        {{0, 0, 0, 0, 0, 0, 0}, {7, .32f, .18f, -.10f, 80, 30, 0}, {13, .32f, .24f, -.10f, -90, -35, -180},
         {19, .32f, .18f, -.10f, 90, 35, -180}, {25, .32f, .26f, -.10f, -90, -30, -360}, {33, .32f, .20f, -.10f, 80, 0, -360},
         {42, 0, 0, 0, 0, 0, -360}},
        {{0, 0, 0, 0, 0, 0, 0}, {8, .25f, -.05f, 0, 60, 0, 30}, {22, .30f, .62f, -.30f, 80, 0, -360},
         {36, .25f, .05f, -.05f, 70, 0, -732}, {44, 0, 0, 0, 0, 0, -720}},
        // 8th number: a held flip that the Twirls slider does not multiply
        {{0, 0, 0, 0, 0, 0, 0, 0}, {10, .34f, .22f, -.30f, 35, 0, 0, 65}, {32, .36f, .24f, -.30f, -30, 8, 0, 65},
         {40, .30f, .22f, -.20f, 40, 0, 0, 0}, {48, 0, 0, 0, 0, 0, 0, 0}},
        {{0, 0, 0, 0, 0, 0, 0, 0}, {10, .34f, .26f, -.20f, 70, -10, 0, 180}, {30, .36f, .26f, -.20f, 100, -18, 0, 180},
         {42, .26f, .22f, -.12f, 70, 0, -360, 180}, {52, 0, 0, 0, 0, 0, -360, 0}},
        {{0, 0, 0, 0, 0, 0, 0, 0}, {14, .30f, .55f, -.35f, 60, 0, -360, 30}, {24, .34f, .22f, -.30f, 25, 0, -360, 65},
         {44, .34f, .24f, -.30f, -20, 0, -360, 65}, {54, .25f, .35f, -.20f, 60, 0, -720, 0}, {60, 0, 0, 0, 0, 0, -720, 0}},
    };

    private static float[][] strike; // set while the attack flourish plays

    // one inspect per special weapon; Twirls slider still applies
    private static final float[][][] WEAPONS = {
        // 0 netherite sword: reap
        {{0,0,0,0,0,0,0,0}, {10,.15f,.30f,-.25f,80,-55,0,-40}, {22,.55f,.15f,-.35f,60,70,0,60},
         {34,.35f,.30f,-.25f,-90,0,-360,0}, {46,.35f,.28f,-.25f,-80,-10,-360,0}, {56,0,0,0,0,0,-360,0}},
        // 1 axe: flip and catch
        {{0,0,0,0,0,0,0,0}, {9,.30f,.30f,-.25f,60,25,0,0}, {18,.32f,.12f,-.20f,80,-20,0,-60},
         {30,.30f,.45f,-.30f,75,0,-360,0}, {40,.34f,.20f,-.20f,-80,15,-360,0}, {52,.32f,.22f,-.20f,-90,5,-360,0},
         {62,0,0,0,0,0,-360,0}},
        // 2 density mace: heavy slam
        {{0,0,0,0,0,0,0,0}, {12,.35f,.45f,-.35f,70,0,0,-40}, {24,.36f,.48f,-.35f,95,-8,0,-50},
         {29,.40f,-.02f,-.30f,70,10,0,95}, {40,.40f,0,-.30f,70,10,0,90}, {50,.30f,.30f,-.20f,-70,0,0,20},
         {64,0,0,0,0,0,0,0}},
        // 3 breach mace: spin and jab
        {{0,0,0,0,0,0,0,0}, {10,.34f,.22f,-.30f,80,0,0,0}, {26,.36f,.26f,-.30f,80,-25,-360,0},
         {36,.36f,.28f,-.50f,0,0,-360,90}, {44,.34f,.22f,-.25f,-85,20,-360,0}, {58,.34f,.24f,-.25f,-85,10,-720,0},
         {68,0,0,0,0,0,-720,0}},
        // 4 karambit: ring spins, reverse grip, spin back
        {{0,0f,0f,0f,0,0,0,0},
         {8,0.34f,0.44f,-0.22f,28,0,0,0},
         {24,0.34f,0.44f,-0.22f,28,0,0,-1140},
         {28,0.34f,0.4f,-0.22f,28,0,0,-1175},
         {33,0.34f,0.4f,-0.22f,28,0,0,-1140},
         {48,0.38f,0.66f,-0.24f,34,10,0,-1250},
         {60,0.36f,0.68f,-0.24f,-55,-8,0,-1250},
         {74,0.34f,0.66f,-0.22f,-48,0,0,-1265},
         {86,0.3f,0.4f,-0.2f,28,0,0,-1860},
         {90,0.3f,0.4f,-0.2f,28,0,0,-1875},
         {100,0f,0f,0f,0,0,0,-1800}},
        // 5 and 6: timed frame by frame from the recording
        {{0,0f,0f,0f,110}, {2,0f,-0.02f,0f,160}, {7,0f,0f,0f,175}, {9,0.02f,0.02f,0f,325}, {10,0.02f,0.02f,0f,360}, {12,0f,0.04f,0f,490}, {14,-0.04f,0.02f,0f,575}, {15,-0.03f,0f,0f,695}, {17,0f,0.04f,0f,770}, {19,0f,0.05f,0f,860}, {20,0f,0.02f,0f,900}, {22,-0.03f,0f,0f,940}, {24,0f,0.03f,0f,1000}, {26,0.02f,0.04f,0f,1060}, {27,0.02f,0.02f,0f,1260}, {29,0f,0.06f,0f,1475}, {30,-0.03f,0.17f,0f,1520}, {32,0f,0.1f,0.08f,1545}, {34,0f,0.03f,0f,1555}, {40,0f,0f,0f,1550}},
        {{0,0.00f,0.00f,0.00f,110}, {2,-0.14f,0.02f,0.00f,170}, {4,-0.14f,0.03f,0.00f,140}, {6,-0.14f,0.04f,0.00f,60}, {8,-0.16f,0.04f,0.00f,45}, {9,-0.14f,0.03f,0.00f,100}, {11,-0.14f,0.02f,0.00f,150}, {12,-0.14f,0.14f,0.00f,380}, {14,-0.14f,0.27f,0.00f,630}, {16,-0.14f,0.20f,0.00f,780}, {18,-0.14f,0.06f,0.00f,750}, {30,-0.14f,0.04f,0.00f,750}, {36,0.00f,0.00f,0.00f,830}},
    };

    // only the netherite spear uses this one: baton twirl, thrust, flip back
    private static final float[][] SPEAR = {
        {0,0,0,0,0,0,0,0}, {10,.35f,.25f,-.35f,85,-20,0,0}, {30,.40f,.28f,-.40f,85,0,-720,0},
        {38,.45f,.28f,-.62f,0,0,-720,70}, {44,.45f,.28f,-.35f,0,0,-720,70}, {52,.36f,.40f,-.35f,-85,30,-720,0},
        {62,.34f,.26f,-.30f,-85,0,-1080,0}, {72,0,0,0,0,0,-1080,0},
    };

    private static boolean canInspect(ItemStack s) {
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(Items.MACE) || s.is(Items.NETHERITE_SPEAR);
    }

    /** Name used to save each weapon's animation, e.g. diamond_sword or breach_mace. */
    private static String weaponId(ItemStack s) {
        if (s.is(Items.MACE)) {
            for (var enchantment : s.getEnchantments().keySet()) {
                if (enchantment.is(Enchantments.BREACH)) return "breach_mace";
                if (enchantment.is(Enchantments.DENSITY)) return "density_mace";
            }
        }
        return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
    }

    /** The animation chosen in the menu, or this weapon's default. */
    public static int styleFor(String id) {
        int fallback = id.equals("netherite_sword") ? 12 : id.equals("diamond_sword") ? 13 : id.endsWith("_axe") ? 8
                : id.equals("breach_mace") ? 10 : id.endsWith("mace") ? 9 : 0;
        return (int) Config.get("anim." + id, fallback) % NAMES.length;
    }

    private static float[][] keys() {
        if (strike != null) return strike;
        if (spinning.is(Items.NETHERITE_SPEAR)) return SPEAR;
        int i = styleFor(weaponId(spinning));
        return i < STYLES.length ? STYLES[i] : WEAPONS[i - STYLES.length];
    }

    private static float[] sample(float partial) {
        float[][] keys = keys();
        float end = keys[keys.length - 1][0];
        float time = Mth.clamp((age + partial) * Config.get("speed", 1), 0, end);
        int i = 0;
        while (i < keys.length - 2 && time > keys[i + 1][0]) i++;
        float[] a = keys[i], b = keys[i + 1];
        float t = Mth.clamp((time - a[0]) / (b[0] - a[0]), 0, 1);
        if (a.length != 5) t = t * t * (3 - 2 * t); // recorded moves already carry their timing
        float[] v = new float[9];
        for (int n = 1; n < a.length; n++) v[n] = a[n] + (b[n] - a[n]) * t;
        v[8] = Math.min(1, Math.min(time, end - time) / 8); // blend for size
        return v;
    }

    /** Where the hand is during a recorded move, easing in from the normal resting spot. */
    private static float[] grip(float[] v, int side) {
        float k = v[8];
        return new float[] {
            side * Mth.lerp(k, 0.631f, 0.28f + v[1]),
            Mth.lerp(k, -0.663f, -0.33f + v[2]),
            Mth.lerp(k, -0.774f, -0.75f + v[3]),
        };
    }

    private static void roll(PoseStack pose, float[] v, int side) {
        float[] g = grip(v, side);
        pose.translate(g[0], g[1], g[2]);
        pose.mulPose(Axis.ZP.rotationDegrees(side * (v[4] - 110)));
        pose.mulPose(Axis.YP.rotationDegrees(-side * 90 * v[8]));
        pose.translate(-side * 0.631f, 0.663f, 0.774f);
    }

    private static float twirl(float[] v) { return v[6] * Math.round(Config.get("spins", 1)) + v[7]; }

    public static void apply(PoseStack pose, ItemStack stack, float partial, int side) {
        if (holding() && stack.getItem() == spinning.getItem()) {
            roll(pose, comboPose(partial), side);
            return;
        }
        if (age < 0 || stack.getItem() != spinning.getItem()) return;
        float[] v = sample(partial);
        if (styleFor(weaponId(spinning)) >= 12) { // recorded moves: roll flat on screen around the hand
            roll(pose, v, side);
            return;
        }
        float size = 1 + (Config.get("size", 1) - 1) * v[8];
        float center = Config.get("center", 1), height = Config.get("height", 1), turn = Config.get("turn", 1);
        float px = side * 0.63f, py = -0.32f, pz = -0.65f; // middle of the sword
        if (styleFor(weaponId(spinning)) >= 11) { // these three turn around the handle end
            // Karambit turns around the end of the handle, like a finger ring
            px = side * 0.631f; py = -0.663f; pz = -0.774f;
        }
        pose.translate(px - side * v[1] * center, py + v[2] * height, pz + v[3]);
        pose.mulPose(Axis.ZP.rotationDegrees(side * v[5]));
        pose.mulPose(Axis.YP.rotationDegrees(side * v[4] * turn));
        pose.mulPose(Axis.XP.rotationDegrees(twirl(v)));
        pose.scale(size, size, size);
        pose.translate(-px, -py, -pz);
    }

    /** Draws your own vanilla arm under the handle during the handle-end spins. */
    public static void drawArm(PoseStack pose, SubmitNodeCollector collector, int light, AbstractClientPlayer player,
                               ItemStack stack, float partial, int side) {
        if ((age < 0 && !holding()) || stack.getItem() != spinning.getItem()) return;
        float x = side * 0.631f, y = -0.663f, z = -0.774f; // end of the handle
        if (holding()) {
            float[] g = grip(comboPose(partial), side);
            x = g[0]; y = g[1]; z = g[2];
        } else {
            int style = styleFor(weaponId(spinning));
            if (style < 11) return;
            float[] v = sample(partial);
            if (style >= 12) {
                float[] g = grip(v, side);
                v = new float[9];
                x = g[0]; y = g[1]; z = g[2];
            }
            float up = v[2];
            x -= side * v[1] * Config.get("center", 1); y += up * Config.get("height", 1); z += v[3];
        }
        AvatarRenderer<AbstractClientPlayer> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        Identifier skin = player.getSkin().body().texturePath();
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(-side * 0.1f, 0.995f, 0), new Vector3f(-side * 0.44f, 0.81f, -0.39f)));
        pose.scale(0.55f, 0.9f, 0.55f);
        pose.translate(side * 0.44f, -0.74f, 0); // put the end of the arm on the handle
        if (side > 0) renderer.renderRightHand(pose, collector, light, skin, false);
        else renderer.renderLeftHand(pose, collector, light, skin, false);
        pose.popPose();
    }

    public static void applyThirdPerson(PoseStack pose, ArmedEntityRenderState state, ItemStack stack, HumanoidArm arm) {
        Minecraft mc = Minecraft.getInstance();
        if ((age < 0 && !holding()) || mc.player == null || stack.getItem() != spinning.getItem() || arm != mc.player.getMainArm()) return;
        if (!(state instanceof AvatarRenderState avatar) || avatar.id != mc.player.getId()) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (holding()) {
            pose.translate(0, 0.25f, 0.03f);
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partial, lastAngle, angle) - 110));
            pose.translate(0, -0.25f, -0.03f);
            return;
        }
        float[] v = sample(partial);
        float size = 1 + (Config.get("size", 1) - 1) * v[8];
        float px = 0, py = 0.25f, pz = 0.03f; // middle of the sword in the hand
        pose.translate(px, py + v[2] * 0.5f * Config.get("height", 1), pz);
        pose.mulPose(Axis.YP.rotationDegrees(v[4] * Config.get("turn", 1)));
        pose.mulPose(Axis.XP.rotationDegrees(twirl(v)));
        pose.scale(size, size, size);
        pose.translate(-px, -py, -pz);
    }
}
