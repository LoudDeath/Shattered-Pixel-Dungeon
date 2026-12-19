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

import com.shatteredpixel.shatteredpixeldungeon.Afterlife.Station;
import com.shatteredpixel.shatteredpixeldungeon.SPDAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.sprites.HeroSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.input.GameAction;
import com.watabou.input.KeyBindings;
import com.watabou.input.KeyEvent;
import com.watabou.input.PointerEvent;
import com.watabou.noosa.Camera;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import com.watabou.noosa.MovieClip;
import com.watabou.noosa.PointerArea;
import com.watabou.utils.PointF;
import com.watabou.utils.SparseArray;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;

final class AfterlifeMap extends Group {

	interface Interaction {
		void activate(char target);
	}

	private static final int COLUMNS = 8;
	private static final int ROWS = 7;
	private static final int TILE = 16;
	static final int WIDTH = COLUMNS * TILE;
	static final int HEIGHT = ROWS * TILE;

	private static final String[] YARD = {
			"########",
			"#######.",
			"#######.",
			".##D###.",
			"........",
			"......G.",
			"........"
	};
	private static final String[] HOUSE = {
			"########",
			"#......#",
			"#1....2#",
			"#......#",
			"#3....4#",
			"#......#",
			"###D####"
	};
	private static final int[] STEP_X = {0, 1, 0, -1};
	private static final int[] STEP_Y = {-1, 0, 1, 0};
	private static final int YARD_STEP = 4 * COLUMNS + 3;
	private static final int HOUSE_STEP = 5 * COLUMNS + 3;
	private static final float STEP_TIME = 0.125f;

	private final float left;
	private final float top;
	private final float mapScale;
	private final HeroClass heroClass;
	private final Interaction interact;
	private final ArrayDeque<Integer> route = new ArrayDeque<>();
	private final SparseArray<RenderedTextBlock> stationLabels = new SparseArray<>();
	private boolean inside;
	private String nickname = "";
	private int cell;
	private int nextCell = -1;
	private int interactTarget = -1;
	private float progress;
	private int heldKey;
	private int heldX;
	private int heldY;

	private MovieClip hero;
	private MovieClip.Animation idle;
	private MovieClip.Animation walk;
	private ColorBlock plaque;
	private RenderedTextBlock inscription;

	AfterlifeMap(float left, float top, float scale, HeroClass heroClass, Interaction interact) {
		this.left = left;
		this.top = top;
		this.mapScale = scale;
		this.heroClass = heroClass;
		this.interact = interact;
		showArea(false, 6 * COLUMNS + 3);
	}

	private void showArea(boolean inside, int start) {
		for (Gizmo member : members.toArray(new Gizmo[0])) {
			if (member != null) member.destroy();
		}
		clear();
		this.inside = inside;
		cell = start;
		nextCell = interactTarget = -1;
		route.clear();
		stationLabels.clear();
		add(new AfterlifeScenery(left, top, mapScale, inside));

		hero = new MovieClip(heroClass.spritesheet());
		hero.scale.set(mapScale);
		idle = new MovieClip.Animation(1, true).frames(HeroSprite.unarmoredFrames(), 0, 0, 0, 1);
		walk = new MovieClip.Animation(20, true).frames(HeroSprite.unarmoredFrames(), 2, 3, 4, 5, 6, 7);
		hero.play(idle);
		placeHero(cell, cell, 0);
		add(hero);

		inscription = null;
		plaque = null;
		if (inside) {
			Station[] stations = Station.values();
			for (int target = 0; target < ROWS * COLUMNS; target++) {
				char type = fixture(target);
				if (type >= '1' && type <= '4') {
					String name = stations[type - '1'].name().toLowerCase(Locale.ROOT);
					RenderedTextBlock label = addLabel(Messages.get(AfterlifeScene.class, name),
							target % COLUMNS * TILE + 8, target / COLUMNS * TILE - 6, 0xE2D6BA);
					stationLabels.put(target, label);
				}
			}
		} else {
			plaque = new ColorBlock(1, 1, 0xFF38403A);
			add(plaque);
			inscription = addLabel("", 104, 98, 0xF2E3BD);
			inscription.setHightlighting(false, 0);
			setNickname(nickname);
		}

		add(new PointerArea(left, top, WIDTH * mapScale, HEIGHT * mapScale) {
			@Override
			protected void onClick(PointerEvent event) {
				if (event.button != PointerEvent.LEFT) return;
				PointF point = Camera.main.screenToCamera((int) event.current.x, (int) event.current.y);
				float x = (point.x - left) / mapScale;
				float y = (point.y - top) / mapScale;
				if (x < 0 || y < 0 || x >= WIDTH || y >= HEIGHT) return;
				int target = (int) (x / TILE) + COLUMNS * (int) (y / TILE);
				for (int station : stationLabels.keyArray()) {
					RenderedTextBlock label = stationLabels.get(station);
					if (point.x >= label.left() && point.x < label.right()
							&& point.y >= label.top() && point.y < label.bottom()) {
						goTo(station);
						return;
					}
				}
				if (!inside && ((y >= 74 && y < 98 && x >= 92 && x < 117)
						|| plaque.overlapsScreenPoint((int) event.current.x, (int) event.current.y))) {
					target = 5 * COLUMNS + 6;
				}
				// The front door opens onto the porch, below the roof.
				if (!inside && x >= 47 && x < 66 && y >= 41 && y < 60) target = 3 * COLUMNS + 3;
				goTo(target);
			}
		});
	}

	private RenderedTextBlock addLabel(String text, int x, int y, int color) {
		RenderedTextBlock label = PixelScene.renderTextBlock(text, Math.max(6, Math.round(4.5f * mapScale)));
		label.hardlight(color);
		positionLabel(label, x, y);
		add(label);
		return label;
	}

	private void positionLabel(RenderedTextBlock label, int x, int y) {
		float centered = left + x * mapScale - label.width() / 2;
		float clamped = Math.max(left + 3, Math.min(centered, left + WIDTH * mapScale - label.width() - 3));
		label.setPos(PixelScene.align(clamped), PixelScene.align(top + y * mapScale));
	}

	void setNickname(String nickname) {
		this.nickname = nickname;
		if (inscription != null) {
			inscription.text(nickname.isEmpty() ? Messages.get(AfterlifeScene.class, "unnamed") : nickname);
			positionLabel(inscription, 104, 98);
			plaque.x = inscription.left() - 2;
			plaque.y = inscription.top() - 1;
			plaque.size(inscription.width() + 4, inscription.height() + 2);
		}
	}

	private char fixture(int cell) {
		return (inside ? HOUSE : YARD)[cell / COLUMNS].charAt(cell % COLUMNS);
	}

	private static int neighbor(int cell, int dx, int dy) {
		int x = cell % COLUMNS + dx;
		int y = cell / COLUMNS + dy;
		return x >= 0 && x < COLUMNS && y >= 0 && y < ROWS ? y * COLUMNS + x : -1;
	}

	private boolean walkable(int cell) {
		return cell >= 0 && (fixture(cell) == '.' || fixture(cell) == 'D');
	}

	private void goTo(int target) {
		if (fixture(target) == '#') return;
		heldKey = 0;
		int start = nextCell >= 0 ? nextCell : cell;
		boolean approach = !walkable(target);
		int[] previous = new int[COLUMNS * ROWS];
		Arrays.fill(previous, -1);
		previous[start] = start;
		ArrayDeque<Integer> search = new ArrayDeque<>();
		search.add(start);
		while (!search.isEmpty()) {
			int step = search.removeFirst();
			int distance = Math.abs(step % COLUMNS - target % COLUMNS) + Math.abs(step / COLUMNS - target / COLUMNS);
			if (distance == (approach ? 1 : 0)) {
				route.clear();
				while (step != start) {
					route.addFirst(step);
					step = previous[step];
				}
				interactTarget = approach ? target : -1;
				return;
			}
			for (int i = 0; i < STEP_X.length; i++) {
				int next = neighbor(step, STEP_X[i], STEP_Y[i]);
				if (walkable(next) && previous[next] == -1 && (next == target || fixture(next) != 'D')) {
					previous[next] = step;
					search.addLast(next);
				}
			}
		}
	}

	boolean handleKey(KeyEvent event) {
		if (!event.pressed) {
			if (event.code != heldKey) return false;
			heldKey = 0;
			return true;
		}
		GameAction action = KeyBindings.getActionForKey(event);
		int dx = action == SPDAction.W || action == SPDAction.NW || action == SPDAction.SW ? -1
				: action == SPDAction.E || action == SPDAction.NE || action == SPDAction.SE ? 1 : 0;
		int dy = action == SPDAction.N || action == SPDAction.NW || action == SPDAction.NE ? -1
				: action == SPDAction.S || action == SPDAction.SW || action == SPDAction.SE ? 1 : 0;
		if (dx == 0 && dy == 0) return false;
		route.clear();
		interactTarget = -1;
		heldKey = event.code;
		heldX = dx;
		heldY = dy;
		if (nextCell < 0) stepFromKey();
		return true;
	}

	private void stepFromKey() {
		int target = neighbor(cell, heldX, heldY);
		if (heldX != 0 && heldY != 0
				&& (!walkable(neighbor(cell, heldX, 0)) || !walkable(neighbor(cell, 0, heldY)))) return;
		if (walkable(target)) {
			startStep(target);
		} else if (target >= 0 && fixture(target) != '#' && (heldX == 0 || heldY == 0)) {
			activate(target);
		}
	}

	private void activate(int target) {
		interactTarget = -1;
		heldKey = 0;
		interact.activate(fixture(target));
	}

	private void startStep(int target) {
		progress = 0;
		nextCell = target;
		if (target % COLUMNS != cell % COLUMNS) hero.flipHorizontal = target % COLUMNS < cell % COLUMNS;
		hero.play(walk);
	}

	private void placeHero(int from, int to, float progress) {
		float x = from % COLUMNS + (to % COLUMNS - from % COLUMNS) * progress;
		float y = from / COLUMNS + (to / COLUMNS - from / COLUMNS) * progress;
		hero.x = PixelScene.align(left + (x * TILE + 2) * mapScale);
		hero.y = PixelScene.align(top + (y * TILE) * mapScale);
	}

	@Override
	public void update() {
		super.update();
		if (nextCell >= 0) {
			progress = Math.min(1, progress + Game.elapsed / STEP_TIME);
			placeHero(cell, nextCell, progress);
			if (progress < 1) return;

			cell = nextCell;
			nextCell = -1;
			if (fixture(cell) == 'D') {
				showArea(!inside, inside ? YARD_STEP : HOUSE_STEP);
				return;
			}
		}
		if (!route.isEmpty()) {
			startStep(route.removeFirst());
		} else if (interactTarget >= 0) {
			hero.play(idle);
			activate(interactTarget);
		} else {
			if (heldKey != 0) stepFromKey();
			if (nextCell < 0) hero.play(idle);
		}
	}
}
