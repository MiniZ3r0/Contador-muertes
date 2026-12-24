package es.contador;

import java.util.List;
import java.util.UUID;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Paquete que el servidor envía a cada cliente con las muertes y la vida. */
public record DatosPayload(List<Jugador> jugadores) implements CustomPacketPayload {
	public record Jugador(UUID uuid, int muertes, float vida, float absorcion) {
		public static final StreamCodec<ByteBuf, Jugador> CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, Jugador::uuid,
				ByteBufCodecs.VAR_INT, Jugador::muertes,
				ByteBufCodecs.FLOAT, Jugador::vida,
				ByteBufCodecs.FLOAT, Jugador::absorcion,
				Jugador::new);
	}

	public static final Type<DatosPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath("contadormuertes", "datos"));

	public static final StreamCodec<ByteBuf, DatosPayload> CODEC = StreamCodec.composite(
			Jugador.CODEC.apply(ByteBufCodecs.list()), DatosPayload::jugadores,
			DatosPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
