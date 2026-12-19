package com.cart3r.slendymc.net;

import com.cart3r.slendymc.SlendyMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record FogPayload(boolean active) implements CustomPayload {
    public static final CustomPayload.Id<FogPayload> ID =
            new CustomPayload.Id<>(Identifier.of(SlendyMC.MOD_ID, "fog"));
    public static final PacketCodec<ByteBuf, FogPayload> CODEC =
            PacketCodecs.BOOL.xmap(FogPayload::new, FogPayload::active);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
}
