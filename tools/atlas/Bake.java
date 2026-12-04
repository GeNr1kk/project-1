package qa.marches;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.server.level.TicketType;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Build-only dedicated-server tool. It is never part of the playable release. */
@Mod("marches_atlas_baker")
public final class Bake {
    private static boolean running;
    public Bake() { NeoForge.EVENT_BUS.addListener(Bake::register); }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("restorecityblocks")
            .requires(source -> source.hasPermission(4) && source.getEntity() == null)
            .executes(context -> {
                var server = context.getSource().getServer();
                var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("lotr:middle_earth")));
                if (!server.isDedicatedServer() || level == null || level.getSeed() != 817933L)
                    throw new IllegalStateException("Expected the canonical Middle-earth build world");
                try {
                    var lookup = level.registryAccess().lookupOrThrow(Registries.BLOCK);
                    var rockStates = new HashMap<String,net.minecraft.world.level.block.state.BlockState>();
                    var mutable = new BlockPos.MutableBlockPos();
                    int restoredRock = 0;
                    for (String row : Files.readAllLines(Path.of("city-foundations.txt"))) {
                        String[] fields = row.split(" ", 5);
                        int x=Integer.parseInt(fields[0]), low=Integer.parseInt(fields[1]), z=Integer.parseInt(fields[2]), high=Integer.parseInt(fields[3]);
                        if (x<77507 || x>77726 || z<66115 || z>66227 || low<64 || high>319 || high<low)
                            throw new IOException("Invalid western ridge span");
                        var rock=rockStates.get(fields[4]);
                        if (rock==null) {
                            rock=BlockStateParser.parseForBlock(lookup,fields[4],false).blockState();
                            rockStates.put(fields[4],rock);
                        }
                        for (int y=low;y<=high;y++) {
                            mutable.set(x,y,z);
                            level.setBlock(mutable,rock,18);
                            if (level.getBlockState(mutable)!=rock) throw new IOException("Could not restore ridge at "+mutable);
                            restoredRock++;
                        }
                    }
                    System.out.println("CITY_FOUNDATION_BLOCKS " + restoredRock);
                    int count = 0;
                    for (String row : Files.readAllLines(Path.of("city-fixes.txt"))) {
                        String[] fields = row.split(" ", 4);
                        var pos = new BlockPos(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]), Integer.parseInt(fields[2]));
                        if (pos.getX() < 77552 || pos.getX() > 78639 || pos.getZ() < 65760 || pos.getZ() > 66703)
                            throw new IOException("Blueprint coordinate outside Minas Tirith");
                        var state = BlockStateParser.parseForBlock(lookup, fields[3], false).blockState();
                        level.setBlock(pos, state, 18);
                        if (level.getBlockState(pos) != state) throw new IOException("Could not restore " + pos);
                        count++;
                    }
                    server.saveEverything(true,true,true);
                    System.out.println("CITY_BLOCKS_RESTORED " + count);
                    server.halt(false);
                } catch (IOException ex) {
                    throw new UncheckedIOException(ex);
                }
                return 1;
            }));
        event.getDispatcher().register(Commands.literal("bakeall")
            .requires(source -> source.hasPermission(4) && source.getEntity() == null)
            .executes(context -> {
                if(running) return 0;
                var server=context.getSource().getServer();
                var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("lotr:middle_earth")));
                if(!server.isDedicatedServer() || level==null || level.getSeed()!=817933L)
                    throw new IllegalStateException("Atlas baking requires a dedicated Middle-earth server with seed 817933");
                running=true;
                Thread.ofPlatform().name("Marches atlas bake").start(()->{
                    try {
                        var rows=Files.readAllLines(Path.of("city-work.txt"));
                        if(rows.isEmpty()) throw new IOException("No chunks in city-work.txt");
                        for(int i=0;i<rows.size();i+=64) {
                            var batch=rows.subList(i,Math.min(i+64,rows.size())).stream().map(line->{
                                var p=line.split(" ");
                                return new ChunkPos(Integer.parseInt(p[0]),Integer.parseInt(p[1]));
                            }).toList();
                            var cache=level.getChunkSource();
                            server.submit(()->batch.forEach(p->cache.addRegionTicket(TicketType.FORCED,p,2,p))).join();
                            try {
                                var futures=batch.stream().map(p->cache.getChunkFuture(p.x,p.z,ChunkStatus.FULL,true)).toList();
                                for(var future:futures) {
                                    var result=future.join();
                                    if(!result.isSuccess())throw new IOException(result.getError());
                                }
                            } finally {
                                server.submit(()->batch.forEach(p->cache.removeRegionTicket(TicketType.FORCED,p,2,p))).join();
                            }
                            if(i%512==0) System.out.println("CITY_BAKE "+(i+batch.size())+"/"+rows.size());
                        }
                        server.execute(()->{
                            server.saveEverything(true,true,true);
                            System.out.println("CITY_BAKE_FINISHED");
                            server.halt(false);
                        });
                    } catch(Exception error) {
                        error.printStackTrace();
                        server.execute(()->server.halt(false));
                    }
                });
                return 1;
            }));
    }
}
