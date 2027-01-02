package dev.hoi.client.screen.dialog;

import dev.hoi.client.audio.AudioPlaylistGainTest;
import dev.hoi.client.screen.decision.DecisionPreferences;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.dialog.DialogView;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

public final class DialogEventSoundTest {
    private DialogEventSoundTest() {}
    public static void run(ClientGameTestContext context) {
        var heard = new ArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> {
            String path = sound.getIdentifier().getPath();
            if (!path.startsWith("ui.event.")) return;
            if (sound.getSource() != SoundSource.MASTER) throw new AssertionError("Event popup sounds use the Master channel");
            heard.add(path);
        };
        Object previous = context.computeOnClient(client -> preferences(fresh()));
        context.runOnClient(client -> { DialogCoordinator.reset(); client.gui.setScreen(null); stop(client); client.getSoundManager().addListener(listener); });
        context.waitFor(client -> channel(client, "hoi:ui.event.popup") == null && channel(client, "hoi:ui.event.news") == null);
        try {
            var event = view(DialogView.Kind.EVENT, "");
            context.runOnClient(client -> {
                DialogCoordinator.receive(DialogPayloads.Show.of(event, true));
                DialogCoordinator.receive(DialogPayloads.Show.of(view(DialogView.Kind.EVENT, ""), true));
                DialogCoordinator.receive(DialogPayloads.Show.of(event.issued(event.token(), 2), false));
                DialogCoordinator.receive(DialogPayloads.Show.of(event.issued(event.token(), 3), true));
                check(heard.equals(List.of("ui.event.popup")), "Two new country events play event_popup once (max_audible = 1, fail) and refreshes stay silent: " + heard);
            });
            context.waitTicks(2);
            gain(context, "hoi:ui.event.popup", .55);
            context.runOnClient(client -> {
                heard.clear();
                DialogCoordinator.receive(DialogPayloads.Show.of(view(DialogView.Kind.EVENT, "leader_event"), true));
                DialogCoordinator.receive(DialogPayloads.Show.of(view(DialogView.Kind.EVENT, ""), true));
                check(heard.isEmpty(), "event_popup keeps max_audible = 1 with the fail behaviour while it is still playing: " + heard);
                stop(client);
            });
            context.waitFor(client -> channel(client, "hoi:ui.event.popup") == null);
            context.runOnClient(client -> {
                DialogCoordinator.receive(DialogPayloads.Show.of(view(DialogView.Kind.EVENT, "leader_event"), true));
                check(heard.equals(List.of("ui.event.popup")), "A leader event window plays event_popup once the previous one ended: " + heard);
                heard.clear();
                DialogCoordinator.receive(DialogPayloads.Show.of(view(DialogView.Kind.GLOBAL_EVENT, ""), true));
                check(heard.equals(List.of("ui.event.news")), "A news event plays world_news_effect: " + heard);
                heard.clear();
                DialogCoordinator.receive(DialogPayloads.Show.of(view(DialogView.Kind.DIPLOMACY, ""), true));
                DialogCoordinator.receive(DialogPayloads.Show.of(view(DialogView.Kind.DIPLOMACY, "focus_complete"), true));
                check(heard.isEmpty(), "Diplomacy and completion popups do not play the event sounds: " + heard);
            });
            context.waitTicks(2);
            gain(context, "hoi:ui.event.news", .35);
            context.runOnClient(client -> { stop(client); DialogCoordinator.reset(); client.gui.setScreen(null); heard.clear(); });
            context.waitFor(client -> channel(client, "hoi:ui.event.popup") == null && channel(client, "hoi:ui.event.news") == null);
            context.runOnClient(client -> {
                var muted = fresh(); popup(muted, "events"); popup(muted, "news"); preferences(muted);
                var suppressed = view(DialogView.Kind.EVENT, ""); var news = view(DialogView.Kind.GLOBAL_EVENT, "");
                DialogCoordinator.receive(DialogPayloads.Show.of(suppressed, true));
                DialogCoordinator.receive(DialogPayloads.Show.of(news, true));
                check(heard.isEmpty(), "Events kept in the event list by the popup settings stay silent: " + heard);
                var stack = DialogCoordinator.eventStack();
                stack.reopen(suppressed.token()); stack.reopen(news.token()); stack.reopen(news.token());
                check(heard.equals(List.of("ui.event.popup", "ui.event.news")), "Opening a listed event plays its window sound once: " + heard);
            });
        } finally {
            context.runOnClient(client -> {
                client.getSoundManager().removeListener(listener);
                DialogCoordinator.reset(); client.gui.setScreen(null); stop(client);
                preferences(previous);
            });
        }
    }
    private static void gain(ClientGameTestContext context, String id, double volume) {
        var sound = context.computeOnClient(client -> channel(client, id));
        double master = context.computeOnClient(client -> client.options.getSoundSourceOptionInstance(SoundSource.MASTER).get());
        AudioPlaylistGainTest.assertGain(context, sound, volume * master);
    }
    private static SoundInstance channel(Minecraft client, String id) {
        var engine = ((dev.hoi.client.mixin.audio.AudioManagerAccess)client.getSoundManager()).hoiSoundEngine();
        return ((dev.hoi.client.mixin.audio.AudioEngineAccess)engine).hoiChannels().keySet().stream()
                .filter(sound -> sound.getIdentifier().toString().equals(id)).findFirst().orElse(null);
    }
    private static void stop(Minecraft client) {
        for (String id : List.of("hoi:ui.event.popup", "hoi:ui.event.news")) client.getSoundManager().stop(net.minecraft.resources.Identifier.parse(id), SoundSource.MASTER);
    }
    private static Object fresh() {
        try {
            var constructor = DecisionPreferences.class.getDeclaredConstructor(java.nio.file.Path.class); constructor.setAccessible(true);
            return constructor.newInstance((Object)null);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static void popup(Object preferences, String type) {
        try {
            var method = DecisionPreferences.class.getDeclaredMethod("popup", String.class, boolean.class); method.setAccessible(true);
            method.invoke(preferences, type, false);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static Object preferences(Object replacement) {
        try {
            var field = DecisionPreferences.class.getDeclaredField("current"); field.setAccessible(true);
            Object old = field.get(null);
            field.set(null, replacement);
            return old;
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static DialogView view(DialogView.Kind kind, String presentation) {
        return new DialogView(UUID.randomUUID().toString(), 1, kind, "새로운 10년", "", "서울특별시 종로구 종로 54에 위치한 보신각에서 제야의 종소리가 울려 퍼졌습니다.", "", "", "", List.of(),
                kind == DialogView.Kind.DIPLOMACY && presentation.isEmpty() ? List.of(new DialogView.Choice("reject", "거부"), new DialogView.Choice("accept", "승인")) : List.of(new DialogView.Choice("ok", "올해는 좀 좋아지겠지.")), presentation);
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
