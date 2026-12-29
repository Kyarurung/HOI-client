package dev.hoi.client.map.commander;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class CommanderAcePortraits {
    private static JsonObject data;
    private CommanderAcePortraits() {}
    public static void clear() { data = null; }
    public static String picture(String country, String pilot) {
        if (data == null) {
            data = new JsonObject();
            var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.parse("hoi:ui/ace_portraits.json"));
            if (resource.isPresent()) try (var input = resource.get().openAsReader()) {
                data = JsonParser.parseReader(input).getAsJsonObject();
            } catch (IOException | IllegalStateException ignored) { }
        }
        if (!data.has("portraits")) return "commander/commands/ace_none/frame_0";
        var culture = data.getAsJsonObject("countries").get(country);
        var pictures = data.getAsJsonObject("portraits").getAsJsonArray(culture == null ? "" : culture.getAsString());
        return pictures.get(Math.floorMod(pilot.hashCode(), pictures.size())).getAsString();
    }
}
