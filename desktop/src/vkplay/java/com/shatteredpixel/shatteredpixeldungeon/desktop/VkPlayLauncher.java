// SPDX-License-Identifier: GPL-3.0-or-later
package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.sun.jna.Native;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class VkPlayLauncher extends DesktopLauncher {
	private final VkAchievements achievements = new VkAchievements();

	public static void main(String[] args) {
		VkPlayLauncher launcher = new VkPlayLauncher();
		for (String arg : args) {
			if (arg.equalsIgnoreCase("-my_ui_locale_arg=ru-RU")) Locale.setDefault(Locale.forLanguageTag("ru-RU"));
			if (arg.equalsIgnoreCase("-my_ui_locale_arg=en-US")) Locale.setDefault(Locale.US);
		}
		try (VkAchievements service = launcher.achievements) {
			Badges.platform = service;
			TitleScene.footerFactory = VkPlayCards::new;
			launcher.connect(args);
			launcher.launch(args);
		}
	}

	private static boolean provided(String[] args, String prefix) {
		for (String arg : args) if (arg.startsWith(prefix) && arg.length() > prefix.length()) return true;
		return false;
	}

	private void connect(String[] args) {
		// The emulator reads credentials from Game Center itself. Never persist or log them.
		if (!provided(args, "--sz_pers_id=") || !provided(args, "--sz_token=")) return;
		try {
			Path root = Path.of(System.getProperty("jpackage.app-path")).getParent();
			Path dll = root.resolve("steam_api64.dll");
			int appId = Integer.parseInt(Files.readString(root.resolve("steam_appid.txt")).trim());
			if (appId <= 0 || appId > 0xffffff || !Files.isRegularFile(dll)) return;
			achievements.start(Native.load(dll.toString(), VkSdk.class), appId);
		} catch (IOException | RuntimeException | LinkageError unavailable) {
			achievements.close();
		}
	}

	@Override String profile() {
		return achievements.profile();
	}

	@Override ShatteredPixelDungeon game() {
		return new ShatteredPixelDungeon(new DesktopPlatformSupport()) {
			@Override public void create() {
				super.create();
				Badges.loadGlobal();
			}

			@Override public void render() {
				super.render();
				achievements.frame(System.nanoTime() / 1_000_000L);
			}
		};
	}
}
