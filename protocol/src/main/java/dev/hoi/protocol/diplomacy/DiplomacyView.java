package dev.hoi.protocol.diplomacy;

import dev.hoi.protocol.country.CountryView;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record DiplomacyView(String session, long revision, String viewer, String target, String title,
        String subtitle, String currentStatus, String acceptanceText, String acceptanceDetail, boolean submitEnabled,
        String submitReason, List<EquipmentChoice> equipment, List<LeaseLine> lines, List<ActiveLease> active, List<String> cancel,
        String cancelState) {
    public enum Category { INFANTRY, ARMOR, AIR, NAVAL }
    public enum Mode { ONCE, MONTHLY, PERCENT, REQUEST }
    public DiplomacyView(String session, long revision, String viewer, String target, String title,
            String subtitle, String currentStatus, String acceptanceText, String acceptanceDetail, boolean submitEnabled,
            String submitReason, List<EquipmentChoice> equipment, List<LeaseLine> lines) {
        this(session, revision, viewer, target, title, subtitle, currentStatus, acceptanceText, acceptanceDetail, submitEnabled,
                submitReason, equipment, lines, List.of(), List.of(), "");
    }
    public DiplomacyView {
        UUID.fromString(session);
        if (revision < 0) throw new IllegalArgumentException("Invalid diplomacy revision");
        CountryView.tag(viewer);
        CountryView.tag(target);
        CountryView.text(title, 128);
        CountryView.text(subtitle, 1000);
        CountryView.text(currentStatus, 1000);
        CountryView.text(acceptanceText, 1000);
        CountryView.text(acceptanceDetail, 4000);
        CountryView.text(submitReason, 4000);
        equipment = CountryView.bounded(equipment, 256);
        lines = leaseLines(lines);
        if (equipment.stream().map(EquipmentChoice::key).distinct().count() != equipment.size())
            throw new IllegalArgumentException("Duplicate diplomacy equipment choice");
        active = active == null ? List.of() : CountryView.bounded(active, 256);
        if (active.stream().map(ActiveLease::id).distinct().count() != active.size())
            throw new IllegalArgumentException("Duplicate active lease");
        cancel = cancelIds(cancel);
        if (!active.stream().map(ActiveLease::id).toList().containsAll(cancel))
            throw new IllegalArgumentException("Unknown lease cancellation");
        cancelState = cancelState == null ? "" : cancelState;
        CountryView.text(cancelState, 128);
    }
    public record ActiveLease(String id, String name, String icon, Category category, Mode mode, long amount,
            String unitLabel, String state, String producer, Boolean carrier) {
        public ActiveLease {
            CountryView.text(id, 64);
            if (id.isEmpty()) throw new IllegalArgumentException("Missing active lease");
            CountryView.text(name, 128);
            CountryView.text(icon, 160);
            if (!icon.isEmpty() && !icon.matches("[a-z0-9_/]+")) throw new IllegalArgumentException("Invalid equipment icon");
            Objects.requireNonNull(category);
            if (mode != Mode.MONTHLY && mode != Mode.ONCE || amount <= 0) throw new IllegalArgumentException("Invalid active lease");
            CountryView.text(unitLabel, 128);
            CountryView.text(state, 128);
            producer = producer == null ? "" : producer;
            if (!producer.isEmpty() && !producer.matches("[A-Z][A-Z0-9]{2}")) throw new IllegalArgumentException("Invalid equipment producer");
        }
    }
    static List<String> cancelIds(List<String> ids) {
        var result = ids == null ? List.<String>of() : CountryView.bounded(ids, 32);
        for (var id : result) {
            CountryView.text(id, 64);
            if (id.isEmpty()) throw new IllegalArgumentException("Missing lease cancellation");
        }
        if (result.stream().distinct().count() != result.size()) throw new IllegalArgumentException("Duplicate lease cancellation");
        return result;
    }
    public record EquipmentChoice(String key, String name, String icon, Category category, String stockText,
            String productionText, String detail, boolean available, String reason, List<ModeChoice> modes,
            String typeName, String producer, Boolean carrier) {
        public EquipmentChoice(String key, String name, String icon, Category category, String stockText,
                String productionText, String detail, boolean available, String reason, List<ModeChoice> modes) {
            this(key, name, icon, category, stockText, productionText, detail, available, reason, modes, "", "", null);
        }
        public EquipmentChoice {
            typeName = typeName == null ? "" : typeName;
            CountryView.text(typeName, 128);
            producer = producer == null ? "" : producer;
            if (!producer.isEmpty() && !producer.matches("[A-Z][A-Z0-9]{2}")) throw new IllegalArgumentException("Invalid equipment producer");
            CountryView.text(key, 64);
            CountryView.text(name, 128);
            CountryView.text(icon, 160);
            if (!icon.isEmpty() && !icon.matches("[a-z0-9_/]+")) throw new IllegalArgumentException("Invalid equipment icon");
            Objects.requireNonNull(category);
            CountryView.text(stockText, 128);
            CountryView.text(productionText, 128);
            CountryView.text(detail, 4000);
            CountryView.text(reason, 1000);
            modes = CountryView.bounded(modes, 3);
            if (modes.stream().map(ModeChoice::mode).distinct().count() != modes.size())
                throw new IllegalArgumentException("Duplicate lease mode");
        }
    }
    public record ModeChoice(Mode mode, String label, boolean supported, String reason, long defaultAmount, String unitLabel) {
        public ModeChoice {
            Objects.requireNonNull(mode);
            CountryView.text(label, 128);
            CountryView.text(reason, 1000);
            CountryView.text(unitLabel, 128);
            if (defaultAmount < 0 || mode == Mode.PERCENT && defaultAmount > 100 || mode == Mode.REQUEST && defaultAmount != 0)
                throw new IllegalArgumentException("Invalid lease default amount");
        }
    }
    public record LeaseLine(String key, Mode mode, long amount) {
        public LeaseLine {
            CountryView.text(key, 64);
            Objects.requireNonNull(mode);
            if (mode == Mode.REQUEST ? amount != 0 : amount <= 0 || mode == Mode.PERCENT && amount > 100)
                throw new IllegalArgumentException("Invalid lease quantity");
        }
    }
    static List<LeaseLine> leaseLines(List<LeaseLine> lines) {
        var result = CountryView.bounded(lines, 32);
        if (result.stream().map(LeaseLine::key).distinct().count() != result.size())
            throw new IllegalArgumentException("Duplicate lease equipment");
        return result;
    }
}
