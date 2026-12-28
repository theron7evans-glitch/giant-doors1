package fr.giantdoors.client;

import fr.giantdoors.net.Net;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public class DoorScreen extends Screen {
    private static final String[] MODES = { "SWING", "VERTICAL", "SLIDING" };
    private final NbtCompound door;
    private String nameText, distanceText, openText, closeText;
    private int mode;
    private boolean reversed;

    public DoorScreen(NbtCompound door) {
        super(Text.literal("Giant Doors"));
        this.door = door;
        nameText = door.getString("name");
        distanceText = String.valueOf(door.getInt("distance"));
        openText = String.valueOf(door.getInt("openTicks") / 20.0);
        closeText = String.valueOf(door.getInt("closeTicks") / 20.0);
        reversed = door.getBoolean("reversed");
        for (int i = 0; i < 3; i++) if (MODES[i].equals(door.getString("mode"))) mode = i;
    }

    private void field(int y, String value, Consumer<String> save) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, width / 2, y, 150, 18, Text.empty());
        f.setMaxLength(32);
        f.setText(value);
        f.setChangedListener(save);
        addDrawableChild(f);
    }

    private void button(int x, int y, int w, Text label, Runnable run) {
        addDrawableChild(ButtonWidget.builder(label, b -> run.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        int left = width / 2 - 150;
        field(40, nameText, s -> nameText = s);
        button(left, 62, 300, Text.translatable("giantdoors.mode." + mode), () -> { mode = (mode + 1) % 3; clearAndInit(); });
        button(left, 84, 300, Text.translatable("giantdoors.direction." + mode + "." + reversed),
                () -> { reversed = !reversed; clearAndInit(); });
        field(108, distanceText, s -> distanceText = s);
        field(130, openText, s -> openText = s);
        field(152, closeText, s -> closeText = s);
        button(left, 176, 148, Text.translatable("giantdoors.button.link"), () -> send("link"));
        button(left + 152, 176, 148, Text.translatable("giantdoors.button.unlink"), () -> send("unlink"));
        button(left, 198, 98, Text.translatable("giantdoors.button.save"), () -> send("save"));
        button(left + 101, 198, 98, Text.translatable("giantdoors.button.test"), () -> send("test"));
        button(left + 202, 198, 98, Text.translatable("giantdoors.button.delete"), () -> send("delete"));
    }

    private static int ticks(String seconds) {
        try { return (int) Math.round(Double.parseDouble(seconds.replace(',', '.')) * 20); }
        catch (NumberFormatException e) { return 60; }
    }

    private void send(String action) {
        NbtCompound n = new NbtCompound();
        n.putUuid("id", door.getUuid("id"));
        n.putString("action", action);
        n.putString("name", nameText);
        n.putInt("mode", mode);
        n.putBoolean("reversed", reversed);
        int d = door.getInt("distance");
        try { d = Integer.parseInt(distanceText.trim()); } catch (NumberFormatException ignored) {}
        n.putInt("distance", d);
        n.putInt("openTicks", ticks(openText));
        n.putInt("closeTicks", ticks(closeText));
        ClientPlayNetworking.send(new Net.Action(n));
        close();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        BlockPos a = BlockPos.fromLong(door.getLong("min")), b = BlockPos.fromLong(door.getLong("max"));
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("giantdoors.info",
                b.getX() - a.getX() + 1, b.getY() - a.getY() + 1, b.getZ() - a.getZ() + 1,
                door.getInt("count")), width / 2, 12, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("giantdoors.status",
                Text.translatable("giantdoors.phase." + door.getString("phase")),
                Text.translatable(door.contains("controller") ? "giantdoors.linked" : "giantdoors.unlinked")),
                width / 2, 25, 0xAAAAAA);
        String[] labels = { "name", "distance", "open_time", "close_time" };
        int[] ys = { 45, 113, 135, 157 };
        for (int i = 0; i < 4; i++) {
            context.drawTextWithShadow(textRenderer, Text.translatable("giantdoors.label." + labels[i]),
                    width / 2 - 150, ys[i], 0xFFFFFF);
        }
    }

    @Override
    public boolean shouldPause() { return false; }
}
