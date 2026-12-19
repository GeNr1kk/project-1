package qa.marches.profile;

import net.minecraft.world.level.GameType;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Lab-only driver. Compile as a separate mod in a disposable, loopback-only test instance. */
@Mod("marches_load_lab")
public class CapitalTour {
    private int tick;
    private long start;
    private boolean done, waiting;
    private static final int[][] STOPS={
        {78320,68,66240},{78238,69,66136},{78004,189,66128},
        {77929,252,66204},{77948,272,66266},{77882,274,66232}
    };
    private static final String[] PAGES={"TRADE","ADDRESSES","WORK","ADDRESSES","ADDRESSES","ADDRESSES"};
    private static final String SCENARIO=System.getProperty("marches.lab.scenario","A");
    private static final int[][] REGIONS={
        {78237,74,66409},{43894,106,77287},{73793,70,80321},{-23290,106,-16878},
        {61521,80,77828},{194186,132,9122},{83767,68,-12318},{79758,76,66059},
        {46175,59,18093},{78799,101,61868},{79617,63,65937},{-23890,91,-10795},
        {48673,89,53659},{83728,104,-14704},{1344,90,64}
    };
    private final java.util.List<net.minecraft.world.entity.Mob> cast=new java.util.ArrayList<>();
    private int exchanges;
    private int refused;
    private int waves;
    private long hits;

    private void clearWave(){
        for(var mob:cast)mob.discard();
        cast.clear();
    }
    private void wave(net.minecraft.server.level.ServerLevel level,int[] at){
        for(int i=0;i<7;i++){
            var id=net.minecraft.resources.ResourceLocation.parse(i<3?"lotr:gondor_soldier":"lotr:mordor_orc");
            var mob=(net.minecraft.world.entity.Mob)net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                    .getOptional(id).orElseThrow().create(level);
            if(mob==null)throw new IllegalStateException("Missing mob");
            mob.moveTo(at[0]+(i%3)*1.5,at[1],at[2]+(i/3)*1.5,0,0);
            mob.setPersistenceRequired();
            mob.addTag("marches_lab_wave");
            if(!level.addFreshEntity(mob))throw new IllegalStateException("Spawn failed "+id);
            if(i>=3){
                var opponent=cast.get(cast.size()-i+i%3);
                mob.setTarget(opponent);
                opponent.setTarget(mob);
            }
            cast.add(mob);
        }
        waves++;
    }
    private void market(net.minecraft.server.level.ServerPlayer p,int phase)throws Exception{
        var cmd=Class.forName("ru.middleearth.marches.MarketCommands")
                .getDeclaredMethod("runChecked",net.minecraft.server.level.ServerPlayer.class,String.class);
        cmd.setAccessible(true);
        try{
            cmd.invoke(null,p,phase==80?"buy grain 1":"sell grain 1");
            exchanges++;
        }catch(java.lang.reflect.InvocationTargetException failure){
            if(!(failure.getCause() instanceof IllegalArgumentException))throw failure;
            refused++;
        }
    }
    private void activity(net.minecraft.server.MinecraftServer server,int step,int index)throws Exception{
        var level=java.util.stream.StreamSupport.stream(server.getAllLevels().spliterator(),false)
                .filter(l->l.dimension().location().toString().equals("lotr:middle_earth")).findFirst().orElseThrow();
        int round=(tick-100)/400;
        int ordinal=0;
        if(step==0&&SCENARIO.equals("D"))clearWave();
        for(var player:server.getPlayerList().getPlayers()){
            int group=(round%2==1)?ordinal%2:0;
            int[] at=switch(SCENARIO){
                case "A" -> STOPS[index];
                case "B" -> REGIONS[(ordinal+round/3)%REGIONS.length];
                case "C" -> REGIONS[ordinal%REGIONS.length];
                case "D" -> group==0?STOPS[0]:REGIONS[1];
                case "E" -> STOPS[0];
                default -> throw new IllegalStateException("Unknown scenario");
            };
            if(step==80&&!SCENARIO.equals("C")&&(!player.serverLevel().equals(level)
                    ||player.distanceToSqr(at[0]+.5,at[1],at[2]+.5)>100))
                throw new IllegalStateException("Player did not arrive at "+java.util.Arrays.toString(at)+" actual "+player.blockPosition());
            if(step==0||SCENARIO.equals("C")){
                player.closeContainer();
                player.setGameMode((SCENARIO.equals("B")||SCENARIO.equals("C"))?GameType.SPECTATOR:GameType.CREATIVE);
                int x=at[0],y=at[1],z=at[2];
                if(SCENARIO.equals("C")){
                    double angle=2*Math.PI*((tick-100)/80%60)/60;
                    x+=(int)(Math.cos(angle)*540);
                    z+=(int)(Math.sin(angle)*540);
                    y=210;
                }
                player.teleportTo(level,x+.5,y+.04,z+.5,0,12);
            }else if(SCENARIO.equals("D")){
                if(step==80&&(ordinal==0||group==1&&ordinal==1))wave(level,at);
            }else if(step==80||step==240){
                if(SCENARIO.equals("E")||SCENARIO.equals("A")&&index==0)market(player,step);
                var menu=Class.forName("ru.middleearth.marches.TownWindow");
                var page=Class.forName("ru.middleearth.marches.TownWindow$Page");
                var open=menu.getDeclaredMethod("open",net.minecraft.server.level.ServerPlayer.class,page);
                open.setAccessible(true);
                var target=page.getField(switch(SCENARIO){
                    case "B" -> "TRIPS";
                    case "E" -> "TRADE";
                    default -> PAGES[index];
                });
                target.setAccessible(true);
                open.invoke(null,player,target.get(null));
                if(!menu.isInstance(player.containerMenu))throw new IllegalStateException("No menu");
            }else player.closeContainer();
            ordinal++;
        }
        if(step==80&&SCENARIO.equals("E")&&round%3==0){
            long begin=System.nanoTime();
            server.saveEverything(false,true,true);
            System.out.println("LAB SAVE "+server.getTickCount()+" "+(System.nanoTime()-begin));
        }
        if(step==80&&SCENARIO.equals("B")){
            var read=Class.forName("ru.middleearth.marches.Marches").getDeclaredMethod("ledger",net.minecraft.server.MinecraftServer.class);
            read.setAccessible(true);
            var ledger=read.invoke(null,server);
            var field=ledger.getClass().getDeclaredField("realm");field.setAccessible(true);
            var realm=field.get(ledger);
            var trips=realm.getClass().getDeclaredField("trips");trips.setAccessible(true);
            System.out.println("LAB TRIPS "+((java.util.List<?>)trips.get(realm)).size());
        }
        System.out.println("LAB ACTION "+SCENARIO+" "+exchanges+" "+refused+" "+waves+" "+hits);
    }
    public CapitalTour(){
        if(Boolean.getBoolean("marches.lab.capital"))NeoForge.EVENT_BUS.addListener(this::update);
    }
    private void update(ServerTickEvent.Post event){
        var server=event.getServer();
        if(done||!server.isDedicatedServer()||!"127.0.0.1".equals(server.getLocalIp()))return;
        int count=Integer.getInteger("marches.lab.count",1);
        // Avoid block updates while the shared client registries are being synchronized.
        // This phase is outside warm-up and measurement.
        if(count>1&&start==0){
            if(!waiting){
                server.tickRateManager().setFrozen(true);
                waiting=true;
            }
            if(server.getPlayerCount()==count&&tick==60)server.tickRateManager().setFrozen(false);
        }
        if(server.getPlayerCount()!=count){
            if(start!=0){System.out.println("LAB INTERRUPTED "+server.getTickCount());done=true;}
            return;
        }
        if(++tick<100)return;
        if(start==0){
            start=System.nanoTime();
            System.out.println("LAB START "+server.getTickCount()+" "+System.currentTimeMillis());
        }
        long elapsed=(System.nanoTime()-start)/1_000_000_000;
        if(elapsed>=Integer.getInteger("marches.lab.seconds",2400)){
            clearWave();
            System.out.println("LAB COMPLETE "+server.getTickCount()+" "+System.currentTimeMillis());
            done=true;
            return;
        }
        for(var mob:cast)if(mob.hurtTime==9)hits++;
        int step=(tick-100)%400;
        if(step!=0&&step!=80&&step!=160&&step!=240&&step!=320)return;
        int index=((tick-100)/400)%STOPS.length;
        try{
            if(!Boolean.getBoolean("marches.lab.recovery"))activity(server,step,index);
            System.out.println("LAB STEP "+server.getTickCount()+" "+index+" "+step+" "+count);
        }catch(Exception e){e.printStackTrace();System.out.println("LAB FAILED");done=true;}
    }
}
