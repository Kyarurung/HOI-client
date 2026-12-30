package dev.hoi.client.screen.research;

import com.google.gson.Gson;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.protocol.research.ResearchView.Tech;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class ResearchDetails {
    public record ResearchCard(String id, String name, String title, String kind, String texture, boolean representative, boolean carrier, String note, String description,
            List<List<String>> resources, List<String> missions, List<List<String>> stats) {
        public ResearchCard {
            if (name.length() > 256 || kind.length() > 32 || texture.length() > 256 || !texture.matches("[a-z0-9_/.-]*") || texture.contains("..") || missions.size() > 32
                    || resources.size() > 16 || resources.stream().anyMatch(row -> row.size() != 2 || !row.getFirst().matches("[a-z_]{1,32}"))
                    || stats.size() > 64 || stats.stream().anyMatch(row -> row.size() < 2)) throw new IllegalArgumentException("Invalid research card");
            resources = List.copyOf(resources); missions = List.copyOf(missions); stats = List.copyOf(stats);
        }
        boolean equipment() { return kind.equals("장비"); }
    }
    private record Catalog(int version, String resources, Map<String, List<ResearchCard>> technologies) {
        private Catalog {
            if (version != 2 || resources.length() > 512 || technologies.size() > 512 || technologies.values().stream().anyMatch(cards -> cards.size() > 64))
                throw new IllegalArgumentException("Unsupported research details");
        }
    }
    private static Catalog cached;
    private ResearchDetails() {}
    public static void clear() { cached = null; }
    static String resourceTooltip() { return catalog().resources(); }
    public static List<ResearchCard> cards(Tech tech) {
        return tech.source() == null ? List.of() : catalog().technologies().getOrDefault(tech.source().id(), List.of());
    }
    public static List<ResearchCard> cards(Tech tech, String country) {
        String art = UiAssets.technologyPath(country, tech);
        return cards(tech).stream().map(card -> {
            if (!card.equipment()) return card;
            boolean useArt = !art.isEmpty() && (card.texture().isEmpty() || card.representative() || !tech.source().parentTechnology().isEmpty() && art.startsWith("technology/country/"));
            return new ResearchCard(card.id(), tech.source().localizedNames().getOrDefault(card.name(), card.title()), card.title(), card.kind(), useArt ? art : card.texture(),
                    useArt || card.representative(), card.carrier(), card.note(), card.description(), card.resources(), card.missions(), card.stats());
        }).toList();
    }
    private static Catalog catalog() {
        if (cached == null) cached = load();
        return cached;
    }
    private static Catalog load() {
        var asset = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "ui/research_details.json"));
        if (asset.isPresent()) try (var input = asset.get().open()) {
            byte[] bytes = input.readNBytes(4_000_001);
            if (bytes.length > 4_000_000) throw new IllegalArgumentException("Research details file limit");
            return new Gson().fromJson(new String(bytes, java.nio.charset.StandardCharsets.UTF_8), Catalog.class);
        } catch (java.io.IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger(ResearchDetails.class).warn("연구 상세 자료를 불러오지 못했습니다", error);
        }
        return new Catalog(2, "", Map.of());
    }
}
