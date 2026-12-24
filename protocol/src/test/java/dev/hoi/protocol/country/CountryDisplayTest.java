package dev.hoi.protocol.country;

import dev.hoi.protocol.country.CountryDisplay.*;
import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CountryDisplayTest {
    @Test void tableCarriesServerChosenNamesFlagKeysAndColors() {
        var table=new Table(List.of(new Entry("KOR","고려민주연방공화국","KOR_federation",0x4d64af),new Entry("PRK","조선민주주의인민공화국","PRK",0)));
        assertEquals("KOR_federation",table.country("KOR").orElseThrow().flag());
        assertTrue(table.country("JAP").isEmpty());
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        Table.CODEC.encode(buffer,table);assertEquals(table,Table.CODEC.decode(buffer));assertEquals(0,buffer.readableBytes());
        for(int color:new int[]{-1,0x1000000})assertThrows(IllegalArgumentException.class,()->new Entry("KOR","a","KOR",color));
        assertThrows(IllegalArgumentException.class,()->new Table(List.of(new Entry("KOR","a","KOR",0),new Entry("KOR","b","KOR",0))));
        for(String flag:new String[]{"","bad flag","x".repeat(129)})assertThrows(IllegalArgumentException.class,()->new Entry("KOR","a",flag,0));
        assertThrows(IllegalArgumentException.class,()->new Entry("kor","a","KOR",0));
        assertThrows(IllegalArgumentException.class,()->new Entry("KOR",null,"KOR",0));assertEquals("",new Entry("ZZX","","ZZX",0).name());
    }
}
