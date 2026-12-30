package com.pearlfinder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** A server sends an empty packet on "pearlfinder:opt_out" to turn the mod off. */
public record OptOutPayload() implements CustomPacketPayload {
	public static final Type<OptOutPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath("pearlfinder", "opt_out"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OptOutPayload> CODEC =
			StreamCodec.unit(new OptOutPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
