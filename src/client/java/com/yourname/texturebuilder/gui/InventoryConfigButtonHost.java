package com.yourname.texturebuilder.gui;

/**
 * Implemented on {@code InventoryScreen} by {@code InventoryScreenMixin}, so
 * {@code AbstractRecipeBookScreenMixin} can ask it to add the TextureBuilder button.
 *
 * <p>Needed since 26.4: {@code InventoryScreen} no longer declares its own {@code init()} (it
 * inherits {@code AbstractRecipeBookScreen.init()}), so the creation hook has to sit on that
 * superclass. This interface lives outside the mixin package because Mixin forbids normal code
 * from referencing classes inside it.
 */
public interface InventoryConfigButtonHost {
	/** Creates the button and positions it. Called once at the end of each {@code init()}. */
	void texturebuilder$addConfigButton();
}
