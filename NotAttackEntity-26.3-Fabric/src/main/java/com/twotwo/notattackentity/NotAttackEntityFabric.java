package com.twotwo.notattackentity;

import com.twotwo.notattackentity.common.GuardLogic;
import com.twotwo.notattackentity.core.ProtectList;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;

// ===== 버전별 코드 (26.x Fabric): 이벤트 연결만 =====
// 26.x 바닐라는 같은 키의 기능 모두에게 신호를 줘서, 1.21.1 이하 Fabric의 자리 양보 Mixin(KeyMappingMixin)이 필요 없다.
public class NotAttackEntityFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ProtectList.load(FabricLoader.getInstance().getConfigDir());
        KeyMappingHelper.registerKeyMapping(GuardLogic.TOGGLE_KEY);
        ClientTickEvents.END_CLIENT_TICK.register(GuardLogic::onTick);
        // FAIL = 서버로 공격을 보내지 않음
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                level.isClientSide() && GuardLogic.blockAttack(Minecraft.getInstance(), entity)
                        ? InteractionResult.FAIL : InteractionResult.PASS);
        // 싱글·내가 연 LAN의 내장 서버: 내가 주체인 피해(휩쓸기·화살·스킬 등)를 무효 (false = 피해 안 받음)
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !GuardLogic.shouldCancelDamage(source.getEntity(), entity));
    }
}
