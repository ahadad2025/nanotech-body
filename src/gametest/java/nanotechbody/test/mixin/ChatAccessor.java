package nanotechbody.test.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The chat's messages, newest first (for tests that count what was said). */
@Mixin(ChatComponent.class)
public interface ChatAccessor {
	@Accessor("allMessages")
	List<GuiMessage> nanotech$getAllMessages();
}
