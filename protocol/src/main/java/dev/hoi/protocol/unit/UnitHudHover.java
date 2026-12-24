package dev.hoi.protocol.unit;

import java.util.List;
import java.util.Objects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class UnitHudHover {
    public static final int MAX_KEYS=512,MAX_CHARACTERS=30000;
    private static final int KEY=161,TEXT=32767;
    public enum Part { LIST, ENTRENCHMENT, ACTION, ATTRITION, MISSION }
    private UnitHudHover() {}
    public record Request(long sequence,List<String> keys,Part part,boolean coarse) implements CustomPacketPayload {
        public Request {
            Objects.requireNonNull(part);keys=List.copyOf(keys);
            if(sequence<0||keys.isEmpty()||keys.size()>MAX_KEYS||keys.stream().anyMatch(key->key.isBlank()||key.length()>KEY)||keys.stream().mapToInt(String::length).sum()>MAX_CHARACTERS)
                throw new IllegalArgumentException("Invalid unit counter hover");
        }
        public static final Type<Request> TYPE=new Type<>(Identifier.parse("hoi:unit_hud_hover_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.of(
                (b,p)->{b.writeVarLong(p.sequence);b.writeVarInt(p.keys.size());for(String key:p.keys)b.writeUtf(key,KEY);b.writeEnum(p.part);b.writeBoolean(p.coarse);},b->{
                    long sequence=b.readVarLong();int count=b.readVarInt();if(count<0||count>MAX_KEYS)throw new IllegalArgumentException("Too many unit counter keys");
                    var keys=new java.util.ArrayList<String>(count);for(int i=0;i<count;i++)keys.add(b.readUtf(KEY));return new Request(sequence,keys,b.readEnum(Part.class),b.readBoolean());
                });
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
