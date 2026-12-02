/*
 *	MCreator note: This file will be REGENERATED on each build.
 */
package net.luderspieler.dnd.init;

import org.lwjgl.glfw.GLFW;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;

import net.luderspieler.dnd.network.OpenDebugGUIMessage;
import net.luderspieler.dnd.network.CharacterSheetMessage;
import net.luderspieler.dnd.network.CastSpellMessage;
import net.luderspieler.dnd.network.AbilitiesMessage;

@EventBusSubscriber(Dist.CLIENT)
public class DndModKeyMappings {
	public static final KeyMapping CAST_SPELL = new KeyMapping("key.dnd.cast_spell", GLFW.GLFW_KEY_F, "key.categories.gameplay") {
		private boolean isDownOld = false;

		@Override
		public void setDown(boolean isDown) {
			super.setDown(isDown);
			if (isDownOld != isDown && isDown) {
				ClientPacketDistributor.sendToServer(new CastSpellMessage(0, 0));
				CastSpellMessage.pressAction(Minecraft.getInstance().player, 0, 0);
			}
			isDownOld = isDown;
		}
	};
	public static final KeyMapping CHARACTER_SHEET = new KeyMapping("key.dnd.character_sheet", GLFW.GLFW_KEY_R, "key.categories.misc") {
		private boolean isDownOld = false;

		@Override
		public void setDown(boolean isDown) {
			super.setDown(isDown);
			if (isDownOld != isDown && isDown) {
				ClientPacketDistributor.sendToServer(new CharacterSheetMessage(0, 0));
				CharacterSheetMessage.pressAction(Minecraft.getInstance().player, 0, 0);
			}
			isDownOld = isDown;
		}
	};
	public static final KeyMapping ABILITIES = new KeyMapping("key.dnd.abilities", GLFW.GLFW_KEY_C, "key.categories.gameplay") {
		private boolean isDownOld = false;

		@Override
		public void setDown(boolean isDown) {
			super.setDown(isDown);
			if (isDownOld != isDown && isDown) {
				ClientPacketDistributor.sendToServer(new AbilitiesMessage(0, 0));
				AbilitiesMessage.pressAction(Minecraft.getInstance().player, 0, 0);
			}
			isDownOld = isDown;
		}
	};
	public static final KeyMapping OPEN_DEBUG_GUI = new KeyMapping("key.dnd.open_debug_gui", GLFW.GLFW_KEY_END, "key.categories.creative") {
		private boolean isDownOld = false;

		@Override
		public void setDown(boolean isDown) {
			super.setDown(isDown);
			if (isDownOld != isDown && isDown) {
				ClientPacketDistributor.sendToServer(new OpenDebugGUIMessage(0, 0));
				OpenDebugGUIMessage.pressAction(Minecraft.getInstance().player, 0, 0);
			}
			isDownOld = isDown;
		}
	};
	public static final KeyMapping QUICK_SPELL = new KeyMapping("key.dnd.quick_spell", GLFW.GLFW_KEY_Y, "key.categories.gameplay");
	public static final KeyMapping QUICK_ABILITY = new KeyMapping("key.dnd.quick_ability", GLFW.GLFW_KEY_X, "key.categories.gameplay");

	@SubscribeEvent
	public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
		event.register(CAST_SPELL);
		event.register(CHARACTER_SHEET);
		event.register(ABILITIES);
		event.register(OPEN_DEBUG_GUI);
		event.register(QUICK_SPELL);
		event.register(QUICK_ABILITY);
	}

	@EventBusSubscriber(Dist.CLIENT)
	public static class KeyEventListener {
		@SubscribeEvent
		public static void onClientTick(ClientTickEvent.Post event) {
			if (Minecraft.getInstance().screen == null) {
				CAST_SPELL.consumeClick();
				CHARACTER_SHEET.consumeClick();
				ABILITIES.consumeClick();
				OPEN_DEBUG_GUI.consumeClick();
			}
		}
	}
}