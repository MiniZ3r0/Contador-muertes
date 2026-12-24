package es.contador.client;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import es.contador.DatosPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

public class ContadorClient implements ClientModInitializer {
	public static final Map<UUID, DatosPayload.Jugador> DATOS = new HashMap<>();

	private static final int X = 4;
	private static final int CARA = 10;
	private static final int FILA = 12;
	private static final int BLANCO = 0xFFFFFFFF;
	private static final int ROJO = 0xFFFF5555;
	private static final int FONDO = 0x80000000;

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(DatosPayload.TYPE, (payload, context) -> {
			DATOS.clear();
			payload.jugadores().forEach(j -> DATOS.put(j.uuid(), j));
		});

		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> DATOS.clear());

		HudElementRegistry.addLast(
				Identifier.fromNamespaceAndPath("contadormuertes", "hud"), ContadorClient::dibujar);
	}

	private static void dibujar(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		// Se oculta con F1 y con la pantalla F3
		if (mc.player == null || mc.getConnection() == null
				|| mc.gui.hud.isHidden() || mc.debugEntries.isOverlayVisible()) return;

		Font font = mc.font;
		int y = 4;

		List<PlayerInfo> jugadores = mc.getConnection().getOnlinePlayers().stream()
				.filter(info -> DATOS.containsKey(info.getProfile().id()))
				.sorted(Comparator
						.comparingInt((PlayerInfo info) -> DATOS.get(info.getProfile().id()).muertes())
						.reversed()
						.thenComparing(info -> info.getProfile().name()))
				.toList();

		for (PlayerInfo info : jugadores) {
			String nombre = info.getProfile().name();
			String numero = String.valueOf(DATOS.get(info.getProfile().id()).muertes());
			int xNombre = X + CARA + 4;
			int xNumero = xNombre + font.width(nombre) + 6;

			graphics.fill(X - 2, y - 1, xNumero + font.width(numero) + 2, y + CARA + 1, FONDO);
			PlayerFaceExtractor.extractRenderState(graphics, info.getSkin(), X, y, CARA);
			graphics.text(font, nombre, xNombre, y + 1, BLANCO, true);
			graphics.text(font, numero, xNumero, y + 1, ROJO, true);
			y += FILA;
		}

		BlockPos pos = mc.player.blockPosition();
		String coords = "X: " + pos.getX() + "  Y: " + pos.getY() + "  Z: " + pos.getZ();
		graphics.fill(X - 2, y + 1, X + font.width(coords) + 2, y + 12, FONDO);
		graphics.text(font, coords, X, y + 3, BLANCO, true);
	}
}
