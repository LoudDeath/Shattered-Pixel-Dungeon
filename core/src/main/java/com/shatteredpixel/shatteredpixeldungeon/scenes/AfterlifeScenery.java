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

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.tiles.DungeonTileSheet;
import com.watabou.noosa.Group;
import com.watabou.noosa.Image;

final class AfterlifeScenery extends Group {

	private static final int TILE = 16;
	private static final int ATLAS_COLUMNS = 16;
	private static final int GRASS_SPRIG = 8 * ATLAS_COLUMNS + 4;
	private static final int GRASS_SPRIG_ALT = GRASS_SPRIG + 1;
	private static final int WHITE_FLOWERS = 7 * ATLAS_COLUMNS + 11;
	private static final int YELLOW_FLOWERS = 7 * ATLAS_COLUMNS + 2;
	private static final int WOOD_DOOR = 9 * ATLAS_COLUMNS + 11;
	private static final int CITY_BOOKSHELF = 3 * ATLAS_COLUMNS + 2;
	private static final int STONE_WALL = 5 * ATLAS_COLUMNS;
	private static final int BARREL = 4 * ATLAS_COLUMNS + 10;

	private final float left;
	private final float top;
	private final float scale;

	AfterlifeScenery(float left, float top, float scale, boolean inside) {
		this.left = left;
		this.top = top;
		this.scale = scale;

		Image base = new Image(inside ? Assets.Environment.AFTERLIFE_HOUSE : Assets.Environment.AFTERLIFE_YARD);
		place(base, 0, 0);

		if (inside) {
			house();
		} else {
			yard();
		}
	}

	private void yard() {
		int[][] roof = {{33, 15, 59, 4}, {30, 19, 66, 4}, {27, 23, 72, 4}, {24, 27, 78, 4}, {21, 31, 85, 5}};
		for (int[] strip : roof) {
			surface(Assets.Environment.TILES_CITY, DungeonTileSheet.FLOOR,
					strip[0], strip[1], strip[2], strip[3], 0xFFDBBF, 0.66f);
		}
		surface(Assets.Environment.TILES_SEWERS, DungeonTileSheet.FLOOR, 24, 55, 22, 4, 0xD9C7B3, 0.75f);
		surface(Assets.Environment.TILES_SEWERS, DungeonTileSheet.FLOOR, 66, 55, 37, 4, 0xD9C7B3, 0.75f);
		tile(Assets.Environment.TERRAIN_FEATURES, WOOD_DOOR, 48, 44, 0xEDD6BA);
		int[][] paving = {{49, 64, 13, 4}, {49, 73, 12, 3}, {47, 81, 15, 3},
				{49, 90, 15, 2}, {52, 98, 14, 2}, {54, 106, 16, 2}};
		for (int[] stone : paving) {
			surface(Assets.Environment.TILES_SEWERS, DungeonTileSheet.FLOOR,
					stone[0], stone[1], stone[2], stone[3], 0xD9D0BA, 0.50f);
		}

		plant(GRASS_SPRIG, 2, 44);
		plant(GRASS_SPRIG, 9, 65);
		plant(GRASS_SPRIG, 111, 65);
		plant(GRASS_SPRIG, 11, 96);
		plant(GRASS_SPRIG_ALT, 75, 77);
		plant(GRASS_SPRIG_ALT, 88, 85);
		plant(GRASS_SPRIG_ALT, 112, 22);
		plant(YELLOW_FLOWERS, 18, 83);
		plant(WHITE_FLOWERS, 86, 89);
		plant(WHITE_FLOWERS, 112, 87);
	}

	private void house() {
		int[][] boards = {{16, 16, 27, 15}, {77, 16, 35, 15}, {43, 24, 34, 6}, {32, 31, 10, 49},
				{78, 31, 17, 49}, {16, 47, 16, 16}, {96, 47, 16, 16}, {16, 80, 96, 16}};
		for (int[] patch : boards) {
			surface(Assets.Environment.TILES_SEWERS, DungeonTileSheet.FLOOR_SP,
					patch[0], patch[1], patch[2], patch[3], 0xF7E8FF, 0.70f);
		}
		surface(Assets.Environment.TILES_CITY, STONE_WALL, 43, 5, 37, 7, 0xD3B7A7, 0.86f);
		addRegion(Assets.Environment.TILES_CITY, CITY_BOOKSHELF % ATLAS_COLUMNS * TILE + 4,
				CITY_BOOKSHELF / ATLAS_COLUMNS * TILE + 1, 8, 14, 9, 21, 0xC6AD92, 0.90f);
		tile(Assets.Environment.TILES_SEWERS, BARREL, 96, 64, 0xD3BC9F);
	}

	private void plant(int tile, int x, int y) {
		tile(Assets.Environment.TERRAIN_FEATURES, tile, x, y, 0xB9C29F);
	}

	private void tile(String texture, int tile, int x, int y, int tint) {
		addRegion(texture, tile % ATLAS_COLUMNS * TILE, tile / ATLAS_COLUMNS * TILE,
				TILE, TILE, x, y, tint, 1f);
	}

	private void surface(String texture, int tile, int x, int y, int width, int height, int tint, float alpha) {
		int originX = tile % ATLAS_COLUMNS * TILE;
		int originY = tile / ATLAS_COLUMNS * TILE;
		for (int row = y; row < y + height; ) {
			int localY = row % TILE;
			int rows = Math.min(TILE - localY, y + height - row);
			for (int col = x; col < x + width; ) {
				int localX = col % TILE;
				int cols = Math.min(TILE - localX, x + width - col);
				addRegion(texture, originX + localX, originY + localY, cols, rows, col, row, tint, alpha);
				col += cols;
			}
			row += rows;
		}
	}

	private void addRegion(String texture, int tileX, int tileY, int width, int height,
	                       int x, int y, int tint, float alpha) {
		Image patch = new Image(texture);
		patch.frame(tileX, tileY, width, height);
		patch.hardlight(tint);
		patch.alpha(alpha);
		place(patch, x, y);
	}

	private void place(Image image, int x, int y) {
		image.x = left + x * scale;
		image.y = top + y * scale;
		image.scale.set(scale);
		add(image);
	}
}
