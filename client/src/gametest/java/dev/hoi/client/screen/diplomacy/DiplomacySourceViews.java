package dev.hoi.client.screen.diplomacy;

import com.google.gson.Gson;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.country.CountryView;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.menu.MenuPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class DiplomacySourceViews {
    private static final List<String> INPUTS = List.of("HOI_DIPLOMACY_ACTION_PREVIEW", "HOI_LEASE_REQUEST_FIELDS", "HOI_AGENCY_OPERATION_PREVIEW", "HOI_COMMANDER_PREVIEW", "HOI_VOLUNTEER_PREVIEW");
    private DiplomacySourceViews() {}
    private static String read(String name) {
        var file = INPUTS.stream().map(System::getenv).filter(Objects::nonNull).map(folder -> Path.of(folder, name + ".json")).filter(Files::isRegularFile).findFirst()
                .orElseThrow(() -> new AssertionError("No " + name + ".json from the server in the folders of " + INPUTS));
        try { return Files.readString(file); }
        catch (IOException e) { throw new AssertionError(e); }
    }
    public static CountryView load(String name) { return new CountryPayloads.Response(UUID.randomUUID().toString(), read(name)).view(); }
    public static DialogView window(String name) { return new DialogPayloads.Show(read(name), true).view().issued(UUID.randomUUID().toString(), 1); }
    public static int width(net.minecraft.client.gui.screens.Screen screen) { return ((DiplomacyCountryScreen)screen).panelWidth(); }
    public static CountryHud hud() {
        try (var stream = Objects.requireNonNull(DiplomacySourceViews.class.getResourceAsStream("/hud-source-fixture.json"))) {
            return new Gson().fromJson(new String(stream.readAllBytes(), StandardCharsets.UTF_8), CountryHud.class);
        } catch (IOException e) { throw new AssertionError(e); }
    }
    public static MenuView menu(String name) {
        String text = read(name);
        return (text.startsWith("{\"json\":") ? new Gson().fromJson(text, MenuPayloads.OpenScreen.class) : new MenuPayloads.OpenScreen(text)).view();
    }
    static CountryView with(CountryView base, CountryView.Actions actions, List<CountryView.Relation> relations) {
        return new CountryView(base.viewer(), base.hud(), base.target(), base.name(), base.shared(), base.countries(), base.diplomacy(), base.focuses(), base.reports(),
                actions, relations, base.opinion(), base.art(), base.player(), base.list());
    }
    static CountryView actions(String name, String session, long revision, List<CountryView.Action> actions) {
        var base = load(name);
        return with(base, new CountryView.Actions(session, revision, "", actions), base.relations());
    }
}
