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
    private boolean done;
    private static final int[][] STOPS={
        {78320,68,66240},{78238,69,66136},{78004,189,66128},
        {77929,252,66204},{77948,272,66266},{77882,274,66232}
    };
    private static final String[] PAGES={"TRADE","ADDRESSES","WORK","ADDRESSES","ADDRESSES","ADDRESSES"};
    public CapitalTour(){
        if(Boolean.getBoolean("marches.lab.capital"))NeoForge.EVENT_BUS.addListener(this::update);
    }
    private void update(ServerTickEvent.Post event){
        var server=event.getServer();
        if(done||!server.isDedicatedServer()||!"127.0.0.1".equals(server.getLocalIp()))return;
        int count=Integer.getInteger("marches.lab.count",1);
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
            System.out.println("LAB COMPLETE "+server.getTickCount()+" "+System.currentTimeMillis());
            done=true;
            return;
        }
        int step=(tick-100)%400;
        if(step!=0&&step!=80&&step!=160&&step!=240&&step!=320)return;
        int index=((tick-100)/400)%STOPS.length;
        var at=STOPS[index];
        try{
            var menu=Class.forName("ru.middleearth.marches.TownWindow");
            var page=Class.forName("ru.middleearth.marches.TownWindow$Page");
            var open=menu.getDeclaredMethod("open",net.minecraft.server.level.ServerPlayer.class,page);
            open.setAccessible(true);
            for(var player:server.getPlayerList().getPlayers()){
                if(step==0){
                    player.closeContainer();
                    player.setGameMode(GameType.CREATIVE);
                    for(var level:server.getAllLevels())if(level.dimension().location().toString().equals("lotr:middle_earth"))
                        player.teleportTo(level,at[0]+.5,at[1]+.04,at[2]+.5,0,12);
                }else if(step==80||step==240){
                    var target=page.getField(PAGES[index]);
                    target.setAccessible(true);
                    open.invoke(null,player,target.get(null));
                    if(!menu.isInstance(player.containerMenu))throw new IllegalStateException("No menu");
                }else player.closeContainer();
            }
            System.out.println("LAB STEP "+server.getTickCount()+" "+index+" "+step+" "+count);
        }catch(Exception e){e.printStackTrace();System.out.println("LAB FAILED");done=true;}
    }
}
