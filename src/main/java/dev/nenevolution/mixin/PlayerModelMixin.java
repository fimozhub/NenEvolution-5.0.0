package dev.nenevolution.mixin;

import dev.nenevolution.client.Poses;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game offers no event for posing the player's body, so the poses are added after its animation. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void nenevolution$pose(LivingEntity entity, float limbSwing, float limbSwingAmount, float age,
                                   float headYaw, float headPitch, CallbackInfo info) {
        if (entity instanceof AbstractClientPlayer player) {
            Poses.player((PlayerModel<?>) (Object) this, player, limbSwingAmount, age);
        }
    }
}
