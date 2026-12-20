package xyz.revampes.Revamp.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.revampes.Revamp.mixin.accessor.ItemInHandRendererAccessor;
import xyz.revampes.Revamp.modules.impl.render.blockanimation.BlockAnimation;
import xyz.revampes.Revamp.utility.BlockAnimationUtils;

/**
 * First person half of the block animation.
 *
 * <p>{@code FirstPersonHandsAndItemsRenderer#submitArmWithItem} is 26.3's
 * {@code ItemRenderer#renderItemInFirstPerson} (renamed from {@code ItemInHandRenderer}
 * in 26.2 and reworked into a submit-based renderer). When the local player blocks
 * with a sword we reproduce the pre-1.9 branch with the sword instead of a shield:
 *
 * <pre>
 *   applyItemArmTransform(poseStack, arm, equipProgress);  // 1.8.9 transformFirstPersonItem(...)
 *   applyItemArmAttackTransform(poseStack, arm, swing);    // the 1.7 block hit swing
 *   transformSwordBlockingPosition(poseStack, arm);        // 1.8.9 doBlockTransformations()
 *   itemStackRenderState.submit(...)                       // 1.8.9 renderItem(FIRST_PERSON)
 * </pre>
 *
 * <p>1.7 passed the live swing progress into the blocking pose, so hitting while
 * holding right click made the sword swing. 1.8 froze the pose by passing 0.0F.
 *
 * <p>26.3 removed {@code renderItem}: the hand render state now carries a pre-built
 * {@link ItemStackRenderState} which is submitted as a node instead of drawn directly.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Inject(
            method = "submitArmWithItem(Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void revampes$renderBlockingSword(
            PlayerRenderState playerRenderState,
            FirstPersonHandsAndItemsRenderState handRenderState,
            float frameInterp,
            float xRot,
            InteractionHand hand,
            float attack,
            ItemStack itemStack,
            float inverseArmHeight,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            int lightCoords,
            CallbackInfo ci
    ) {
        // The render state carries the player entity; the block animation still reasons
        // about the live player, which is the local player here.
        net.minecraft.world.entity.player.Player player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null || !BlockAnimation.shouldRenderFirstPersonBlock(player, hand, itemStack)) return;

        HumanoidArm arm = BlockAnimationUtils.getArm(player, hand);
        boolean rightArm = arm == HumanoidArm.RIGHT;

        ItemStackRenderState renderState = rightArm
                ? handRenderState.mainHandRenderState
                : handRenderState.offHandRenderState;

        poseStack.pushPose();
        ((ItemInHandRendererAccessor) this).revampes$applyItemArmTransform(poseStack, arm, inverseArmHeight);
        ((ItemInHandRendererAccessor) this).revampes$applyItemArmAttackTransform(poseStack, arm, attack);
        BlockAnimationUtils.applyFirstPersonBlockTransform(poseStack, arm);
        if (renderState != null && !renderState.isEmpty()) {
            renderState.submit(poseStack, submitNodeCollector, lightCoords, 0, 0);
        }
        poseStack.popPose();

        ci.cancel();
    }
}
