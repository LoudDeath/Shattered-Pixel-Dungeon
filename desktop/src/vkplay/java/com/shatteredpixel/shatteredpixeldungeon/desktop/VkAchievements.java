// SPDX-License-Identifier: GPL-3.0-or-later
package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Badges.Badge;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.ByteByReference;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.UUID;

final class VkAchievements implements Badges.Platform, AutoCloseable {
	private enum State { LOCAL, REQUEST, LOADING, READY, STORING, UNCERTAIN, CHANGED }
	private State state = State.LOCAL;
	private VkSdk sdk;
	private VkSdk.Handler received, stored;
	private Pointer utils, user, stats;
	private int app;
	private long owner;
	private long deadline, nextAttempt;
	private boolean online;
	private static final long RETRY = 120_000;
	private static final long TIMEOUT = 30_000;

	// badges.dat in the account directory is the persistent queue. Reconcile against
	// fresh stats on each launch. Only the render thread touches SDK state.
	private volatile EnumSet<Badge> earned = EnumSet.noneOf(Badge.class);
	private final EnumSet<Badge> confirmed = EnumSet.noneOf(Badge.class);
	private final EnumSet<Badge> batch = EnumSet.noneOf(Badge.class);
	private final EnumSet<Badge> rejected = EnumSet.noneOf(Badge.class);
	private EnumSet<Badge> lastChecked;

	@Override public void saved(Collection<Badge> badges) {
		EnumSet<Badge> copy = EnumSet.noneOf(Badge.class);
		for (Badge badge : badges) if (badge.type != Badges.BadgeType.HIDDEN) copy.add(badge);
		earned = copy;
	}

	static String apiName(Badge badge) {
		return badge.name().toLowerCase(Locale.ROOT);
	}

	void start(VkSdk api, int appId) {
		if (appId <= 0 || appId > 0xffffff) return;
		sdk = api;
		app = appId;
		if (sdk.SteamAPI_Init() == 0) return;
		utils = sdk.SteamAPI_SteamUtils_v010();
		user = sdk.SteamAPI_SteamUser_v023();
		stats = sdk.SteamAPI_SteamUserStats_v012();
		if (utils == null || user == null || stats == null || sdk.SteamAPI_ISteamUtils_GetAppID(utils) != app
				|| sdk.SteamAPI_ISteamUser_BLoggedOn(user) == 0) return;
		long account = sdk.SteamAPI_ISteamUser_GetSteamID(user);
		if (account == 0) return;
		received = new VkSdk.Handler(sdk, 1101, 24, this::onReceived);
		stored = new VkSdk.Handler(sdk, 1102, 16, this::onStored);
		owner = account;
		state = State.REQUEST;
	}

	String profile() {
		if (owner == 0) return "local/";
		String key = app + "/" + Long.toUnsignedString(owner);
		return "profiles/" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.US_ASCII)) + "/";
	}

	private boolean sameUser() {
		long current = sdk.SteamAPI_ISteamUser_GetSteamID(user);
		if ((current != 0 && current != owner) || sdk.SteamAPI_ISteamUtils_GetAppID(utils) != app) {
			state = State.CHANGED;
			return false;
		}
		online = current != 0 && sdk.SteamAPI_ISteamUser_BLoggedOn(user) != 0;
		return online;
	}

	private void onReceived(Pointer event) {
		// Win64 UserStatsReceived_t has a packed CSteamID at +12, then 4 padding bytes.
		if (state != State.LOADING || (event.getLong(0) & 0xffffffL) != app
				|| event.getLong(12) != owner || !sameUser()) return;
		if (event.getInt(8) == 1) {
			state = State.READY;
			nextAttempt = 0;
		} else {
			state = State.REQUEST;
		}
	}

	private void onStored(Pointer event) {
		if (state != State.STORING || (event.getLong(0) & 0xffffffL) != app || !sameUser()) return;
		if (event.getInt(8) != 1) {
			state = State.UNCERTAIN;
			return;
		}
		confirmed.addAll(batch);
		batch.clear();
		state = State.READY;
	}

	void frame(long now) {
		if (sdk == null || state == State.LOCAL || state == State.CHANGED) return;
		try {
			sdk.SteamAPI_RunCallbacks();
			if (state == State.CHANGED || !sameUser()) return;
			if (state == State.LOADING && now >= deadline) state = State.REQUEST;
			// A late 1102 cannot be correlated with another batch. Never read our
			// own modified SDK cache as proof of delivery after a missing response.
			if (state == State.STORING && now >= deadline) state = State.UNCERTAIN;
			if (now < nextAttempt) return;
			if (state == State.REQUEST) {
				nextAttempt = now + RETRY;
				if (sdk.SteamAPI_ISteamUserStats_RequestCurrentStats(stats) != 0) {
					state = State.LOADING;
					deadline = now + TIMEOUT;
				}
			} else if (state == State.READY && (lastChecked != earned || confirmed.size() + rejected.size() < earned.size())) {
				submit(now);
			}
		} catch (RuntimeException | LinkageError unavailable) {
			state = State.UNCERTAIN;
			close();
		}
	}

	private void submit(long now) {
		EnumSet<Badge> snapshot = earned;
		confirmed.retainAll(snapshot);
		rejected.retainAll(snapshot);
		lastChecked = snapshot;
		for (Badge badge : snapshot) {
			if (confirmed.contains(badge) || rejected.contains(badge)) continue;
			String name = apiName(badge);
			ByteByReference value = new ByteByReference();
			if (sdk.SteamAPI_ISteamUserStats_GetAchievement(stats, name, value) == 0) {
				nextAttempt = now + RETRY;
			} else if (value.getValue() != 0) {
				confirmed.add(badge);
			} else if (sameUser()) {
				if (sdk.SteamAPI_ISteamUserStats_SetAchievement(stats, name) != 0) batch.add(badge);
				else rejected.add(badge);
			} else {
				if (state != State.CHANGED && !batch.isEmpty()) state = State.UNCERTAIN;
				return;
			}
		}
		if (batch.isEmpty()) return;
		if (!sameUser()) {
			if (state != State.CHANGED) state = State.UNCERTAIN;
			return;
		}
		state = sdk.SteamAPI_ISteamUserStats_StoreStats(stats) != 0 ? State.STORING : State.UNCERTAIN;
		deadline = now + TIMEOUT;
	}

	int confirmedCount() {
		return confirmed.size();
	}

	@Override public String status() {
		String key;
		if (state == State.LOCAL) key = "local";
		else if (state == State.CHANGED) key = "changed";
		else if (state == State.UNCERTAIN || !rejected.isEmpty()) key = "retry";
		else if (!online || state != State.READY) key = "waiting";
		else return Messages.get("vkplay.ready", confirmedCount(), earned.size());
		return Messages.get("vkplay." + key);
	}

	@Override public void close() {
		if (sdk == null) return;
		try {
			if (received != null) sdk.SteamAPI_UnregisterCallback(received.object);
			if (stored != null) sdk.SteamAPI_UnregisterCallback(stored.object);
		} catch (RuntimeException | LinkageError ignored) {
			// Still shut down worker threads, even after incomplete initialization.
		} finally {
			try { sdk.SteamAPI_Shutdown(); } catch (RuntimeException | LinkageError ignored) {}
			sdk = null;
		}
	}
}
