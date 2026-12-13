package dev.hoi.protocol.country;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CountryAmountTest {
    @Test void actionAmountHasPositiveLongCapacityAndNoAdditionalCountryOrEquipmentAuthority() {
        String token=UUID.randomUUID().toString(),session=UUID.randomUUID().toString();
        assertEquals(Long.MAX_VALUE,new CountryPayloads.Action(token,session,2,"access",Long.MAX_VALUE).amount());
        assertEquals(0,new CountryPayloads.Action(token,session,2,"access").amount());
        assertThrows(IllegalArgumentException.class,()->new CountryPayloads.Action(token,session,2,"access",-1));
        assertThrows(IllegalArgumentException.class,()->new CountryPayloads.Action(token,session,2,"x".repeat(2401),1));
    }
    @Test void actionViewHasNoAmountInputAndIgnoresTheRemovedField() {
        var gson=new Gson();
        assertFalse(gson.toJson(new CountryView.Action("access","Access","",true)).contains("amountInput"));
        var action=gson.fromJson("{\"id\":\"access\",\"name\":\"Access\",\"detail\":\"\",\"enabled\":true,\"amountInput\":{\"equipmentName\":\"Equipment\",\"stock\":3}}",CountryView.Action.class);
        assertEquals(new CountryView.Action("access","Access","",true),new CountryView.Action(action.id(),action.name(),action.detail(),action.enabled()));
    }
    @Test void versionTwoCodecRoundTripsLongMaximumAndConsumesTheWholePacket() {
        var request=new CountryPayloads.Action(UUID.randomUUID().toString(),UUID.randomUUID().toString(),4,"access",Long.MAX_VALUE);
        var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
        try {
            CountryPayloads.Action.CODEC.encode(buffer,request);
            assertEquals(request,CountryPayloads.Action.CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
            assertEquals("hoi:country_action_v2",request.type().id().toString());
        } finally {buffer.release();}
    }
    @Test void stateControlSelectionOfEveryPageEntryFitsOneRequest() {
        var states=java.util.stream.Stream.generate(()->UUID.randomUUID().toString()).limit(64).toList();
        var request=new CountryPayloads.Action(UUID.randomUUID().toString(),UUID.randomUUID().toString(),4,"transfer:"+String.join(",",states));
        var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
        try {
            CountryPayloads.Action.CODEC.encode(buffer,request);
            assertEquals(request,CountryPayloads.Action.CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
}
