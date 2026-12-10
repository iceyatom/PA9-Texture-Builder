package com.yourname.texturebuilder.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.yourname.texturebuilder.gui.InventoryConfigButtonHost;

import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;

/**
 * Creation hook for the player inventory's TextureBuilder button (FR-05/FR-06).
 *
 * <p>Up to 26.3 {@code InventoryScreen} declared its own {@code init()}, and
 * {@code InventoryScreenMixin} injected at its TAIL. In 26.4 that override is gone (the creative
 * redirect moved out of it), so {@code InventoryScreen} runs {@code AbstractRecipeBookScreen.init()}
 * directly. Its TAIL is the same moment as before: after {@code super.init()}, the recipe book
 * setup and {@code updateScreenPositions()} have set the final {@code leftPos}. Verified against
 * the 26.4 bytecode.
 *
 * <p>Only screens that carry {@link InventoryConfigButtonHost} (i.e. {@code InventoryScreen}) react;
 * furnace, crafting table and other recipe book screens are untouched. Purely additive: nothing
 * vanilla does is cancelled or changed.
 */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class AbstractRecipeBookScreenMixin {

	@Inject(method = "init", at = @At("TAIL"))
	private void texturebuilder$afterInit(CallbackInfo ci) {
		if ((Object) this instanceof InventoryConfigButtonHost host) {
			host.texturebuilder$addConfigButton();
		}
	}
}
