package dev.skymochi.music;

import dev.skymochi.Skymochi;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.ByteOrder;
import java.util.Locale;
import java.util.UUID;

/**
 * Talks to music apps through the media controls of Windows, the ones that also fill the volume popup. That works without
 * an account, a login or Premium, and browsers take part in it too. All of it has to happen on one thread.
 *
 * <p>These are WinRT objects: every method is a slot in a table of functions, numbered in the order of
 * Windows.Media.Control in the Windows SDK. Slots 0 to 5 are the same for all of them.
 */
final class WindowsPlayer implements Player {
	private static final ValueLayout.OfInt INT = ValueLayout.JAVA_INT;
	private static final ValueLayout.OfLong LONG = ValueLayout.JAVA_LONG;
	private static final java.lang.foreign.AddressLayout PTR = ValueLayout.ADDRESS;
	private static final long WAIT_NANOS = 3_000_000_000L;
	private static final int MAX_COVER = 8 << 20;
	/** From 1601, where Windows starts counting, to 1970. */
	private static final long EPOCH_MS = 11_644_473_600_000L;

	// Slots shared by everything, and by everything that takes a while.
	private static final int QUERY = 0;
	private static final int RELEASE = 2;
	private static final int ASYNC_STATUS = 7;
	private static final int ASYNC_CANCEL = 9;
	private static final int ASYNC_RESULT = 8;

	private static final int MANAGER_REQUEST = 6;
	private static final int MANAGER_CURRENT = 6;
	private static final int MANAGER_SESSIONS = 7;
	private static final int LIST_GET = 6;
	private static final int LIST_SIZE = 7;
	private static final int SESSION_APP = 6;
	private static final int SESSION_PROPERTIES = 7;
	private static final int SESSION_TIMELINE = 8;
	private static final int SESSION_PLAYBACK = 9;
	private static final int SESSION_NEXT = 16;
	private static final int SESSION_PREVIOUS = 17;
	private static final int SESSION_TOGGLE = 20;
	private static final int PROPERTIES_TITLE = 6;
	private static final int PROPERTIES_ALBUM_ARTIST = 8;
	private static final int PROPERTIES_ARTIST = 9;
	private static final int PROPERTIES_ALBUM = 10;
	private static final int PROPERTIES_COVER = 15;
	private static final int PLAYBACK_STATUS = 7;
	private static final int STATUS_PLAYING = 4;
	private static final int TIMELINE_START = 6;
	private static final int TIMELINE_END = 7;
	private static final int TIMELINE_POSITION = 10;
	private static final int TIMELINE_UPDATED = 11;
	private static final int COVER_OPEN = 6;
	private static final int STREAM_READ = 3;

	private final Arena arena = Arena.ofAuto();
	private final MethodHandle release;
	private final MethodHandle get;
	private final MethodHandle query;
	private final MethodHandle listGet;
	private final MethodHandle read;
	private final MethodHandle stringText;
	private final MethodHandle stringDelete;
	private final MethodHandle streamOver;
	private final MemorySegment asyncInfo = guid("00000036-0000-0000-C000-000000000046");
	private final MemorySegment stream = guid("0000000c-0000-0000-C000-000000000046");
	private final MemorySegment manager;

	WindowsPlayer() throws Exception {
		Linker linker = Linker.nativeLinker();
		release = linker.downcallHandle(FunctionDescriptor.of(INT, PTR));
		get = linker.downcallHandle(FunctionDescriptor.of(INT, PTR, PTR));
		query = linker.downcallHandle(FunctionDescriptor.of(INT, PTR, PTR, PTR));
		listGet = linker.downcallHandle(FunctionDescriptor.of(INT, PTR, INT, PTR));
		read = linker.downcallHandle(FunctionDescriptor.of(INT, PTR, PTR, INT, PTR));

		SymbolLookup base = SymbolLookup.libraryLookup("combase", arena);
		SymbolLookup shell = SymbolLookup.libraryLookup("shcore", arena);
		stringText = linker.downcallHandle(base.findOrThrow("WindowsGetStringRawBuffer"), FunctionDescriptor.of(PTR, PTR, PTR));
		stringDelete = linker.downcallHandle(base.findOrThrow("WindowsDeleteString"), FunctionDescriptor.of(INT, PTR));
		streamOver = linker.downcallHandle(shell.findOrThrow("CreateStreamOverRandomAccessStream"), FunctionDescriptor.of(INT, PTR, PTR, PTR));
		MethodHandle start = linker.downcallHandle(base.findOrThrow("RoInitialize"), FunctionDescriptor.of(INT, INT));
		MethodHandle factory = linker.downcallHandle(base.findOrThrow("RoGetActivationFactory"), FunctionDescriptor.of(INT, PTR, PTR, PTR));
		MethodHandle string = linker.downcallHandle(base.findOrThrow("WindowsCreateString"), FunctionDescriptor.of(INT, PTR, INT, PTR));

		try (Arena a = Arena.ofConfined()) {
			// 1 is the kind where objects may be used without a window loop.
			ok((int) start.invokeExact(1));
			String name = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
			MemorySegment out = a.allocate(PTR);
			ok((int) string.invokeExact(a.allocateFrom(ValueLayout.JAVA_CHAR, name.toCharArray()), name.length(), out));
			MemorySegment className = out.get(PTR, 0);
			MemorySegment found = a.allocate(PTR);
			int result = (int) factory.invokeExact(className, guid("2050c4ee-11a0-57de-aed7-c97c70338245"), found);
			int ignored = (int) stringDelete.invokeExact(className);
			ok(result);
			try (Com statics = new Com(found.get(PTR, 0))) {
				manager = await(a, pointer(a, statics.at, MANAGER_REQUEST));
			}
			if (isNull(manager)) throw new IllegalStateException("Windows gave no media controls");
		} catch (Throwable t) {
			throw wrap(t);
		}
	}

	@Override
	public Now now(Source from) throws Exception {
		try (Arena a = Arena.ofConfined(); Com session = session(a, from)) {
			if (session == null) return null;
			boolean playing = playing(a, session);
			long start;
			long end;
			long position;
			long updated;
			try (Com timeline = new Com(pointer(a, session.at, SESSION_TIMELINE))) {
				start = ticks(a, timeline.at, TIMELINE_START);
				end = ticks(a, timeline.at, TIMELINE_END);
				position = ticks(a, timeline.at, TIMELINE_POSITION);
				updated = ticks(a, timeline.at, TIMELINE_UPDATED) - EPOCH_MS;
			}
			try (Com properties = new Com(await(a, pointer(a, session.at, SESSION_PROPERTIES)))) {
				return new Now(text(a, properties.at, PROPERTIES_TITLE), artist(a, properties), text(a, properties.at, PROPERTIES_ALBUM), playing,
					Math.max(0, position - start), updated > 0 ? updated : System.currentTimeMillis(), Math.max(0, end - start));
			}
		} catch (Throwable t) {
			throw wrap(t);
		}
	}

	@Override
	public byte[] cover(Source from) throws Exception {
		try (Arena a = Arena.ofConfined(); Com session = session(a, from)) {
			if (session == null) return null;
			try (Com properties = new Com(await(a, pointer(a, session.at, SESSION_PROPERTIES)));
				Com reference = new Com(pointer(a, properties.at, PROPERTIES_COVER))) {
				if (isNull(reference.at)) return null;
				try (Com source = new Com(await(a, pointer(a, reference.at, COVER_OPEN)))) {
					MemorySegment out = a.allocate(PTR);
					ok((int) streamOver.invokeExact(source.at, stream, out));
					try (Com in = new Com(out.get(PTR, 0))) {
						return readAll(a, in.at);
					}
				}
			}
		} catch (Throwable t) {
			throw wrap(t);
		}
	}

	@Override
	public boolean press(Button button, Source from) throws Exception {
		try (Arena a = Arena.ofConfined(); Com session = session(a, from)) {
			if (session == null) return false;
			int slot = switch (button) {
				case PREVIOUS -> SESSION_PREVIOUS;
				case PLAY_PAUSE -> SESSION_TOGGLE;
				case NEXT -> SESSION_NEXT;
			};
			finish(a, pointer(a, session.at, slot), (op, out) -> ok((int) get.invokeExact(slot(op, ASYNC_RESULT), op, out)));
			return true;
		} catch (Throwable t) {
			throw wrap(t);
		}
	}

	/** The app that was chosen, or with {@code others} the one Windows itself would steer. */
	private Com session(Arena a, Source from) throws Throwable {
		Com best = null;
		int bestScore = 0;
		try (Com list = new Com(pointer(a, manager, MANAGER_SESSIONS))) {
			int size = number(a, list.at, LIST_SIZE);
			for (int i = 0; i < size; i++) {
				MemorySegment out = a.allocate(PTR);
				ok((int) listGet.invokeExact(slot(list.at, LIST_GET), list.at, i, out));
				Com session = new Com(out.get(PTR, 0));
				int score = 0;
				try {
					score = score(a, session, from.app());
				} catch (IllegalStateException e) {
					// An app that just closed stays in the list for a moment. That is no problem of the others.
					Skymochi.LOGGER.debug("Skipping a music app: {}", e.toString());
				} finally {
					if (score <= bestScore) session.close();
				}
				if (score <= bestScore) continue;
				if (best != null) best.close();
				best = session;
				bestScore = score;
			}
		} catch (Throwable t) {
			if (best != null) best.close();
			throw t;
		}
		if (best != null || !from.others()) return best;
		MemorySegment current = pointer(a, manager, MANAGER_CURRENT);
		return isNull(current) ? null : new Com(current);
	}

	/** The app itself goes before a browser, and of two alike the one that plays. 0 is not the app at all. */
	private int score(Arena a, Com session, App app) throws Throwable {
		int is = app.is(text(a, session.at, SESSION_APP));
		if (is == App.OTHER || is == App.MAYBE && !song(a, session)) return 0;
		return is * 2 + (playing(a, session) ? 1 : 0);
	}

	/** Sites that are not about music only have a title. */
	private boolean song(Arena a, Com session) throws Throwable {
		try (Com properties = new Com(await(a, pointer(a, session.at, SESSION_PROPERTIES)))) {
			return App.artist(artist(a, properties));
		}
	}

	private String artist(Arena a, Com properties) throws Throwable {
		String artist = text(a, properties.at, PROPERTIES_ARTIST);
		return artist.isBlank() ? text(a, properties.at, PROPERTIES_ALBUM_ARTIST) : artist;
	}

	private boolean playing(Arena a, Com session) throws Throwable {
		try (Com playback = new Com(pointer(a, session.at, SESSION_PLAYBACK))) {
			return number(a, playback.at, PLAYBACK_STATUS) == STATUS_PLAYING;
		}
	}

	private byte[] readAll(Arena a, MemorySegment in) throws Throwable {
		MemorySegment buffer = a.allocate(1 << 16);
		MemorySegment count = a.allocate(INT);
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		while (out.size() < MAX_COVER) {
			ok((int) read.invokeExact(slot(in, STREAM_READ), in, buffer, (int) buffer.byteSize(), count));
			int n = count.get(INT, 0);
			if (n <= 0) break;
			out.write(buffer.asSlice(0, n).toArray(ValueLayout.JAVA_BYTE));
		}
		return out.size() == 0 ? null : out.toByteArray();
	}

	// Calling

	/** Something Windows counts references to. It has to be given back once. */
	private final class Com implements AutoCloseable {
		final MemorySegment at;

		Com(MemorySegment at) {
			this.at = at;
		}

		@Override
		public void close() {
			if (isNull(at)) return;
			try {
				int ignored = (int) release.invokeExact(slot(at, RELEASE), at);
			} catch (Throwable t) {
				throw new IllegalStateException(t);
			}
		}
	}

	private interface Result {
		void take(MemorySegment op, MemorySegment out) throws Throwable;
	}

	private static boolean isNull(MemorySegment p) {
		return p.address() == 0;
	}

	private static MemorySegment slot(MemorySegment object, int slot) {
		if (isNull(object)) throw new IllegalStateException("Nothing to call");
		MemorySegment table = object.reinterpret(PTR.byteSize()).get(PTR, 0);
		return table.reinterpret((slot + 1) * PTR.byteSize()).getAtIndex(PTR, slot);
	}

	private MemorySegment pointer(Arena a, MemorySegment object, int slot) throws Throwable {
		MemorySegment out = a.allocate(PTR);
		ok((int) get.invokeExact(slot(object, slot), object, out));
		return out.get(PTR, 0);
	}

	private int number(Arena a, MemorySegment object, int slot) throws Throwable {
		MemorySegment out = a.allocate(INT);
		ok((int) get.invokeExact(slot(object, slot), object, out));
		return out.get(INT, 0);
	}

	/** A time, which Windows counts in steps of 100 nanoseconds, in milliseconds. */
	private long ticks(Arena a, MemorySegment object, int slot) throws Throwable {
		MemorySegment out = a.allocate(LONG);
		ok((int) get.invokeExact(slot(object, slot), object, out));
		return out.get(LONG, 0) / 10_000;
	}

	private String text(Arena a, MemorySegment object, int slot) throws Throwable {
		MemorySegment string = pointer(a, object, slot);
		// An empty text is a null pointer.
		if (isNull(string)) return "";
		try {
			MemorySegment length = a.allocate(INT);
			MemorySegment chars = (MemorySegment) stringText.invokeExact(string, length);
			return new String(chars.reinterpret(length.get(INT, 0) * 2L).toArray(ValueLayout.JAVA_CHAR));
		} finally {
			int ignored = (int) stringDelete.invokeExact(string);
		}
	}

	/** Waits for an operation, hands its result over and gives the operation back. */
	private MemorySegment finish(Arena a, MemorySegment operation, Result result) throws Throwable {
		try (Com op = new Com(operation)) {
			MemorySegment out = a.allocate(PTR);
			ok((int) query.invokeExact(slot(op.at, QUERY), op.at, asyncInfo, out));
			try (Com info = new Com(out.get(PTR, 0))) {
				long until = System.nanoTime() + WAIT_NANOS;
				int status;
				while ((status = number(a, info.at, ASYNC_STATUS)) == 0) {
					if (System.nanoTime() > until) {
						int ignored = (int) release.invokeExact(slot(info.at, ASYNC_CANCEL), info.at);
						throw new IllegalStateException("The music app does not answer");
					}
					Thread.sleep(2);
				}
				if (status != 1) throw new IllegalStateException("The music app refused, status " + status);
			}
			MemorySegment value = a.allocate(PTR);
			result.take(op.at, value);
			return value;
		}
	}

	private MemorySegment await(Arena a, MemorySegment operation) throws Throwable {
		return finish(a, operation, (op, out) -> ok((int) get.invokeExact(slot(op, ASYNC_RESULT), op, out))).get(PTR, 0);
	}

	private static void ok(int result) {
		if (result < 0) throw new IllegalStateException("Windows error 0x" + Integer.toHexString(result));
	}

	private static Exception wrap(Throwable t) {
		if (t instanceof Error e) throw e;
		return t instanceof Exception e ? e : new IllegalStateException(t);
	}

	private MemorySegment guid(String s) {
		UUID id = UUID.fromString(s);
		MemorySegment m = arena.allocate(16, 8);
		long high = id.getMostSignificantBits();
		m.set(INT, 0, (int) (high >>> 32));
		m.set(ValueLayout.JAVA_SHORT, 4, (short) (high >>> 16));
		m.set(ValueLayout.JAVA_SHORT, 6, (short) high);
		m.set(ValueLayout.JAVA_LONG_UNALIGNED.withOrder(ByteOrder.BIG_ENDIAN), 8, id.getLeastSignificantBits());
		return m;
	}
}
