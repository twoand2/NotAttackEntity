package com.twotwo.notattackentity.mixin;

import com.twotwo.notattackentity.common.GuardLogic;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.18.2 Fabric API엔 ServerLivingEntityEvents.ALLOW_DAMAGE가 없어서(1.19 무렵 추가) 직접 끼어든다.
 * 싱글·내가 연 LAN의 내장 서버: 내가 주체인 피해(휩쓸기·화살·스킬 등)를 무효. 다른 버전의 ALLOW_DAMAGE와 같은 동작.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtMixin {
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void notattackentity$cancelOwnDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.level.isClientSide && GuardLogic.shouldCancelDamage(source.getEntity(), self)) {
            cir.setReturnValue(false);
        }
    }
}
