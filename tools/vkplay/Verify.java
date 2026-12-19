// SPDX-License-Identifier: GPL-3.0-or-later
package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Badges.Badge;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.ByteByReference;
import com.watabou.utils.FileUtils;

import java.nio.file.Files;
import java.util.*;

public class Verify implements VkSdk {
	private static final long OWNER = 0x0110000100002711L;
	private static final long GAME = 0x12000001L;
	private final Pointer handle = Pointer.createConstant(42);
	private Pointer received, stored;
	private int requests, reads, sets, stores, removed;
	private boolean offline, shutdown, owned, failRead, failSet, failRequest, switchAfterSet;
	private long user = OWNER;

	public byte SteamAPI_Init() { return 1; }
	public void SteamAPI_Shutdown() { shutdown = true; }
	public Pointer SteamAPI_SteamUtils_v010() { return handle; }
	public Pointer SteamAPI_SteamUser_v023() { return handle; }
	public Pointer SteamAPI_SteamUserStats_v012() { return handle; }
	public int SteamAPI_ISteamUtils_GetAppID(Pointer p) { return 1; }
	public long SteamAPI_ISteamUser_GetSteamID(Pointer p) { return user; }
	public byte SteamAPI_ISteamUser_BLoggedOn(Pointer p) { return (byte)(offline ? 0 : 1); }
	public void SteamAPI_RegisterCallback(Pointer p, int type) {
		assert type == p.getInt(12);
		if (type == 1101) received = p;
		else if (type == 1102) stored = p;
		else throw new AssertionError();
	}
	public void SteamAPI_UnregisterCallback(Pointer p) { removed++; }
	public void SteamAPI_RunCallbacks() {}
	public byte SteamAPI_ISteamUserStats_RequestCurrentStats(Pointer p) {
		assert received != null && stored != null;
		requests++;
		return (byte)(failRequest ? 0 : 1);
	}
	public byte SteamAPI_ISteamUserStats_GetAchievement(Pointer p, String id, ByteByReference value) {
		reads++;
		value.setValue((byte)(owned ? 1 : 0));
		return (byte)(failRead ? 0 : 1);
	}
	public byte SteamAPI_ISteamUserStats_SetAchievement(Pointer p, String id) {
		sets++;
		assert id.equals("monsters_slain_1") || id.equals("unlock_mage");
		if (switchAfterSet) user++;
		return (byte)(failSet ? 0 : 1);
	}
	public byte SteamAPI_ISteamUserStats_StoreStats(Pointer p) { stores++; return 1; }

	// Call through the actual native vtable with independently packed Win64 event bytes.
	void emit(Pointer target, long game, int result, long account) {
		Pointer table = target.getPointer(0);
		int bytes = target == received ? 24 : 16;
		assert Function.getFunction(table.getPointer(16)).invokeInt(new Object[]{target}) == bytes;
		Memory event = new Memory(bytes);
		event.setMemory(0, bytes, (byte)0xa5);
		event.setLong(0, game);
		event.setInt(8, result);
		if (target == received) event.setLong(12, account);
		Function.getFunction(table.getPointer(8)).invokeVoid(new Object[]{target, event});
	}

	VkAchievements launch() {
		VkAchievements a = new VkAchievements();
		a.start(this, 1);
		a.saved(List.of(Badge.MONSTERS_SLAIN_1, Badge.MASTERY_WARRIOR));
		a.frame(1);
		return a;
	}

	public static void main(String[] args) throws Exception {
		if (!Verify.class.desiredAssertionStatus()) throw new AssertionError("Use -ea");
		if (args.length > 0) {
			NativeLibrary dll = NativeLibrary.getInstance(java.nio.file.Path.of(args[0]).toAbsolutePath().toString());
			for (var method : VkSdk.class.getDeclaredMethods()) dll.getFunction(method.getName());
			System.out.println("PASS: release SDK exports");
		}
		if (args.length > 1) {
			try (VkAchievements a = new VkAchievements()) {
				a.start(Native.load(java.nio.file.Path.of(args[1]).toAbsolutePath().toString(), VkSdk.class), 2049204);
				a.saved(List.of(Badge.MONSTERS_SLAIN_1));
				for (int i = 1; i <= 4; i++) a.frame(i);
				assert a.confirmedCount() == 1;
			}
			System.out.println("PASS: MSVC Win64 fixture");
		}
		Gdx.files = new Lwjgl3Files();
		FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,
				Files.createTempDirectory("spd-verify").toString() + "/");
		Verify f = new Verify();
		String first;
		try (VkAchievements a = f.launch()) {
			first = a.profile();
			Badges.platform = a;
			Badges.reset();
			Dungeon.customSeedText = "seed";
			Badges.unlock(Badge.UNLOCK_MAGE);
			assert !Badges.isUnlocked(Badge.UNLOCK_MAGE);
			Dungeon.customSeedText = "";
			Badges.unlock(Badge.MONSTERS_SLAIN_1);
			Badges.unlock(Badge.MONSTERS_SLAIN_1);
			assert FileUtils.fileExists(Badges.BADGES_FILE);
			f.emit(f.received, GAME+1, 1, OWNER);
			f.emit(f.received, GAME, 1, OWNER ^ (1L<<32));
			a.frame(2);
			assert f.reads == 0;
			f.emit(f.received, GAME, 1, OWNER);
			a.frame(3);
			assert f.sets == 1 && f.stores == 1;
			Badges.unlock(Badge.UNLOCK_MAGE);
			f.emit(f.stored, GAME+1, 1, OWNER);
			a.frame(4);
			assert f.stores == 1;
			f.emit(f.stored, GAME, 1, OWNER);
			a.frame(5);
			assert f.stores == 2 && f.reads == 2;
			a.frame(40_000);
			a.frame(500_000);
			assert f.stores == 2 && f.reads == 2;
		}
		assert f.shutdown && f.removed == 2;
		for (boolean owned : new boolean[]{true, false}) {
			f = new Verify();
			f.owned = owned;
			try (VkAchievements a = f.launch()) {
				assert a.profile().equals(first);
				Badges.platform = a;
				Badges.unload();
				Badges.loadGlobal();
				assert Badges.isUnlocked(Badge.UNLOCK_MAGE);
				f.emit(f.received, GAME, 1, OWNER);
				a.frame(2);
				assert f.reads == 2 && f.sets == (owned ? 0 : 2);
				if (!owned) f.emit(f.stored, GAME, 1, OWNER);
				a.saved(Badges.allUnlocked());
				a.frame(3);
				assert f.reads == 2;
			}
		}
		f = new Verify();
		f.user++;
		try (VkAchievements a = f.launch()) { assert !first.equals(a.profile()); }
		f = new Verify();
		f.offline = true;
		try (VkAchievements a = f.launch()) { assert a.profile().equals("local/") && f.requests == 0; }
		f = new Verify();
		f.failRequest = true;
		try (VkAchievements a = f.launch()) {
			f.emit(f.received, GAME, 1, OWNER);
			a.frame(20_000);
			assert f.reads == 0 && f.requests == 1;
			f.failRequest = false;
			a.frame(121_000);
			a.frame(242_000);
			assert f.requests == 3 && f.reads == 0;
			f.failRead = true;
			f.emit(f.received, GAME, 1, OWNER);
			a.frame(243_000);
			assert f.reads == 1 && f.sets == 0;
			f.failRead = false;
			f.failSet = true;
			a.frame(400_000);
			a.frame(600_000);
			assert f.sets == 1 && f.stores == 0;
		}
		f = new Verify();
		f.switchAfterSet = true;
		try (VkAchievements a = f.launch()) {
			f.emit(f.received, GAME, 1, OWNER);
			a.frame(2);
			assert f.sets == 1 && f.stores == 0;
		}
		System.out.println("PASS: profile, persistence, callbacks, retries, deduplication, account switch");
	}
}
