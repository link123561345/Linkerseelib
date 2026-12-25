package dev.linkersee.blackhole.test;

import dev.linkersee.blackhole.lab.BulkheadBlock;
import dev.linkersee.blackhole.lab.Contamination;
import dev.linkersee.blackhole.lab.LabGear;
import dev.linkersee.blackhole.lab.LabLayout;
import dev.linkersee.blackhole.lab.Sanitar;
import dev.linkersee.blackhole.lab.TerminalBlockEntity;
import dev.linkersee.lib.Keypad;
import dev.linkersee.lib.dungeon.Canvas;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Keys, doors, notes, radiation, the head scientist and the alarm. */
public class StoryTest implements FabricClientGameTest {
    private static final BlockPos FLOOR = new BlockPos(0, -40, 0);
    private static final LabLayout LAYOUT = new LabLayout(FLOOR.asLong());

    @Override
    public void runTest(ClientGameTestContext context) {
        plans();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance 600 4 true");
            server.runCommand("gamerule spawn_monsters false");
            server.runCommand("tp @a 0.5 -39 4.5");
            context.waitTicks(20);
            server.runCommand("blackhole lab 0 -40 0");
            context.waitTicks(40);
            clearStaff(server);
            doors(context, server);
            reading(context, server);
            radiation(context, server);
            boss(context, server);
        }
    }

    /** Whatever the seed, every key can be fetched before the door it opens. */
    private static void plans() {
        for (long seed = 0; seed < 600; seed++) {
            var layout = new LabLayout(seed * 7919);
            var upper = layout.reach(layout.rooms(LabLayout.Type.ENTRANCE));
            var lower = layout.reach(layout.rooms(LabLayout.Type.STAIRS).stream().filter(r -> r.y() != 0).toList());
            var taken = new java.util.HashSet<String>();
            int keys = 0;
            for (var placed : layout.props()) {
                if (!upper.contains(placed.room()) && !lower.contains(placed.room())) {
                    throw new AssertionError("seed " + seed + ": " + placed.prop() + " is behind a locked door");
                }
                if (placed.prop() == LabLayout.Prop.BLUE_CARD && !upper.contains(placed.room())) {
                    throw new AssertionError("seed " + seed + ": the blue card is downstairs");
                }
                if (!taken.add(placed.room().x() + " " + placed.room().y() + " " + placed.room().z() + " " + placed.spot())) {
                    throw new AssertionError("seed " + seed + ": two things on one spot");
                }
                if (placed.prop() == LabLayout.Prop.BLUE_CARD || placed.prop() == LabLayout.Prop.YELLOW_CARD) keys++;
            }
            if (keys != 2) throw new AssertionError("seed " + seed + ": keys " + keys);
        }
    }

    private static BlockPos prop(LabLayout.Prop kind, int number) {
        for (var placed : LAYOUT.props()) {
            if (placed.prop() == kind && placed.number() == number) {
                var room = placed.room();
                return Canvas.at(room.centre(FLOOR), room.turns(), placed.spot() == 0 ? 2 : -2, 1, 2);
            }
        }
        throw new AssertionError("nothing placed: " + kind + " " + number);
    }

    /** The middle of a doorway of a sealed room, and the way out of the room from it. */
    private static BlockPos door(LabLayout.Room room) {
        int[][] ways = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int side = 0; side < 4; side++) {
            if (room.doorways()[side]) {
                return room.centre(FLOOR).offset(ways[side][0] * (room.half() + 1), 2, ways[side][1] * (room.half() + 1));
            }
        }
        throw new AssertionError("a room without a doorway");
    }

    /** Stands the player just outside a doorway, looking at it. */
    private static void face(ClientGameTestContext context, TestServerContext server, LabLayout.Room room, BlockPos door) {
        Vec3 out = Vec3.atBottomCenterOf(door).subtract(Vec3.atBottomCenterOf(room.centre(FLOOR)));
        Direction way = Math.abs(out.x) > Math.abs(out.z) ? (out.x > 0 ? Direction.EAST : Direction.WEST)
                : (out.z > 0 ? Direction.SOUTH : Direction.NORTH);
        BlockPos at = door.relative(way, 3);
        float yaw = way.getOpposite().toYRot();
        server.runCommand("tp @a " + (at.getX() + 0.5) + " " + (door.getY() - 1) + " " + (at.getZ() + 0.5) + " " + yaw + " 0");
        context.waitTicks(20);
    }

    private static void use(TestServerContext server, BlockPos pos) {
        server.runOnServer(s -> s.overworld().getBlockState(pos).useWithoutItem(s.overworld(),
                s.getPlayerList().getPlayers().get(0), new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    private static boolean sealed(TestServerContext server, BlockPos pos) {
        return server.computeOnServer(s -> s.overworld().getBlockState(pos).is(LabGear.BULKHEAD));
    }

    private static void doors(ClientGameTestContext context, TestServerContext server) {
        // The stairwell and the blue card.
        var well = LAYOUT.rooms(LabLayout.Type.STAIRS).stream().filter(r -> r.y() == 0).findFirst().orElseThrow();
        BlockPos door = door(well);
        face(context, server, well, door);
        use(server, door);
        context.waitTicks(5);
        context.takeScreenshot("20_locked_blue");
        if (!sealed(server, door)) throw new AssertionError("opened without a card");
        BlockPos chest = prop(LabLayout.Prop.BLUE_CARD, 0);
        server.runOnServer(s -> {
            if (!(s.overworld().getBlockEntity(chest) instanceof RandomizableContainerBlockEntity box)
                    || !box.getItem(13).is(LabGear.BLUE_CARD)) {
                throw new AssertionError("no blue card in its chest");
            }
        });
        server.runCommand("give @a blackhole:keycard_blue");
        context.waitTicks(5);
        use(server, door);
        context.waitTicks(10);
        if (sealed(server, door) || sealed(server, door.below()) || sealed(server, door.above())) {
            throw new AssertionError("the card did not open the whole doorway");
        }
        context.takeScreenshot("21_opened");

        // A data hall with a code.
        var halls = LAYOUT.rooms(LabLayout.Type.DATACENTRE);
        var hall = halls.get(1);
        BlockPos coded = door(hall);
        face(context, server, hall, coded);
        context.takeScreenshot("22_code_door");
        use(server, coded);
        context.waitTicks(10);
        context.takeScreenshot("23_keypad");
        type(context, "0000");
        context.waitTicks(10);
        if (!sealed(server, coded)) throw new AssertionError("a wrong code opened the door");
        use(server, coded);
        context.waitTicks(10);
        type(context, String.valueOf(LAYOUT.code(hall)));
        context.waitTicks(10);
        if (sealed(server, coded)) throw new AssertionError("the right code did not open the door");
    }

    private static void type(ClientGameTestContext context, String code) {
        context.runOnClient(client -> {
            if (!(client.gui.screen() instanceof Keypad pad)) throw new AssertionError("no code pad");
            for (char digit : code.toCharArray()) pad.press(String.valueOf(digit));
        });
    }

    private static void reading(ClientGameTestContext context, TestServerContext server) {
        BlockPos note = prop(LabLayout.Prop.NOTE, 4);
        server.runCommand("tp @a " + (note.getX() + 0.5) + " " + note.getY() + " " + (note.getZ() + 0.5) + " 0 75");
        context.waitTicks(30);
        context.takeScreenshot("24_note_lying");
        use(server, note);
        context.waitTicks(10);
        context.takeScreenshot("25_note_read");
        context.runOnClient(client -> client.gui.setScreen(null));
        BlockPos tape = prop(LabLayout.Prop.TAPE, 0);
        server.runCommand("tp @a " + (tape.getX() + 0.5) + " " + tape.getY() + " " + (tape.getZ() + 0.5) + " 0 75");
        context.waitTicks(20);
        use(server, tape);
        context.waitTicks(200);
        context.takeScreenshot("26_tape");
    }

    private static void radiation(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0.5 -39 9.5 0 5");
        server.runOnServer(s -> Contamination.set(s.getPlayerList().getPlayers().get(0), 85));
        context.waitTicks(80);
        context.takeScreenshot("27_irradiated");
        server.runCommand("item replace entity @a weapon.mainhand with blackhole:deactivator");
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
        context.waitTicks(10);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(2);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(20);
        server.runOnServer(s -> {
            float left = Contamination.get(s.getPlayerList().getPlayers().get(0));
            if (left > 1) throw new AssertionError("the deactivator left " + left);
        });
        // The pads of the entrance chamber.
        var entrance = LAYOUT.rooms(LabLayout.Type.ENTRANCE).get(0);
        BlockPos pad = Canvas.at(entrance.centre(FLOOR), entrance.turns(), 3, 0, -entrance.half() + 1);
        server.runOnServer(s -> {
            if (!s.overworld().getBlockState(pad).is(LabGear.DECON)) throw new AssertionError("no decontamination pad");
            Contamination.set(s.getPlayerList().getPlayers().get(0), 60);
        });
        server.runCommand("tp @a " + (pad.getX() + 0.5) + " " + (pad.getY() + 1) + " " + (pad.getZ() + 0.5) + " 0 20");
        context.waitTicks(40);
        context.takeScreenshot("28_decontamination");
        context.waitTicks(60);
        server.runOnServer(s -> {
            float left = Contamination.get(s.getPlayerList().getPlayers().get(0));
            if (left > 1) throw new AssertionError("the pad left " + left);
        });

        // Suit and goggles, worn.
        server.runCommand("item replace entity @a armor.chest with blackhole:hazmat_suit");
        server.runCommand("item replace entity @a armor.head with blackhole:goggles");
        server.runCommand("tp @a 0.5 -39 8.5 0 5");
        context.waitTicks(20);
        context.takeScreenshot("29_goggles_sight");
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot("30_suit_and_goggles");
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        server.runOnServer(s -> {
            if (!s.getPlayerList().getPlayers().get(0).hasEffect(MobEffects.NIGHT_VISION)) {
                throw new AssertionError("the goggles give no sight");
            }
        });
        server.runCommand("item replace entity @a armor.head with minecraft:air");
        context.waitTicks(10);
        server.runCommand("item replace entity @a weapon.mainhand with blackhole:goggles");
        context.waitTicks(10);
        server.runOnServer(s -> {
            if (s.getPlayerList().getPlayers().get(0).hasEffect(MobEffects.NIGHT_VISION)) {
                throw new AssertionError("sight stays without the goggles");
            }
        });
        server.runCommand("clear @a");
    }

    private static void boss(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("summon blackhole:head_scientist 0.5 -39 11.5 {NoAI:1b,Rotation:[180f,0f],Tags:[\"pose\"]}");
        server.runCommand("effect give @a minecraft:night_vision 600 0 true");
        server.runCommand("tp @a 0.5 -39 7.5 0 0");
        context.waitTicks(30);
        context.takeScreenshot("31_scientist");
        server.runCommand("kill @e[tag=pose]");
        context.waitTicks(30);
        server.runCommand("kill @e[type=item]");
        server.runCommand("effect clear @a minecraft:night_vision");

        BlockPos at = LAYOUT.terminal(FLOOR);
        server.runCommand("tp @a 0.5 -39 " + (at.getZ() - 14.5) + " 0 0");
        context.waitTicks(20);
        server.runOnServer(s -> ((TerminalBlockEntity) s.overworld().getBlockEntity(at))
                .use(s.getPlayerList().getPlayers().get(0)));
        server.runCommand("kill @e[type=blackhole:sanitar]");
        server.runCommand("kill @e[type=blackhole:sanitar_burner]");
        context.waitTicks(50);
        context.takeScreenshot("32_alarm_a");
        context.waitTicks(10);
        context.takeScreenshot("33_alarm_b");
        // Long enough for him to use both of his tricks.
        context.waitTicks(60);
        context.takeScreenshot("34_boss_dark");
        context.waitTicks(80);
        context.takeScreenshot("35_boss_fold");
        server.runCommand("data modify block " + at.getX() + " " + at.getY() + " " + at.getZ() + " left set value 40");
        context.waitTicks(70);
        server.runOnServer(s -> {
            if (!((TerminalBlockEntity) s.overworld().getBlockEntity(at)).critical()) {
                throw new AssertionError("the countdown did not end");
            }
        });
        context.takeScreenshot("36_critical");
        server.runOnServer(s -> {
            var found = s.overworld().getEntitiesOfClass(Sanitar.class, new AABB(at).inflate(60), Sanitar::boss);
            if (found.size() != 1) throw new AssertionError("scientists: " + found.size());
        });
        server.runCommand("kill @e[type=blackhole:head_scientist]");
        context.waitTicks(30);
        server.runOnServer(s -> {
            var items = s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(80));
            var player = s.getPlayerList().getPlayers().get(0);
            for (var item : new net.minecraft.world.item.Item[] {LabGear.RED_CARD, LabGear.GOGGLES}) {
                if (items.stream().noneMatch(e -> e.getItem().is(item))
                        && !player.getInventory().contains(new net.minecraft.world.item.ItemStack(item))) {
                    throw new AssertionError("he did not drop " + item);
                }
            }
        });
        context.takeScreenshot("37_drops");
    }

    private static void clearStaff(TestServerContext server) {
        server.runCommand("kill @e[type=blackhole:sanitar]");
        server.runCommand("kill @e[type=blackhole:sanitar_burner]");
    }
}
