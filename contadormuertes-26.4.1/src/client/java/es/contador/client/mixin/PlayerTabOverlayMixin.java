package es.contador.client.mixin;

import es.contador.DatosPayload;
import es.contador.client.ContadorClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Añade la vida detrás del nombre en la lista TAB. */
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
	@Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
	private void contador$vida(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
		DatosPayload.Jugador datos = ContadorClient.DATOS.get(info.getProfile().id());
		if (datos == null) return;

		// 1 corazón = 2 puntos de vida
		var texto = cir.getReturnValue().copy()
				.append(Component.literal("  ❤ " + corazones(datos.vida())).withStyle(ChatFormatting.RED));

		if (datos.absorcion() > 0) {
			texto.append(Component.literal(" +" + corazones(datos.absorcion())).withStyle(ChatFormatting.GOLD));
		}

		cir.setReturnValue(texto);
	}

	private static String corazones(float puntos) {
		// Redondea hacia arriba al medio corazón, como la barra de vida
		double valor = Math.ceil(puntos) / 2.0;
		return valor == Math.floor(valor) ? String.valueOf((int) valor) : String.valueOf(valor);
	}
}
