package com.twotwo.notattackentity.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.twotwo.notattackentity.common.GuardLogic;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric(바닐라 방식)은 키 하나에 기능 하나만 신호를 받는다.
 * 보호 키가 그 자리를 차지하면 같은 키를 쓰는 다른 모드가 죽으므로, 겹치면 자리를 항상 다른 모드에 양보한다.
 * (보호 키 자체는 KeyboardHandlerMixin이 키보드에서 직접 받으므로 자리가 없어도 작동한다.)
 * NeoForge·Forge는 한 키에 여러 기능이 다 신호를 받아서 이 파일이 필요 없다.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Shadow @Final private static Map<String, KeyMapping> ALL;
    @Shadow @Final private static Map<InputConstants.Key, KeyMapping> MAP;

    @Inject(method = "resetMapping", at = @At("TAIL"))
    private static void notattackentity$yieldSharedKey(CallbackInfo ci) {
        KeyMapping ours = GuardLogic.TOGGLE_KEY;
        if (MAP.get(InputConstants.getKey(ours.saveString())) != ours) return;
        for (KeyMapping other : ALL.values()) {
            if (other != ours && other.same(ours)) {
                MAP.put(InputConstants.getKey(ours.saveString()), other);
                return;
            }
        }
    }
}
