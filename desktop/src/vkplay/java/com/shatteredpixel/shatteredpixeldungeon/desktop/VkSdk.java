// SPDX-License-Identifier: GPL-3.0-or-later
package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.sun.jna.Callback;
import com.sun.jna.CallbackReference;
import com.sun.jna.Library;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.ByteByReference;

import java.util.function.Consumer;

// VK Play Steam emulation 08.97.99.70, Windows x64 only. Native bool is one byte.
interface VkSdk extends Library {
	byte SteamAPI_Init();
	void SteamAPI_Shutdown();
	Pointer SteamAPI_SteamUtils_v010();
	Pointer SteamAPI_SteamUser_v023();
	Pointer SteamAPI_SteamUserStats_v012();
	int SteamAPI_ISteamUtils_GetAppID(Pointer utils);
	long SteamAPI_ISteamUser_GetSteamID(Pointer user);
	byte SteamAPI_ISteamUser_BLoggedOn(Pointer user);
	void SteamAPI_RegisterCallback(Pointer handler, int type);
	void SteamAPI_UnregisterCallback(Pointer handler);
	void SteamAPI_RunCallbacks();
	byte SteamAPI_ISteamUserStats_RequestCurrentStats(Pointer stats);
	byte SteamAPI_ISteamUserStats_GetAchievement(Pointer stats, String name, ByteByReference earned);
	byte SteamAPI_ISteamUserStats_SetAchievement(Pointer stats, String name);
	byte SteamAPI_ISteamUserStats_StoreStats(Pointer stats);

	// CCallbackBase. Keep all three function pointers and their Java targets alive until shutdown.
	final class Handler {
		public interface Run extends Callback { void invoke(Pointer self, Pointer data); }
		public interface Result extends Callback { void invoke(Pointer self, Pointer data, byte failed, long call); }
		public interface Size extends Callback { int invoke(Pointer self); }

		final Memory object = new Memory(16);
		private final Memory table = new Memory(24);
		private final Run run;
		private final Result result;
		private final Size size;

		Handler(VkSdk api, int type, int bytes, Consumer<Pointer> receive) {
			run = (self, data) -> { if (data != null) receive.accept(data); };
			result = (self, data, failed, call) -> { if (failed == 0) run.invoke(self, data); };
			size = self -> bytes;
			// MSVC puts overloaded virtual functions in reverse declaration order.
			// Run(void*) is slot 1. Slot 0 has two extra arguments for call results.
			table.setPointer(0, CallbackReference.getFunctionPointer(result));
			table.setPointer(8, CallbackReference.getFunctionPointer(run));
			table.setPointer(16, CallbackReference.getFunctionPointer(size));
			object.clear();
			object.setPointer(0, table);
			object.setInt(12, type);
			api.SteamAPI_RegisterCallback(object, type);
		}
	}
}
