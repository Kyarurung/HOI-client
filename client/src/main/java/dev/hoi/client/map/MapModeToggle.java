package dev.hoi.client.map;

import dev.hoi.client.ClientSettingsFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.slf4j.LoggerFactory;

public enum MapModeToggle {
    PLAYERS_ONLY("player_counters","부대 수치","§Y부대 수치§! 표시 전환:\n§Y모두§! 또는 §Y플레이어§!",557,198,false,false),
    COUNTRY_COLORS("counter_colors","부대 색상","§Y부대 색상§! 전환:\n§Y국가§! 또는 §Y충성§!",582,197,true,false),
    ALLIED_PLANS("allied_plans","동맹국의 전투 계획","§Y동맹국§!의 §Y전투 계획§! 표시를 전환",607,198,true,false),
    NIGHT("day_night","낮/밤","§Y낮/밤§!의 변화 전환",557,220,true,false),
    NO_FOG("fog","전장의 안개","§Y전장의 안개§! 전환",582,220,false,false),
    RADAR_RANGES("radar","레이더","§Y레이더§! 범위 안내 전환",607,220,false,false);
    private static Path file;
    final String asset,label,tooltip;
    final int x,y;
    private final boolean saved;
    private boolean on;
    MapModeToggle(String asset,String label,String tooltip,int x,int y,boolean saved,boolean on){this.asset=asset;this.label=label;this.tooltip=tooltip;this.x=x;this.y=y;this.saved=saved;this.on=on;}
    public boolean on(){return on;}
    public void flip(){
        on=!on;
        if(!saved||file==null)return;
        var settings=new Properties();
        for(var toggle:values())if(toggle.saved)settings.setProperty(toggle.asset,Boolean.toString(toggle.on));
        try{ClientSettingsFile.save(file,settings);}
        catch(IOException error){LoggerFactory.getLogger(MapModeToggle.class).warn("Unable to save map toggles",error);}
    }
    static void load(Path from){
        file=from;
        if(!Files.exists(from))return;
        var settings=new Properties();
        try(var reader=Files.newBufferedReader(from,StandardCharsets.UTF_8)){settings.load(reader);}
        catch(IOException|IllegalArgumentException error){file=null;LoggerFactory.getLogger(MapModeToggle.class).warn("Unable to load map toggles",error);return;}
        for(var toggle:values())if(toggle.saved)toggle.on=Boolean.parseBoolean(settings.getProperty(toggle.asset,Boolean.toString(toggle.on)));
    }
}
