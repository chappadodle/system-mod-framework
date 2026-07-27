package com.example.thesystem.client;

import com.example.thesystem.network.ModNetworking;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * One-time modal class-selection screen. A standard modal {@code Screen} is fine here — this is
 * a one-time setup flow on first join, not the in-play stats overlay (which deliberately never
 * uses {@code Screen} at all, see the HUD milestone).
 */
public class ClassPickerScreen extends Screen {
	public record ClassOption(String id, String name, String description) {
	}

	private static final int BUTTON_WIDTH = 220;
	private static final int BUTTON_HEIGHT = 20;
	private static final int SPACING = 26;

	private final List<ClassOption> options;

	public ClassPickerScreen(List<ClassOption> options) {
		super(Component.literal("Choose your class"));
		this.options = options;
	}

	@Override
	protected void init() {
		int startY = this.height / 2 - (options.size() * SPACING) / 2;

		for (int i = 0; i < options.size(); i++) {
			ClassOption option = options.get(i);
			int y = startY + i * SPACING;
			this.addRenderableWidget(Button.builder(Component.literal(option.name()), button -> chooseClass(option))
					.bounds(this.width / 2 - BUTTON_WIDTH / 2, y, BUTTON_WIDTH, BUTTON_HEIGHT)
					.build());
		}
	}

	private void chooseClass(ClassOption option) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		buf.writeUtf(option.id());
		ClientPlayNetworking.send(ModNetworking.CHOOSE_CLASS, buf);
		this.minecraft.setScreen(null);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		this.renderBackground(graphics);
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 20, 0xFFFFFF);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
