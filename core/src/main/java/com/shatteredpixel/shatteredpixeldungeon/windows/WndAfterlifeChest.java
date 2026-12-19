/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */

package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.Afterlife;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;

import java.io.IOException;
import java.util.Locale;

public final class WndAfterlifeChest {

	private WndAfterlifeChest() {}

	private static String text(String key, Object... args) {
		return Messages.get(WndAfterlifeChest.class, key, args);
	}

	private static ItemSprite icon() {
		return new ItemSprite(ItemSpriteSheet.EBONY_CHEST);
	}

	public static void open(Hero hero, Heap chest) {
		if (!atChest(hero, chest)) return;
		if (Dungeon.afterlife == null || !Dungeon.afterlife.canShip(Dungeon.depth, Dungeon.branch)) {
			GameScene.show(new WndTitledMessage(icon(), chest.title(), text("used")));
			return;
		}

		GameScene.show(new WndOptions(icon(), chest.title(), chest.info(), text("choose"), text("cancel")) {
			@Override
			protected void onSelect(int index) {
				if (index == 0) selectItem(hero, chest);
			}
		});
	}

	private static boolean atChest(Hero hero, Heap chest) {
		return Dungeon.hero == hero && hero.isAlive() && Dungeon.level != null
				&& Dungeon.level.heaps.get(chest.pos) == chest
				&& (hero.pos == chest.pos || Dungeon.level.adjacent(hero.pos, chest.pos));
	}

	private static boolean eligible(Hero hero, Item item) {
		return item != null && !item.isEquipped(hero) && hero.belongings.backpack.contains(item)
				&& Afterlife.grade(item) != null;
	}

	private static void selectItem(Hero hero, Heap chest) {
		if (!atChest(hero, chest)) return;
		GameScene.selectItem(new WndBag.ItemSelector() {
			@Override
			public Class<? extends Bag> preferredBag() {
				return Belongings.Backpack.class;
			}

			@Override
			public String textPrompt() {
				return text("choose");
			}

			@Override
			public boolean itemSelectable(Item item) {
				return eligible(hero, item);
			}

			@Override
			public void onSelect(Item item) {
				if (!atChest(hero, chest) || !eligible(hero, item)) return;
				Afterlife.Grade grade = Afterlife.grade(item);
				GameScene.show(new WndOptions(new ItemSprite(item), chest.title(),
						text("confirm", item.name(), text(grade.name().toLowerCase(Locale.ROOT))),
						text("send"), text("cancel")) {
					@Override
					protected void onSelect(int index) {
						if (index == 0) ship(hero, chest, item);
					}
				});
			}
		});
	}

	private static void ship(Hero hero, Heap chest, Item item) {
		Afterlife.Expedition expedition = Dungeon.afterlife;
		if (!atChest(hero, chest) || !eligible(hero, item) || expedition == null
				|| !expedition.canShip(Dungeon.depth, Dungeon.branch)) return;

		Afterlife.Grade grade = Afterlife.grade(item);
		if (item.detach(hero.belongings.backpack) == null) return;
		expedition.ship(Dungeon.depth, grade);
		try {
			Dungeon.saveAll();
		} catch (IOException e) {
			ShatteredPixelDungeon.reportException(e);
		}
		if (expedition.hasPendingDelivery()) {
			GLog.w(text("pending"));
		} else {
			GLog.p(text("sent"));
		}
	}
}
