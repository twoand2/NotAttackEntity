package com.twotwo.notattackentity;

import com.twotwo.notattackentity.common.GuardLogic;
import com.twotwo.notattackentity.core.ProtectList;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;

// ===== 버전별 코드 (1.18.2 Fabric): 이벤트 연결만 =====
// 피해 무효는 1.18.2 Fabric API에 ALLOW_DAMAGE가 없어서 mixin/LivingEntityHurtMixin이 맡는다.
public class NotAttackEntityFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ProtectList.load(FabricLoader.getInstance().getConfigDir());
        KeyBindingHelper.registerKeyBinding(GuardLogic.TOGGLE_KEY);
        ClientTickEvents.END_CLIENT_TICK.register(GuardLogic::onTick);
        // FAIL = 서버로 공격을 보내지 않음
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                level.isClientSide && GuardLogic.blockAttack(Minecraft.getInstance(), entity)
                        ? InteractionResult.FAIL : InteractionResult.PASS);
    }
}
