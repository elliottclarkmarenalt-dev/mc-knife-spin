package swordspin.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import swordspin.SwordSpin;

@Mixin(ItemInHandRenderer.class)
public class HandMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void swordspin$start(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand,
                                 float swing, ItemStack stack, float equip, PoseStack pose,
                                 SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.pushPose();
        if (hand != InteractionHand.MAIN_HAND) return;
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        SwordSpin.drawArm(pose, collector, light, player, stack, partial, side);
        SwordSpin.apply(pose, stack, partial, side);
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void swordspin$end(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand,
                               float swing, ItemStack stack, float equip, PoseStack pose,
                               SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
