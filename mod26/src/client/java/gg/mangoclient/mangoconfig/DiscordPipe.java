package gg.mangoclient.mangoconfig;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Discord's local RPC connection, on the JDK alone: a named pipe on Windows, a Unix domain socket on Linux and macOS (Java 16+).
 * Looks where every Discord build puts its socket: the plain install, Flatpak, Snap, and Vesktop/Vencord, in the runtime and temp
 * folders. Frames are Discord's: a little-endian opcode and length, then JSON.
 */
final class DiscordPipe implements Closeable {
	private static final int HANDSHAKE = 0;
	private static final int FRAME = 1;
	private static final int CLOSE = 2;

	private final Transport transport;

	private DiscordPipe(Transport transport) {
		this.transport = transport;
	}

	/** Connects and says hello as {@code clientId}; throws when no Discord is listening. */
	static DiscordPipe open(long clientId) throws IOException {
		IOException last = null;
		for (String candidate : candidates()) {
			Transport t;
			try {
				t = candidate.startsWith("\\\\") ? new WindowsPipe(candidate) : new UnixSocket(Path.of(candidate));
			} catch (IOException | RuntimeException e) {
				last = e instanceof IOException io ? io : new IOException(e);
				continue;
			}
			DiscordPipe pipe = new DiscordPipe(t);
			try {
				JsonObject hello = new JsonObject();
				hello.addProperty("v", 1);
				hello.addProperty("client_id", Long.toString(clientId));
				pipe.write(HANDSHAKE, hello);
				JsonObject ready = pipe.read();
				if (ready != null && "READY".equals(str(ready, "evt"))) return pipe;
			} catch (IOException e) {
				last = e;
			}
			pipe.close();
		}
		throw last != null ? last : new IOException("Discord is not running");
	}

	/** Sets the activity shown on the profile; null clears it. */
	void setActivity(JsonObject activity) throws IOException {
		JsonObject args = new JsonObject();
		args.addProperty("pid", ProcessHandle.current().pid());
		if (activity != null) args.add("activity", activity);
		JsonObject cmd = new JsonObject();
		cmd.addProperty("cmd", "SET_ACTIVITY");
		cmd.add("args", args);
		cmd.addProperty("nonce", UUID.randomUUID().toString());
		write(FRAME, cmd);
		JsonObject answer = read();
		if (answer == null) throw new IOException("Discord closed the connection");
		if ("ERROR".equals(str(answer, "evt"))) throw new IOException("Discord refused the activity");
	}

	private void write(int op, JsonObject json) throws IOException {
		byte[] body = json.toString().getBytes(StandardCharsets.UTF_8);
		ByteBuffer frame = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
		frame.putInt(op).putInt(body.length).put(body).flip();
		transport.write(frame);
	}

	/** The next frame as JSON; null when Discord closed the connection. */
	private JsonObject read() throws IOException {
		ByteBuffer head = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
		if (!transport.readFully(head)) return null;
		head.flip();
		int op = head.getInt();
		int length = head.getInt();
		if (length < 0 || length > 1 << 20) throw new IOException("Bad frame from Discord");
		ByteBuffer body = ByteBuffer.allocate(length);
		if (!transport.readFully(body)) return null;
		if (op == CLOSE) return null;
		try {
			return JsonParser.parseString(new String(body.array(), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IOException("Bad frame from Discord", e);
		}
	}

	@Override
	public void close() {
		try {
			transport.close();
		} catch (IOException ignored) {
			// going away anyway
		}
	}

	/** Every place a Discord client may listen, in order. */
	static List<String> candidates() {
		List<String> out = new ArrayList<>();
		boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
		for (int i = 0; i < 10; i++) {
			if (windows) {
				out.add("\\\\.\\pipe\\discord-ipc-" + i);
				continue;
			}
			for (String base : bases()) {
				for (String sub : new String[] {"", "app/com.discordapp.Discord/", "app/com.discordapp.DiscordCanary/", "snap.discord/",
					"snap.discord-canary/", "app/dev.vencord.Vesktop/", ".flatpak/dev.vencord.Vesktop/xdg-run/"}) {
					String p = base + "/" + sub + "discord-ipc-" + i;
					if (Files.exists(Path.of(p))) out.add(p);
				}
			}
		}
		return out;
	}

	/** The folders Discord uses on Linux and macOS: the runtime folder first, then the temp folders. */
	private static List<String> bases() {
		List<String> out = new ArrayList<>();
		for (String env : new String[] {"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
			String v = System.getenv(env);
			if (v != null && !v.isBlank()) out.add(v.endsWith("/") ? v.substring(0, v.length() - 1) : v);
		}
		out.add("/tmp");
		return out.stream().distinct().toList();
	}

	private static String str(JsonObject o, String key) {
		return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
	}

	private interface Transport extends Closeable {
		void write(ByteBuffer data) throws IOException;

		/** Fills {@code into}; false at the end of the stream. */
		boolean readFully(ByteBuffer into) throws IOException;
	}

	private static final class UnixSocket implements Transport {
		private final SocketChannel channel;

		UnixSocket(Path path) throws IOException {
			channel = SocketChannel.open(StandardProtocolFamily.UNIX);
			channel.connect(UnixDomainSocketAddress.of(path));
		}

		@Override
		public void write(ByteBuffer data) throws IOException {
			while (data.hasRemaining()) channel.write(data);
		}

		@Override
		public boolean readFully(ByteBuffer into) throws IOException {
			while (into.hasRemaining()) if (channel.read(into) < 0) return false;
			return true;
		}

		@Override
		public void close() throws IOException {
			channel.close();
		}
	}

	private static final class WindowsPipe implements Transport {
		private final RandomAccessFile pipe;

		WindowsPipe(String name) throws IOException {
			pipe = new RandomAccessFile(name, "rw");
		}

		@Override
		public void write(ByteBuffer data) throws IOException {
			pipe.write(data.array(), data.position(), data.remaining());
			data.position(data.limit());
		}

		@Override
		public boolean readFully(ByteBuffer into) throws IOException {
			while (into.hasRemaining()) {
				int n = pipe.read(into.array(), into.position(), into.remaining());
				if (n < 0) return false;
				into.position(into.position() + n);
			}
			return true;
		}

		@Override
		public void close() throws IOException {
			pipe.close();
		}
	}
}
