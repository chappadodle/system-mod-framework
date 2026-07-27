package com.example.thesystem.mixin.client;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes {@code GameRenderer}'s package-private {@code loadEffect}/{@code postEffect} so
 * {@link com.example.thesystem.client.hud.BlurEffect} can drive the same
 * {@code shaders/post/blur.json} PostChain vanilla itself already ships and uses for spectator
 * effects (e.g. looking through a Creeper), instead of authoring untested custom GLSL that can't
 * be visually verified in this headless environment.
 */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
	@Invoker("loadEffect")
	void thesystem$loadEffect(ResourceLocation effectLocation);

	@Accessor("postEffect")
	PostChain thesystem$getPostEffect();

	@Accessor("postEffect")
	void thesystem$setPostEffect(PostChain postChain);
}
