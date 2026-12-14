package gg.mangoclient.mangoconfig.modules;

import gg.mangoclient.mangoconfig.Option;
import gg.mangoclient.mangoconfig.TextModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;

/** Which server this is, and how busy it is. */
public class ServerModule extends TextModule {
	private final Option.Choice shows =
		new Option.Choice("shows", "Show", 0, "Address", "Name");
	private final Option.Bool players = new Option.Bool("players", "Player count", true);

	public ServerModule() {
		super("server", "Server", "Server address in the HUD", false, 0.01f, 0.22f);
		options.add(shows);
		options.add(players);
	}

	private String where(Minecraft mc, boolean preview) {
		ServerData info = mc.getCurrentServer();
		if (info == null) return preview ? "play.example.net" : "Singleplayer";
		String name = shows.is("Name") && info.name != null && !info.name.isBlank() ? info.name : info.ip;
		return name == null || name.isBlank() ? "Server" : name;
	}

	private int online(Minecraft mc) {
		ClientPacketListener handler = mc.getConnection();
		return handler == null ? 0 : handler.getOnlinePlayers().size();
	}

	@Override
	protected List<String> lines(Minecraft mc, boolean preview) {
		List<String> out = new ArrayList<>();
		out.add(where(mc, preview));
		if (players.value) {
			int count = online(mc);
			out.add(count + (count == 1 ? " player" : " players"));
		}
		return out;
	}
}
