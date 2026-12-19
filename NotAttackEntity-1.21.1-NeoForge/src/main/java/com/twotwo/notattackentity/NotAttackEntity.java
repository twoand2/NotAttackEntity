package com.twotwo.notattackentity;

import com.twotwo.notattackentity.common.GuardLogic;
import com.twotwo.notattackentity.core.Keys;
import com.twotwo.notattackentity.core.ProtectList;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

// ===== 버전별 코드 (1.21.1 NeoForge): 이벤트 연결만 =====
@Mod(value = Keys.MOD_ID, dist = Dist.CLIENT)
public class NotAttackEntity {
    public NotAttackEntity(IEventBus modBus) {
        ProtectList.load(FMLPaths.CONFIGDIR.get());
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(GuardLogic.TOGGLE_KEY));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> GuardLogic.onTick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            if (e.isAttack() && GuardLogic.blockAttack(mc, GuardLogic.target(mc))) {
                e.setCanceled(true);
                e.setSwingHand(false);
            }
        });
        // 싱글·내가 연 LAN의 내장 서버: 내가 주체인 피해(휩쓸기·화살·스킬 등)를 무효
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, e -> {
            if (GuardLogic.shouldCancelDamage(e.getSource().getEntity(), e.getEntity())) e.setCanceled(true);
        });
    }
}
