package dev.hoi.protocol.country;

import dev.hoi.protocol.hud.HudDetail;

public record CountryHud(Double armyExperience, Double navyExperience, Double airExperience,
                         Double gdpBillions, Double debtBillions, Double worldTension,
                         boolean nuclearResearched, Long nuclearStockpile, NationalIndicators national,
                         java.util.Map<String, HudDetail> details, Integer availableDecisions, DecisionAlerts decisionAlerts, Integer unlockedEquipment,
                         Alerts alerts) {
    public static final CountryHud UNKNOWN = new CountryHud(null, null, null, null, null, null, false, null);
    public record Alerts(java.util.List<Alert> active, java.util.Map<String, String> texts, int decisionLimit, java.util.List<Region> regions) {
        public static final int COUNT = 82, TEXT = 4000, CHARACTERS = 24_000, REGIONS = 64;
        public record Alert(int index, String title, String text, int category, java.util.List<String> targets) {
            public static final int HIGH = 2, TARGETS = 64;
            public Alert {
                targets = targets == null ? java.util.List.of() : targets;
                if (index < 0 || index >= COUNT || title == null || title.length() > TEXT || text == null || text.length() > TEXT || category < 0 || category > HIGH
                        || targets.size() > TARGETS || targets.stream().anyMatch(target -> target == null || target.isEmpty() || target.length() > 128))
                    throw new IllegalArgumentException("Invalid alert");
                targets = java.util.List.copyOf(targets);
            }
            public Alert(int index, String title, String text, int category) {
                this(index, title, text, category, java.util.List.of());
            }
        }
        public record Region(String id, String name, boolean deep, int access, boolean pinned, java.util.List<Alert> alerts) {
            public Region {
                alerts = alerts == null ? java.util.List.of() : java.util.List.copyOf(alerts);
                if (id == null || id.isEmpty() || id.length() > 128 || name == null || name.length() > 200 || access < -1 || access > 2
                        || alerts.stream().map(Alert::index).distinct().count() != alerts.size())
                    throw new IllegalArgumentException("Invalid alert region");
            }
        }
        public Alerts(java.util.List<Alert> active, java.util.Map<String, String> texts, int decisionLimit) {
            this(active, texts, decisionLimit, java.util.List.of());
        }
        public Alerts {
            active = active == null ? java.util.List.of() : java.util.List.copyOf(active);
            texts = texts == null ? java.util.Map.of() : java.util.Map.copyOf(texts);
            regions = regions == null ? java.util.List.of() : java.util.List.copyOf(regions);
            var indices = new java.util.HashSet<Integer>();
            int characters = 0;
            for (var alert : active) {
                if (!indices.add(alert.index())) throw new IllegalArgumentException("Duplicate alert");
                characters += alert.title().length() + alert.text().length();
            }
            for (var text : texts.values()) characters += text.length();
            var ids = new java.util.HashSet<String>();
            for (var region : regions) {
                if (!ids.add(region.id())) throw new IllegalArgumentException("Duplicate alert region");
                characters += region.name().length();
                for (var alert : region.alerts()) characters += alert.title().length() + alert.text().length();
            }
            if (texts.size() > 8 || regions.size() > REGIONS || characters > CHARACTERS || decisionLimit < 0 || decisionLimit > 128)
                throw new IllegalArgumentException("Alerts exceed budget");
        }
    }
    public record DecisionAlerts(java.util.List<Item> available, java.util.List<Item> timeouts, java.util.Map<String, String> texts) {
        public record Item(String id, String name, int days, boolean glow) {
            public Item {
                if (id == null || id.isBlank() || id.length() > 256 || name == null || name.length() > 200 || days < 0) throw new IllegalArgumentException("Invalid decision alert");
            }
            public Item(String id, String name, int days) {
                this(id, name, days, false);
            }
        }
        public DecisionAlerts {
            available = available == null ? java.util.List.of() : java.util.List.copyOf(available);
            timeouts = timeouts == null ? java.util.List.of() : java.util.List.copyOf(timeouts);
            texts = texts == null ? java.util.Map.of() : java.util.Map.copyOf(texts);
            int characters = 0;
            for (var item : available) characters += item.id().length() + item.name().length();
            for (var item : timeouts) characters += item.id().length() + item.name().length();
            for (var text : texts.values()) characters += text.length();
            if (available.size() > 128 || timeouts.size() > 64 || texts.size() > 8 || characters > 12000)
                throw new IllegalArgumentException("Decision alerts exceed budget");
        }
    }
    public CountryHud(Double armyExperience, Double navyExperience, Double airExperience,
                      Double gdpBillions, Double debtBillions, Double worldTension,
                      boolean nuclearResearched, Long nuclearStockpile, NationalIndicators national,
                      java.util.Map<String, HudDetail> details, Integer availableDecisions, DecisionAlerts decisionAlerts, Integer unlockedEquipment) {
        this(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, national, details, availableDecisions, decisionAlerts, unlockedEquipment, null);
    }
    public CountryHud(Double armyExperience, Double navyExperience, Double airExperience,
                      Double gdpBillions, Double debtBillions, Double worldTension,
                      boolean nuclearResearched, Long nuclearStockpile, NationalIndicators national,
                      java.util.Map<String, HudDetail> details, Integer availableDecisions) {
        this(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, national, details, availableDecisions, null, null);
    }
    public CountryHud(Double armyExperience, Double navyExperience, Double airExperience,
                      Double gdpBillions, Double debtBillions, Double worldTension,
                      boolean nuclearResearched, Long nuclearStockpile, NationalIndicators national,
                      java.util.Map<String, HudDetail> details) {
        this(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, national, details, null);
    }
    public CountryHud(Double armyExperience, Double navyExperience, Double airExperience,
                      Double gdpBillions, Double debtBillions, Double worldTension,
                      boolean nuclearResearched, Long nuclearStockpile, NationalIndicators national) {
        this(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, national, java.util.Map.of());
    }
    public CountryHud(Double armyExperience, Double navyExperience, Double airExperience,
                      Double gdpBillions, Double debtBillions, Double worldTension,
                      boolean nuclearResearched, Long nuclearStockpile) {
        this(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, NationalIndicators.UNKNOWN);
    }
    public CountryHud {
        for (Double value : new Double[]{armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension})
            if (value != null && (!Double.isFinite(value) || value < 0)) throw new IllegalArgumentException("Invalid HUD value");
        if (worldTension != null && worldTension > 1 || nuclearStockpile != null && nuclearStockpile < 0)
            throw new IllegalArgumentException("Invalid HUD range");
        if (national == null) national = NationalIndicators.UNKNOWN;
        details = details == null ? java.util.Map.of() : java.util.Map.copyOf(details);
        if (details.size() > 17) throw new IllegalArgumentException("Too many HUD details");
        int characters = 0;
        for (var entry : details.entrySet()) {
            if (!entry.getKey().matches("[a-z_]{1,32}")) throw new IllegalArgumentException("Invalid HUD detail key");
            for (var row : entry.getValue().rows()) characters += row.label().length() + row.value().length();
            if (entry.getValue().sourceText() != null) characters += entry.getValue().sourceText().length();
        }
        if (characters > 24000) throw new IllegalArgumentException("HUD details exceed budget");
        if (availableDecisions != null && availableDecisions < 0 || unlockedEquipment != null && unlockedEquipment < 0) throw new IllegalArgumentException("Invalid decision count");
    }
    public CountryHud withDecisionAlerts(int count, DecisionAlerts alerts) {
        return new CountryHud(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, national, details, count, alerts, unlockedEquipment, this.alerts);
    }
    public CountryHud withUnlockedEquipment(Integer count) {
        return new CountryHud(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, national, details, availableDecisions, decisionAlerts, count, alerts);
    }
    public CountryHud withAvailableDecisions(Integer count) {
        return new CountryHud(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, national, details, count, decisionAlerts, unlockedEquipment, alerts);
    }
    public CountryHud withAlerts(Alerts alerts) {
        return new CountryHud(armyExperience, navyExperience, airExperience, gdpBillions, debtBillions, worldTension,
                nuclearResearched, nuclearStockpile, national, details, availableDecisions, decisionAlerts, unlockedEquipment, alerts);
    }
    public record NationalIndicators(Double politicalPower, Double stability, Double warSupport,
                                     Long factories, Double energyRatio, Double fuel, Double supplies,
                                     Double supplyEfficiency, Long convoys, Double transportEfficiency,
                                     Double commandPower, Double rulingPartySupport, Long manpower, Double fuelRatio,
                                     Double fuelDailyChange, Double fuelDays) {
        public NationalIndicators(Double politicalPower, Double stability, Double warSupport, Long factories, Double energyRatio,
                Double fuel, Double supplies, Double supplyEfficiency, Long convoys, Double transportEfficiency,
                Double commandPower, Double rulingPartySupport, Long manpower, Double fuelRatio) {
            this(politicalPower,stability,warSupport,factories,energyRatio,fuel,supplies,supplyEfficiency,convoys,transportEfficiency,
                    commandPower,rulingPartySupport,manpower,fuelRatio,null,null);
        }
        public NationalIndicators(Double politicalPower, Double stability, Double warSupport, Long factories, Double energyRatio,
                Double fuel, Double supplies, Double supplyEfficiency, Long convoys, Double transportEfficiency,
                Double commandPower, Double rulingPartySupport, Long manpower) {
            this(politicalPower, stability, warSupport, factories, energyRatio, fuel, supplies, supplyEfficiency, convoys,
                    transportEfficiency, commandPower, rulingPartySupport, manpower, null);
        }
        public static final NationalIndicators UNKNOWN = new NationalIndicators(
                null, null, null, null, null, null, null, null, null, null, null, null, null);
        public static final int FUEL_STOCKPILE_DURATION_MAX = 365 * 5;
        public Long fuelDuration() {
            if (fuelDailyChange == null) return null;
            if (Math.abs(fuelDailyChange) < 1e-9) return (long) Integer.MAX_VALUE;
            if (fuelDays == null) return null;
            return fuelDailyChange > 0 ? (long) Math.floor(fuelDays) : -(long) Math.ceil(fuelDays - .5);
        }
        public NationalIndicators {
            if(fuelDailyChange!=null&&!Double.isFinite(fuelDailyChange)||fuelDays!=null&&(!Double.isFinite(fuelDays)||fuelDays<0))
                throw new IllegalArgumentException("Invalid fuel trend");
            if (politicalPower != null && !Double.isFinite(politicalPower))
                throw new IllegalArgumentException("Invalid political power");
            for (Double value : new Double[]{fuel, supplies, commandPower})
                if (value != null && (!Double.isFinite(value) || value < 0))
                    throw new IllegalArgumentException("Invalid national amount");
            for (Double value : new Double[]{stability, warSupport})
                if (value != null && (!Double.isFinite(value) || value < -1 || value > 1))
                    throw new IllegalArgumentException("Invalid national support ratio");
            for (Double value : new Double[]{energyRatio, supplyEfficiency, transportEfficiency, rulingPartySupport, fuelRatio})
                if (value != null && (!Double.isFinite(value) || value < 0 || value > 1))
                    throw new IllegalArgumentException("Invalid national ratio");
            if (factories != null && factories < 0 || convoys != null && convoys < 0 || manpower != null && manpower < 0)
                throw new IllegalArgumentException("Invalid national count");
        }
    }
}
