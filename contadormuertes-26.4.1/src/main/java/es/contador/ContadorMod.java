package es.contador;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ContadorMod implements ModInitializer {
	private static final Logger LOG = LoggerFactory.getLogger("contadormuertes");
	private static final Gson GSON = new Gson();

	private final Map<UUID, Integer> muertes = new HashMap<>();
	private Path archivo;
	private int ticks;

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.clientboundPlay().register(DatosPayload.TYPE, DatosPayload.CODEC);

		ServerLifecycleEvents.SERVER_STARTED.register(this::cargar);

		// /contadormuertes reiniciar [jugador]  (solo administradores)
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
				Commands.literal("contadormuertes")
						.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
						.then(Commands.literal("reiniciar")
								.executes(ctx -> {
									muertes.clear();
									guardar();
									ctx.getSource().sendSuccess(() -> Component.literal(
											"Contadores de muertes reiniciados"), true);
									return 1;
								})
								.then(Commands.argument("jugador", StringArgument.word())
										.executes(ctx -> {
											String nombre = StringArgument.getString(ctx, "jugador");
											ServerPlayer jugador = ctx.getSource().getServer()
													.getPlayerList().getPlayerByName(nombre);
											if (jugador == null) {
												ctx.getSource().sendFailure(Component.literal(
														nombre + " no está conectado"));
												return 0;
											}
											muertes.remove(jugador.getUUID());
											guardar();
											ctx.getSource().sendSuccess(() -> Component.literal(
													"Contador de " + nombre + " reiniciado"), true);
											return 1;
										})))));

		ServerLivingEntityEvents.AFTER_DEATH.register((entidad, causa) -> {
			if (entidad instanceof ServerPlayer jugador && !loMatoUnJugador(jugador, causa)) {
				muertes.merge(jugador.getUUID(), 1, Integer::sum);
				guardar();
			}
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			// Dos veces por segundo
			if (++ticks % 10 == 0) enviar(server);
		});
	}

	private static boolean loMatoUnJugador(ServerPlayer victima, DamageSource causa) {
		// Golpe directo, flechas, tridentes, etc.
		Entity atacante = causa.getEntity();
		if (atacante instanceof Player && atacante != victima) return true;

		// Caída, lava, vacío... después de que otro jugador te golpeara
		if (atacante == null) {
			Entity responsable = victima.getKillCredit();
			return responsable instanceof Player && responsable != victima;
		}

		return false;
	}

	private void enviar(MinecraftServer server) {
		List<DatosPayload.Jugador> lista = server.getPlayerList().getPlayers().stream()
				.map(p -> new DatosPayload.Jugador(p.getUUID(), muertes.getOrDefault(p.getUUID(), 0),
						p.getHealth(), p.getAbsorptionAmount()))
				.toList();
		DatosPayload datos = new DatosPayload(lista);

		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			// Los que no tengan el mod pueden seguir jugando
			if (ServerPlayNetworking.canSend(p, DatosPayload.TYPE)) {
				ServerPlayNetworking.send(p, datos);
			}
		}
	}

	private void cargar(MinecraftServer server) {
		muertes.clear();
		archivo = server.getWorldPath(LevelResource.ROOT).resolve("contadormuertes.json");
		if (!Files.exists(archivo)) return;

		try {
			Map<UUID, Integer> guardado = GSON.fromJson(Files.readString(archivo),
					new TypeToken<Map<UUID, Integer>>() { }.getType());
			if (guardado != null) muertes.putAll(guardado);
		} catch (IOException | RuntimeException e) {
			LOG.error("No se pudo leer {}", archivo, e);
			archivo = null; // no sobrescribir un archivo dañado
		}
	}

	private void guardar() {
		if (archivo == null) return;

		try {
			Files.writeString(archivo, GSON.toJson(muertes));
		} catch (IOException e) {
			LOG.error("No se pudo guardar {}", archivo, e);
		}
	}
}
