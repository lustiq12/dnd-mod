package net.luderspieler.dnd.companion;

import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber
public class CompanionEvents {

    // Companions never attack players
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (CompanionHelper.isCompanion(event.getEntity()) && event.getNewAboutToBeSetTarget() instanceof Player) {
            event.setNewAboutToBeSetTarget(null);
        }
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Husk husk) || husk.level().isClientSide()) return;
        if (husk.tickCount % 10 != 0 || !CompanionHelper.isCompanion(husk)) return;
        CompanionHelper.tick(husk);
    }
}