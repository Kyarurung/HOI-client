package dev.hoi.client.ui.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudMenuBarTest {
    @Test void fuelTrendUsesOriginalIconsDaysColorsAndStockGauge() {
        var gson=new com.google.gson.Gson();
        var up=gson.fromJson("{\"fuel\":500,\"fuelRatio\":0.25,\"fuelDailyChange\":100,\"fuelDays\":15}",dev.hoi.protocol.country.CountryHud.NationalIndicators.class);
        var down=gson.fromJson("{\"fuel\":500,\"fuelRatio\":0.25,\"fuelDailyChange\":-100,\"fuelDays\":5}",dev.hoi.protocol.country.CountryHud.NationalIndicators.class);
        for(String change:new String[]{"100","0","-100","null"}) {
            var full=gson.fromJson("{\"fuel\":2000,\"fuelRatio\":1,\"fuelDailyChange\":"+change+",\"fuelDays\":0}",dev.hoi.protocol.country.CountryHud.NationalIndicators.class);
            assertEquals("가득 참",HudMenuBar.fuelIndicator(full).value());
            assertEquals(0xFF009F03,HudMenuBar.indicatorColor(HudMenuBar.fuelIndicator(full)));
        }
        var rising=HudMenuBar.fuelIndicator(up);var falling=HudMenuBar.fuelIndicator(down);
        assertEquals("15 일",rising.value());assertEquals("5 일",falling.value());
        assertEquals("fuel_increasing",HudMenuBar.icon(rising));assertEquals("fuel_decreasing",HudMenuBar.icon(falling));
        assertEquals(0xFF009F03,HudMenuBar.indicatorColor(rising));assertEquals(0xFFFF3232,HudMenuBar.indicatorColor(falling));
        assertEquals(.25,rising.ratio());assertEquals(.25,falling.ratio());
        assertEquals("fuel",HudMenuBar.icon(HudMenuBar.fuelIndicator(dev.hoi.protocol.country.CountryHud.NationalIndicators.UNKNOWN)));
    }
    @Test void fuelDaysFollowTheOriginalTopBarText() {
        var gson=new com.google.gson.Gson();
        java.util.function.BiFunction<String,String,HudMenuBar.HudIndicator> fuel=(amount,trend)->HudMenuBar.fuelIndicator(gson.fromJson(
                "{\"fuel\":"+amount+",\"fuelRatio\":0.25,"+trend+"}",dev.hoi.protocol.country.CountryHud.NationalIndicators.class));
        assertEquals("54 일",fuel.apply("500","\"fuelDailyChange\":-10,\"fuelDays\":54.5").value());
        assertEquals("55 일",fuel.apply("500","\"fuelDailyChange\":-10,\"fuelDays\":54.6").value());
        assertEquals("364 일",fuel.apply("500","\"fuelDailyChange\":10,\"fuelDays\":364.9").value());
        assertEquals("1.0 년",fuel.apply("500","\"fuelDailyChange\":10,\"fuelDays\":365").value());
        assertEquals("1.2 년",fuel.apply("500","\"fuelDailyChange\":10,\"fuelDays\":438").value());
        var still=fuel.apply("500","\"fuelDailyChange\":0");
        assertEquals("5.0 년",still.value());assertEquals("fuel",HudMenuBar.icon(still));assertEquals(0xFF009F03,HudMenuBar.indicatorColor(still));
        var lasting=fuel.apply("500","\"fuelDailyChange\":-0.1,\"fuelDays\":5000");
        assertEquals("5.0 년",lasting.value());assertEquals("fuel",HudMenuBar.icon(lasting));assertEquals(0xFFFF3232,HudMenuBar.indicatorColor(lasting));
        var topped=fuel.apply("500","\"fuelDailyChange\":10,\"fuelDays\":0.5");
        assertEquals("가득 참",topped.value());assertEquals("fuel_increasing",HudMenuBar.icon(topped));assertEquals(0xFF009F03,HudMenuBar.indicatorColor(topped));
        var empty=fuel.apply("0.5","\"fuelDailyChange\":-10,\"fuelDays\":0.05");
        assertEquals("0",empty.value());assertEquals("fuel_increasing",HudMenuBar.icon(empty));assertEquals(0xFFFF3232,HudMenuBar.indicatorColor(empty));
    }
    @Test void manpowerConvoysAndRatiosUseTheOriginalTopBarFormats() {
        assertEquals("778.91K",new HudMenuBar.HudIndicator("manpower","인력",778_913L,HudMenuBar.HudFormat.NUMBER).value());
        assertEquals("2.86M",new HudMenuBar.HudIndicator("manpower","인력",2_860_512L,HudMenuBar.HudFormat.NUMBER).value());
        assertEquals("528.27K",new HudMenuBar.HudIndicator("manpower","인력",528_279L,HudMenuBar.HudFormat.NUMBER).value());
        assertEquals("1.00K",new HudMenuBar.HudIndicator("manpower","인력",1000L,HudMenuBar.HudFormat.NUMBER).value());
        assertEquals("999",new HudMenuBar.HudIndicator("manpower","인력",999L,HudMenuBar.HudFormat.NUMBER).value());
        assertEquals("868",new HudMenuBar.HudIndicator("convoys","수송",868L,HudMenuBar.HudFormat.NUMBER).value());
        assertEquals("10K",new HudMenuBar.HudIndicator("convoys","수송",10_999L,HudMenuBar.HudFormat.NUMBER).value());
        assertEquals("66%",new HudMenuBar.HudIndicator("stability","안정도",.6699,HudMenuBar.HudFormat.PERCENT).value());
        assertEquals("99%",new HudMenuBar.HudIndicator("war_support","전쟁 지지도",.999,HudMenuBar.HudFormat.PERCENT).value());
        assertEquals("69%",new HudMenuBar.HudIndicator("party_support","정당 인기도",.6999,HudMenuBar.HudFormat.PERCENT).value());
        assertEquals("29%",new HudMenuBar.HudIndicator("supplies","보급",.29,HudMenuBar.HudFormat.PERCENT).value());
        assertEquals("30",new HudMenuBar.HudIndicator("army_experience","육군 경험치",29.999999999999996,HudMenuBar.HudFormat.EXPERIENCE).value());
        assertEquals("-8",HudMenuBar.politicalPower(-8.7));
    }
    @Test void suppliesUseTheAuthoritativeRatioAndFactoriesKeepFiveDigits() {
        assertEquals("0%", new HudMenuBar.HudIndicator("supplies", "보급", null, HudMenuBar.HudFormat.PERCENT).value());
        var full = new HudMenuBar.HudIndicator("supplies", "보급", 1.0, HudMenuBar.HudFormat.PERCENT);
        var shortfall = new HudMenuBar.HudIndicator("supplies", "보급", .99, HudMenuBar.HudFormat.PERCENT);
        assertEquals("100%", full.value());
        assertEquals(0xFFFFFFFF, HudMenuBar.indicatorColor(full));
        assertEquals("99%", shortfall.value());
        assertEquals(0xFFFF3232, HudMenuBar.indicatorColor(shortfall));
        for(double ratio:new double[]{0,.5,.99,.9999,1}) {
            var item=new HudMenuBar.HudIndicator("supplies","보급",ratio,HudMenuBar.HudFormat.PERCENT,"보급 효율",ratio);
            assertEquals(ratio<1?0xFFFF3232:0xFFFFFFFF,HudMenuBar.indicatorColor(item));
        }
        assertEquals("99%",new HudMenuBar.HudIndicator("supplies","보급",.9999,HudMenuBar.HudFormat.PERCENT).value());
        assertEquals("0%",new HudMenuBar.HudIndicator("supplies","보급",0,HudMenuBar.HudFormat.PERCENT).value());
        assertEquals("99999", new HudMenuBar.HudIndicator("factories", "공장", 99999, HudMenuBar.HudFormat.NUMBER).value());
    }
    @Test void signedRatiosAndLimitedCountersKeepFullDigits() {
        assertEquals("-100%", new HudMenuBar.HudIndicator("stability", "안정도", -1.0, HudMenuBar.HudFormat.PERCENT).value());
        assertEquals("100%", new HudMenuBar.HudIndicator("party", "정당 인기도", 1.0, HudMenuBar.HudFormat.PERCENT).value());
        assertEquals("1000", new HudMenuBar.HudIndicator("army_xp", "육군 경험치", 1000.0, HudMenuBar.HudFormat.EXPERIENCE).value());
        assertEquals("999", new HudMenuBar.HudIndicator("nuclear", "핵", 1200.0, HudMenuBar.HudFormat.NUCLEAR).value());
        assertEquals("0", new HudMenuBar.HudIndicator("nuclear", "핵", null, HudMenuBar.HudFormat.NUCLEAR).value());
    }
    @Test void politicalPowerTruncatesAtTheRequestedBoundaries() {
        assertEquals("0",HudMenuBar.politicalPower(null));
        assertEquals("-2000",HudMenuBar.politicalPower(-2000.0));
        assertEquals("-0",HudMenuBar.politicalPower(-0.5));
        assertEquals("73",HudMenuBar.politicalPower(73.99));
        assertEquals("999",HudMenuBar.politicalPower(999.99));
        assertEquals("1000",HudMenuBar.politicalPower(1000.0));
        assertEquals("1099",HudMenuBar.politicalPower(1099.99));
        assertEquals("1350",HudMenuBar.politicalPower(1350.0));
        assertEquals("1999",HudMenuBar.politicalPower(1999.99));
        assertEquals("2000",HudMenuBar.politicalPower(2000.0));
    }
    @Test void commandPowerDropsDecimalsAndMissingIndicatorsDisplayZero() {
        assertEquals("0",new HudMenuBar.HudIndicator("command_power","지휘력",null,HudMenuBar.HudFormat.COMMAND_POWER).value());
        assertEquals("0",new HudMenuBar.HudIndicator("command_power","지휘력",0.99,HudMenuBar.HudFormat.COMMAND_POWER).value());
        assertEquals("150",new HudMenuBar.HudIndicator("command_power","지휘력",150.75,HudMenuBar.HudFormat.COMMAND_POWER).value());
        assertEquals("999",new HudMenuBar.HudIndicator("command_power","지휘력",999.99,HudMenuBar.HudFormat.COMMAND_POWER).value());
    }
    @Test void unknownCountryUsesNoDefaultNationalFlag() {
        assertEquals("",HudMenuBar.flagTexture(""));
        assertEquals("",HudMenuBar.flagTexture(null));
        assertEquals("country/kor/flag",HudMenuBar.flagTexture("KOR"));
    }
    @Test void moneyUsesTrillionsWithAtMostThreeDecimalsAndRawNumbersKeepTwo() {
        assertEquals("123.46",HudMenuBar.number(123.456789));
        assertEquals("7,043억",HudMenuBar.money(704.314));
        assertEquals("1.707조",HudMenuBar.money(1707.123456));
        assertEquals("10.000조",HudMenuBar.money(10000.0));
        assertEquals("27.796조",HudMenuBar.money(27796.6));
        assertEquals("1.000조",HudMenuBar.money(1000.0));
        assertEquals("0억",HudMenuBar.money(0.0));
        assertEquals("1조",HudMenuBar.money(999.96));
        assertEquals("9,999억",HudMenuBar.money(999.94));
        assertEquals("15억",HudMenuBar.money(1.5));
        assertEquals("0",HudMenuBar.money(null));
        assertEquals("9223372036854775807",HudMenuBar.rawNumber(Long.MAX_VALUE));
        assertEquals("-2.35",HudMenuBar.rawNumber(-2.345));
        assertEquals("0",HudMenuBar.rawNumber(-0.00001));
        assertEquals("11.6K",HudMenuBar.number(11600.0));
        assertEquals("281.2K",HudMenuBar.number(281200.0));
        assertEquals("21.86",HudMenuBar.rawNumber(21.862500000000004));
    }
}
