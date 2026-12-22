package com.skyledger.ui;

import org.junit.jupiter.api.Test;

/**
 * Regression test for the startup crash "Components not bound yet": ItemIcons is loaded early (from
 * SkyLedgerApp.create), before Minecraft binds item components, so loading the class must not create an ItemStack.
 * Initialising the class here, with no Minecraft bootstrap, throws ExceptionInInitializerError if it does.
 * Skipped silently when Minecraft is not on the test classpath.
 */
class ItemIconsInitTest {

	@Test
	void loadingTheClassDoesNotCreateItemStacks() throws Exception {
		try {
			Class.forName("net.minecraft.world.item.ItemStack", false, getClass().getClassLoader());
		} catch (ClassNotFoundException e) {
			return;
		}
		Class.forName("com.skyledger.ui.ItemIcons", true, getClass().getClassLoader());
	}
}
