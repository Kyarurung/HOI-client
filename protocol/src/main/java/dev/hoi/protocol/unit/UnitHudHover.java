package dev.hoi.protocol.unit;

import java.util.Objects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class UnitHudHover {
    private static final int KEY=161,TEXT=32767;
    public enum Part { LIST, ENTRENCHMENT, ACTION, ATTRITION, MISSION }
    private UnitHudHover() {}
    public record Request(long sequence,String key,Part part) implements CustomPacketPayload {
        public Request {
            Objects.requireNonNull(part);
            if(sequence<0||key.isBlank()||key.length()>KEY)throw new IllegalArgumentException("Invalid unit counter hover");
        }
        public static final Type<Request> TYPE=new Type<>(Identifier.parse("hoi:unit_hud_hover_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.of(
                (b,p)->{b.writeVarLong(p.sequence);b.writeUtf(p.key,KEY);b.writeEnum(p.part);},b->new Request(b.readVarLong(),b.readUtf(KEY),b.readEnum(Part.class)));
        @Override public Type<Request> type(){return TYPE;}
    }
    public record Tooltip(long sequence,String text,String delayed) implements CustomPacketPayload {
        public Tooltip {
            if(sequence<0||text.length()>TEXT||delayed.length()>TEXT)throw new IllegalArgumentException("Invalid unit counter tooltip");
        }
        public static final Type<Tooltip> TYPE=new Type<>(Identifier.parse("hoi:unit_hud_tooltip_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Tooltip> CODEC=StreamCodec.of(
                (b,p)->{b.writeVarLong(p.sequence);b.writeUtf(p.text,TEXT);b.writeUtf(p.delayed,TEXT);},b->new Tooltip(b.readVarLong(),b.readUtf(TEXT),b.readUtf(TEXT)));
        @Override public Type<Tooltip> type(){return TYPE;}
    }
}
