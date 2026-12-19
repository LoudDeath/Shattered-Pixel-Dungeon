// SPDX-License-Identifier: GPL-3.0-or-later
package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.shatteredpixel.shatteredpixeldungeon.Badges.Badge;
import com.shatteredpixel.shatteredpixeldungeon.Badges.BadgeType;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Export {
	private static String field(Properties p, String id, String suffix) {
		String text = p.getProperty("badges$badge." + id + "." + suffix);
		if (text == null || text.isBlank() || text.contains("\n")) throw new IllegalStateException(id);
		return text.contains(";") || text.contains("\"") ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
	}

	public static void main(String[] args) throws Exception {
		Path root = Path.of(args[0]);
		Path icons = Files.createDirectories(root.resolve("icons"));
		BufferedImage atlas = ImageIO.read(Export.class.getResource("/interfaces/badges.png"));
		for (String locale : List.of("ru_RU", "en_US")) {
			Properties p = new Properties();
			String path = "/messages/misc/misc" + (locale.startsWith("ru") ? "_ru" : "") + ".properties";
			try (var in = new InputStreamReader(Export.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
				p.load(in);
			}
			List<String> rows = new ArrayList<>();
			rows.add("id;name;descr;picture;picture_locked;priority;is_published;is_hidden;is_hidden_until_get;max_progress;rareness;apiname;locale");
			Set<String> ids = new HashSet<>();
			for (Badge badge : Badge.values()) {
				if (badge.type == BadgeType.HIDDEN) continue;
				String id = VkAchievements.apiName(badge);
				if (!ids.add(id) || !id.matches("[a-z0-9_]+")) throw new IllegalStateException(id);
				boolean spoiler = id.startsWith("boss_challenge_") || id.equals("taking_the_mick") || id.equals("pacifist_ascent");
				rows.add(";" + field(p,id,"title") + ";" + field(p,id,"desc") + ";;;" + rows.size()
						+ ";0;" + (spoiler ? 1 : 0) + ";0;0;C;" + id + ";" + locale);
				if (locale.startsWith("ru")) {
					int cols = atlas.getWidth()/16;
					int x = badge.image % cols * 16, y = badge.image / cols * 16;
					BufferedImage icon = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
					boolean visible = false;
					for (int i=0; i<128; i++) for (int j=0; j<128; j++) {
						int pixel = atlas.getRGB(x+i/8, y+j/8);
						visible |= (pixel >>> 24) != 0;
						icon.setRGB(i, j, pixel);
					}
					if (!visible) throw new IllegalStateException("Empty sprite " + id);
					ImageIO.write(icon, "png", icons.resolve(id + ".png").toFile());
				}
			}
			Files.write(root.resolve("achievements-" + locale + ".csv"), rows);
			System.out.println(locale + ": " + ids.size() + " badges");
		}
	}
}
