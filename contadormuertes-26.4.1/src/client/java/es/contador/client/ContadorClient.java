package es.contador.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.platform.InputConstants;
import es.contador.DatosPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.sdl.SDLScancode;

public class ContadorClient implements ClientModInitializer {
	public static final Map<UUID, DatosPayload.Jugador> DATOS = new HashMap<>();

	private static final int X = 4;
	private static final int CARA = 10;
	private static final int FILA = 12;
	private static final int BLANCO = 0xFFFFFFFF;
	private static final int ROJO = 0xFFFF5555;
	private static final int FONDO = 0x80000000;

	private static final Path CONFIG =
			FabricLoader.getInstance().getConfigDir().resolve("contadormuertes.txt");
	private static boolean mostrarCoordenadas = true;

	@Override
	public void onInitializeClient() {
		cargarConfig();

		KeyMapping tecla = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.contadormuertes.coordenadas", InputConstants.Type.KEYBOARD,
				SDLScancode.SDL_SCANCODE_H, KeyMapping.Category.MISC));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (tecla.consumeClick()) {
				mostrarCoordenadas = !mostrarCoordenadas;
				guardarConfig();
				if (client.player != null) {
					client.player.sendOverlayMessage(Component.translatable(mostrarCoordenadas
							? "contadormuertes.coordenadas.on" : "contadormuertes.coordenadas.off"));
				}
			}
		});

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

		if (!mostrarCoordenadas) return;

		BlockPos pos = mc.player.blockPosition();
		String coords = "X: " + pos.getX() + "  Y: " + pos.getY() + "  Z: " + pos.getZ();
		graphics.fill(X - 2, y + 1, X + font.width(coords) + 2, y + 12, FONDO);
		graphics.text(font, coords, X, y + 3, BLANCO, true);
	}

	private static void cargarConfig() {
		try {
			if (Files.exists(CONFIG)) {
				mostrarCoordenadas = !Files.readString(CONFIG).trim().equals("false");
			}
		} catch (IOException e) {
			// Si no se puede leer, se quedan activadas
		}
	}

	private static void guardarConfig() {
		try {
			Files.writeString(CONFIG, String.valueOf(mostrarCoordenadas));
		} catch (IOException e) {
			// La elección solo durará hasta cerrar el juego
		}
	}
}
