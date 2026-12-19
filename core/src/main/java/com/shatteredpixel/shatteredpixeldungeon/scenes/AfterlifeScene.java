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

package com.shatteredpixel.shatteredpixeldungeon.scenes;

import com.shatteredpixel.shatteredpixeldungeon.Afterlife;
import com.shatteredpixel.shatteredpixeldungeon.Afterlife.Grade;
import com.shatteredpixel.shatteredpixeldungeon.Afterlife.Station;
import com.shatteredpixel.shatteredpixeldungeon.Afterlife.Supply;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.ui.ExitButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTextInput;
import com.watabou.input.KeyEvent;
import com.watabou.noosa.Camera;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.audio.Music;
import com.watabou.utils.RectF;
import com.watabou.utils.Signal;

import java.io.IOException;
import java.util.Locale;

public class AfterlifeScene extends PixelScene {

	private static final int HEADER_HEIGHT = 25;
	private static final int FOOTER_HEIGHT = 21;

	private Afterlife.Profile profile;
	private float center;
	private RenderedTextBlock balance;
	private AfterlifeMap grounds;
	private final Signal.Listener<KeyEvent> movementKeys = this::onMovementKey;

	public static void afterRun() {
		GamesInProgress.selectedClass = Dungeon.hero.heroClass;
		GamesInProgress.curSlot = GamesInProgress.firstEmpty();
		ShatteredPixelDungeon.switchScene(AfterlifeScene.class);
	}

	@Override
	public void create() {
		super.create();
		Music.INSTANCE.playTracks(new String[]{Assets.Music.THEME_2, Assets.Music.THEME_1},
				new float[]{1, 1}, false);

		float width = Camera.main.width;
		float height = Camera.main.height;
		add(new ColorBlock(width, height, 0xFF17191C));

		RectF insets = getCommonInsets();
		center = (width + insets.left - insets.right) / 2;
		float availableWidth = width - insets.left - insets.right - 4;
		float availableHeight = height - insets.top - insets.bottom;
		float scale = Math.min(availableWidth / AfterlifeMap.WIDTH,
				(availableHeight - HEADER_HEIGHT - FOOTER_HEIGHT) / AfterlifeMap.HEIGHT);
		scale = Math.max(0.5f, (float) Math.floor(scale * Camera.main.zoom) / Camera.main.zoom);
		float groundsHeight = AfterlifeMap.HEIGHT * scale;
		float groundsWidth = AfterlifeMap.WIDTH * scale;
		float top = insets.top + Math.max(0, (availableHeight - HEADER_HEIGHT - FOOTER_HEIGHT - groundsHeight) / 2);
		float left = align(center - groundsWidth / 2);
		float groundsTop = align(top + HEADER_HEIGHT);

		RenderedTextBlock title = renderTextBlock(text("title"), 11);
		title.hardlight(Window.TITLE_COLOR);
		title.setPos(align(center - title.width() / 2), align(top));
		add(title);

		HeroClass heroClass = GamesInProgress.selectedClass;
		grounds = new AfterlifeMap(left, groundsTop, scale, heroClass == null ? HeroClass.WARRIOR : heroClass, this::interact);
		add(grounds);
		KeyEvent.addKeyListener(movementKeys);

		balance = renderTextBlock(7);
		balance.setPos(center, groundsTop - 10);
		add(balance);
		reload();

		StyledButton descend = new StyledButton(Chrome.Type.GREY_BUTTON_TR, text("descend"), 8) {
			@Override
			protected void onClick() {
				if (GamesInProgress.curSlot < 1 || GamesInProgress.check(GamesInProgress.curSlot) != null) {
					GamesInProgress.curSlot = GamesInProgress.firstEmpty();
				}
				if (GamesInProgress.curSlot < 1) {
					ShatteredPixelDungeon.switchScene(StartScene.class);
				} else {
					ShatteredPixelDungeon.switchScene(HeroSelectScene.class);
				}
			}
		};
		descend.icon(Icons.ENTER.get());
		descend.setRect(align(center - 64), groundsTop + groundsHeight + 3, 128, 18);
		add(descend);

		ExitButton exit = new ExitButton() {
			@Override
			protected void onClick() {
				AfterlifeScene.this.onBackPressed();
			}
		};
		exit.setPos(width - insets.right - exit.width(), insets.top);
		add(exit);
		fadeIn();
	}

	private boolean onMovementKey(KeyEvent event) {
		for (Gizmo member : members) {
			if (member instanceof Window && member.exists) return false;
		}
		return grounds.handleKey(event);
	}

	private void interact(char target) {
		if (profile == null) return;
		if (target == 'G') {
			openGrave();
		} else {
			openStation(Station.values()[target - '1']);
		}
	}

	private void openGrave() {
		add(new WndTextInput(text("grave"), text("nickname_prompt"), profile.nickname(),
				Afterlife.NICKNAME_LENGTH, false, text("engrave"), text("cancel")) {
			@Override
			public void onSelect(boolean positive, String nickname) {
				if (!positive) return;
				try {
					if (Afterlife.rename(nickname)) {
						reload();
					} else {
						AfterlifeScene.this.add(new WndMessage(text("nickname_empty")));
					}
				} catch (IOException e) {
					showError(e);
				}
			}
		});
	}

	@Override
	public void destroy() {
		KeyEvent.removeKeyListener(movementKeys);
		super.destroy();
	}
	private void openStation(Station station) {
		if (profile == null) return;
		String name = key(station);
		int rank = profile.rank(station);
		String details = station == Station.SUPPLIES
				? text("supplies_desc", rank, station.maxRank(), Supply.RATION.itemName(), Supply.FLOCK.itemName())
				: text(name + "_desc", rank, station.maxRank());
		if (rank < station.maxRank() && station != Station.HALL && rank >= profile.rank(Station.HALL)) {
			details += "\n\n" + text("need_hall", rank + 1);
		}

		String upgrade = rank == station.maxRank() ? text("max_rank") : text("upgrade", profile.nextCost(station));
		String action = station == Station.TOOLS ? text("salvage")
				: station == Station.SUPPLIES ? text("select_supply") : text("close");
		add(new WndOptions(text(name), details, upgrade, action) {
			@Override
			protected boolean enabled(int index) {
				return index != 0 || profile.canUpgrade(station);
			}

			@Override
			protected void onSelect(int index) {
				if (index == 0) {
					try {
						Afterlife.upgrade(station);
						reload();
						openStation(station);
					} catch (IOException e) {
						showError(e);
					}
				} else if (station == Station.TOOLS) {
					openCargo();
				} else if (station == Station.SUPPLIES) {
					openSupplies();
				}
			}
		});
	}

	private void openCargo() {
		Grade[] grades = Grade.values();
		String[] options = new String[grades.length];
		for (Grade grade : grades) {
			options[grade.ordinal()] = text("cargo_row", text(key(grade)), profile.cargo(grade), profile.salvageValue(grade));
		}
		add(new WndOptions(text("salvage"), text("cargo_desc"), options) {
			@Override
			protected boolean enabled(int index) {
				return profile.cargo(grades[index]) > 0;
			}

			@Override
			protected void onSelect(int index) {
				try {
					Afterlife.salvage(grades[index]);
					reload();
					if (profile != null) openCargo();
				} catch (IOException e) {
					showError(e);
				}
			}
		});
	}

	private void openSupplies() {
		Supply[] supplies = Supply.values();
		String[] options = new String[supplies.length];
		for (Supply supply : supplies) {
			String name = supply == Supply.NONE ? text("none") : Messages.capitalize(supply.itemName());
			options[supply.ordinal()] = profile.supply() == supply ? text("selected", name) : name;
		}
		add(new WndOptions(text("supplies"), text("supply_desc"), options) {
			@Override
			protected boolean enabled(int index) {
				return profile.canSelect(supplies[index]);
			}

			@Override
			protected void onSelect(int index) {
				try {
					Afterlife.select(supplies[index]);
					reload();
				} catch (IOException e) {
					showError(e);
				}
			}
		});
	}

	private void reload() {
		try {
			profile = Afterlife.load();
			int parcels = 0;
			for (Grade grade : Grade.values()) parcels += profile.cargo(grade);
			balance.text(text("balance", profile.essence(), parcels));
		} catch (IOException e) {
			profile = null;
			balance.text(text("unavailable"));
			showError(e);
		}
		balance.setPos(align(center - balance.width() / 2), balance.top());
		grounds.setNickname(profile == null ? "" : profile.nickname());
	}

	private void showError(IOException error) {
		ShatteredPixelDungeon.reportException(error);
		add(new WndMessage(text("unavailable")));
	}

	@Override
	protected void onBackPressed() {
		ShatteredPixelDungeon.switchNoFade(GamesInProgress.checkAll().isEmpty() ? TitleScene.class : StartScene.class);
	}

	private static String key(Enum<?> value) {
		return value.name().toLowerCase(Locale.ROOT);
	}

	private static String text(String key, Object... args) {
		return Messages.get(AfterlifeScene.class, key, args);
	}
}
