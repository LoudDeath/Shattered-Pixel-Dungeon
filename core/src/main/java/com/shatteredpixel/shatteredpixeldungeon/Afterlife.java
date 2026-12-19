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

package com.shatteredpixel.shatteredpixeldungeon;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.food.SmallRation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfFlock;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class Afterlife {

	private static final String FILE = "afterlife.dat";
	private static final String PENDING = "afterlife-pending/";
	private static final int REGIONS = 5;
	public static final int NICKNAME_LENGTH = 20;

	private Afterlife() {}

	public enum Station {
		HALL(3, 7),
		REST(3, 6),
		TOOLS(2, 5),
		SUPPLIES(3, 5);

		private final int[] costs;

		Station(int first, int second) {
			costs = new int[] {first, second};
		}

		public int maxRank() {
			return costs.length;
		}
	}

	public enum Supply {
		NONE, RATION, FLOCK;

		private Item item() {
			switch (this) {
				case RATION: return new SmallRation();
				case FLOCK: return new StoneOfFlock();
				default: return null;
			}
		}

		public String itemName() {
			switch (this) {
				case RATION: return Messages.get(SmallRation.class, "name");
				case FLOCK: return Messages.get(StoneOfFlock.class, "name");
				default: return "";
			}
		}
	}

	public enum Grade {
		COMMON(1), UNCOMMON(2), RARE(4);

		final int yield;

		Grade(int yield) {
			this.yield = yield;
		}
	}

	public static Grade grade(Item item) {
		if (!item.isIdentified() || item.unique || item.cursed || item instanceof SmallRation
				|| item instanceof PotionOfStrength || item instanceof ScrollOfUpgrade) {
			return null;
		}
		if (item instanceof Armor || item instanceof MeleeWeapon || item instanceof Wand
				|| item instanceof Ring || item instanceof Artifact) {
			if (item.level() > 0 || item instanceof Artifact
					|| (item instanceof Armor && ((Armor) item).tier >= 4)
					|| (item instanceof MeleeWeapon && ((MeleeWeapon) item).tier >= 4)) return Grade.RARE;
			return item.level() == 0 ? Grade.UNCOMMON : null;
		}
		return item instanceof Food || item instanceof Potion || item instanceof Scroll ? Grade.COMMON : null;
	}

	public static final class Profile {
		private final int[] ranks = new int[Station.values().length];
		private final int[] cargo = new int[Grade.values().length];
		private final Set<String> receipts = new HashSet<>();
		private int essence;
		private Supply supply = Supply.NONE;
		private String nickname = "";

		public int essence() {
			return essence;
		}

		public int rank(Station station) {
			return ranks[station.ordinal()];
		}

		public int cargo(Grade grade) {
			return cargo[grade.ordinal()];
		}

		public int salvageValue(Grade grade) {
			int bonus = grade != Grade.COMMON && rank(Station.TOOLS) >= grade.ordinal() ? 1 : 0;
			return grade.yield + bonus;
		}

		public int nextCost(Station station) {
			return station.costs[rank(station)];
		}

		public boolean canUpgrade(Station station) {
			int rank = rank(station);
			return rank < station.maxRank() && essence >= nextCost(station)
					&& (station == Station.HALL || rank < rank(Station.HALL));
		}

		public boolean canSelect(Supply supply) {
			return supply.ordinal() <= rank(Station.SUPPLIES);
		}

		public Supply supply() {
			return supply;
		}

		public String nickname() {
			return nickname;
		}

		public void applyTo(Hero hero) {
			int health = rank(Station.REST);
			if (health > 0) {
				hero.HTBoost += health;
				hero.updateHT(true);
			}
			Item item = supply.item();
			if (item != null) item.collect(hero.belongings.backpack);
		}

		private void save() throws IOException {
			Bundle bundle = new Bundle();
			bundle.put("essence", essence);
			bundle.put("ranks", ranks);
			bundle.put("cargo", cargo);
			bundle.put("supply", supply.ordinal());
			bundle.put("nickname", nickname);
			bundle.put("receipts", receipts.toArray(new String[0]));
			FileUtils.bundleToFile(FILE, bundle);
		}
	}

	public static synchronized Profile load() throws IOException {
		Profile profile = readProfile();
		ArrayList<String> delivered = new ArrayList<>();
		boolean changed = false;
		for (String name : FileUtils.filesInDir(PENDING)) {
			if (!name.endsWith(".dat")) continue;
			String path = PENDING + name;
			try {
				Expedition expedition = Expedition.restore(FileUtils.bundleFromFile(path));
				if (expedition == null) continue;
				changed |= acceptShipments(profile, expedition);
				delivered.add(path);
			} catch (IOException e) {
				ShatteredPixelDungeon.reportException(e);
			}
		}
		if (changed) profile.save();
		for (String path : delivered) FileUtils.deleteFile(path);
		return profile;
	}

	private static Profile readProfile() throws IOException {
		Profile profile = new Profile();
		if (!FileUtils.fileExists(FILE)) return profile;

		Bundle bundle = FileUtils.bundleFromFile(FILE);
		profile.nickname = cleanNickname(bundle.getString("nickname"));
		profile.essence = Math.max(0, bundle.getInt("essence"));
		int[] ranks = bundle.getIntArray("ranks");
		for (Station station : Station.values()) {
			int i = station.ordinal();
			if (ranks != null && i < ranks.length) {
				profile.ranks[i] = Math.max(0, Math.min(station.maxRank(), ranks[i]));
			}
		}
		int[] cargo = bundle.getIntArray("cargo");
		for (int i = 0; cargo != null && i < Math.min(cargo.length, profile.cargo.length); i++) {
			profile.cargo[i] = Math.max(0, cargo[i]);
		}
		int supply = bundle.getInt("supply");
		if (supply >= 0 && supply < Supply.values().length && profile.canSelect(Supply.values()[supply])) {
			profile.supply = Supply.values()[supply];
		}
		String[] receipts = bundle.getStringArray("receipts");
		if (receipts != null) profile.receipts.addAll(Arrays.asList(receipts));
		return profile;
	}

	public static synchronized boolean upgrade(Station station) throws IOException {
		Profile profile = load();
		if (!profile.canUpgrade(station)) return false;
		profile.essence -= profile.nextCost(station);
		profile.ranks[station.ordinal()]++;
		profile.save();
		return true;
	}

	public static synchronized boolean salvage(Grade grade) throws IOException {
		Profile profile = load();
		if (profile.cargo(grade) == 0) return false;
		profile.cargo[grade.ordinal()]--;
		profile.essence += profile.salvageValue(grade);
		profile.save();
		return true;
	}

	public static synchronized boolean select(Supply supply) throws IOException {
		Profile profile = load();
		if (!profile.canSelect(supply)) return false;
		profile.supply = supply;
		profile.save();
		return true;
	}

	public static synchronized boolean rename(String nickname) throws IOException {
		String cleaned = cleanNickname(nickname);
		if (cleaned.isEmpty()) return false;
		Profile profile = load();
		profile.nickname = cleaned;
		profile.save();
		return true;
	}

	private static String cleanNickname(String nickname) {
		StringBuilder cleaned = new StringBuilder();
		int length = 0;
		for (int i = 0; i < nickname.length() && length < NICKNAME_LENGTH; ) {
			int codePoint = nickname.codePointAt(i);
			i += Character.charCount(codePoint);
			int type = Character.getType(codePoint);
			if (Character.isISOControl(codePoint) || type == Character.FORMAT || type == Character.SURROGATE) continue;
			cleaned.appendCodePoint(Character.isSpaceChar(codePoint) ? ' ' : codePoint);
			length++;
		}
		return cleaned.toString().trim();
	}

	public static final class Expedition {
		private final String id;
		private final int[] shipments = new int[REGIONS];
		private boolean dirty;

		private Expedition(String id) {
			this.id = id;
		}

		public static Expedition start() {
			return new Expedition(UUID.randomUUID().toString());
		}

		public boolean chestFloor(long seed, int depth, int branch) {
			if (branch != 0 || depth < 2 || depth >= 25 || depth % 5 == 0) return false;
			int region = (depth - 1) / 5;
			int first = region * 5 + (region == 0 ? 2 : 1);
			java.util.Random random = new java.util.Random(seed ^ (0x4F1BBCDCBFA54001L * (region + 1)));
			return depth == first + random.nextInt(region * 5 + 5 - first);
		}

		public boolean canShip(int depth, int branch) {
			return chestFloor(Dungeon.seed, depth, branch) && shipments[(depth - 1) / 5] == 0;
		}

		public void ship(int depth, Grade grade) {
			shipments[(depth - 1) / 5] = grade.ordinal() + 1;
			dirty = true;
		}

		public void deliver() throws IOException {
			if (dirty) {
				deliverShipments(this);
				dirty = false;
			}
		}

		public boolean hasPendingDelivery() {
			return dirty;
		}

		public void finish() throws IOException {
			try {
				deliver();
			} catch (IOException deliveryError) {
				// The finished slot is about to be deleted. Keep a receipt for the next visit.
				queueShipments(this);
				dirty = false;
				ShatteredPixelDungeon.reportException(deliveryError);
			}
		}

		public Bundle store() {
			Bundle bundle = new Bundle();
			bundle.put("id", id);
			bundle.put("shipments", shipments);
			return bundle;
		}

		public static Expedition restore(Bundle bundle) {
			if (bundle.isNull()) return null;
			String id = bundle.getString("id");
			try {
				if (!UUID.fromString(id).toString().equals(id)) return null;
			} catch (IllegalArgumentException e) {
				return null;
			}
			Expedition expedition = new Expedition(id);
			int[] saved = bundle.getIntArray("shipments");
			for (int i = 0; saved != null && i < Math.min(saved.length, REGIONS); i++) {
				if (saved[i] > 0 && saved[i] <= Grade.values().length) {
					expedition.shipments[i] = saved[i];
					expedition.dirty = true;
				}
			}
			return expedition;
		}
	}

	private static synchronized void deliverShipments(Expedition expedition) throws IOException {
		Profile profile = load();
		if (acceptShipments(profile, expedition)) profile.save();
	}

	private static synchronized void queueShipments(Expedition expedition) throws IOException {
		FileUtils.bundleToFile(PENDING + expedition.id + ".dat", expedition.store());
	}

	private static boolean acceptShipments(Profile profile, Expedition expedition) {
		boolean changed = false;
		for (int i = 0; i < REGIONS; i++) {
			int grade = expedition.shipments[i];
			if (grade > 0 && profile.receipts.add(expedition.id + ":" + i)) {
				profile.cargo[grade - 1]++;
				changed = true;
			}
		}
		return changed;
	}
}
