package qa.marches.probe;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.LevelResource;
import org.millenaire.building.*;
import org.millenaire.village.*;
import org.millenaire.village.path.VillagePathManager;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Isolated integrated-client regression. Never include this mod in the player profile. */
@Mod("marches_pilot_probe")
public class GateProbe {
    private int ticks, stage, id, cash, price;
    private boolean done;
    private final BlockPos gate=new BlockPos(78320,68,66240), pantry=new BlockPos(78002,189,66129);
    public GateProbe(){NeoForge.EVENT_BUS.addListener(this::tick);}
    static Field field(Object o,String name) throws Exception {
        for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass()) try {
            var f=c.getDeclaredField(name); f.setAccessible(true);return f;
        }catch(NoSuchFieldException ignored){}
        throw new NoSuchFieldException(name);
    }
    static Object get(Object o,String n)throws Exception{return field(o,n).get(o);}
    static int num(Object o,String n)throws Exception{return field(o,n).getInt(o);}
    static void check(boolean ok,String text){if(!ok)throw new IllegalStateException(text);}
    static Map<Object,Integer> goods(Object o)throws Exception{return (Map<Object,Integer>)get(o,"goods");}
    static Object good(String n)throws Exception{return Enum.valueOf((Class)Class.forName("ru.middleearth.marches.Realm$Good"),n);}
    static void quit(){var mc=Minecraft.getInstance();mc.execute(mc::stop);}
    void tick(ServerTickEvent.Post e){
        var s=e.getServer();
        if(done || s.getTickCount()%20!=0 || s.getPlayerList().getPlayers().isEmpty())return;
        var root=s.getWorldPath(LevelResource.ROOT).normalize();
        if(!root.endsWith("GateProof"))return;
        var p=s.getPlayerList().getPlayers().getFirst();var l=p.serverLevel();
        if(!l.dimension().location().toString().equals("lotr:middle_earth"))return;
        try{
            if(++ticks>130)throw new IllegalStateException("timeout stage="+stage);
            var m=Class.forName("ru.middleearth.marches.Marches").getDeclaredMethod("ledger",MinecraftServer.class);m.setAccessible(true);
            var r=get(m.invoke(null,s),"realm");var towns=(Map<?,?>)get(r,"towns");var city=towns.get("minas_tirith");
            var citizen=((Map<?,?>)get(r,"citizens")).get(p.getStringUUID());
            var vm=VillageSavedData.get(l).getVillageManager();
            var cities=vm.getAllVillages().stream().filter(v->v.getVillageTypeId().toString().equals("marches:gondor/minas_tirith")).toList();
            check(cities.size()==1,"native city count="+cities.size());
            Village v=cities.getFirst();check(v.getBuildings().size()==4 && v.getTownhall()!=null && !v.getVillagerRecords().isEmpty(),"native bindings");
            var marker=root.resolve("gate-proof.properties");
            var source=p.createCommandSourceStack().withPermission(4);
            if(stage==0){
                if(ticks<4)return;
                System.out.println("GATE_NATIVE "+v.getId()+" buildings="+v.getBuildings().size()+" residents="+v.getVillagerRecords().size()+" hall="+v.getTownhall().getId());
                var hall=v.getTownhall();field(city,"housing").setInt(city,0);
                goods(city).put(good("WOOD"),300);goods(city).put(good("STONE"),300);
                VillageGrowthManager.evaluateGrowth(l,v);
                check(!VillageGrowthManager.rushOneProject(l,v),"rush accepted");
                v.addBuilding(new BuildingInstance(BuildingId.random(),ResourceLocation.parse("marches:test"),gate,Rotation.NONE,BuildingInstance.Status.PLANNED));
                hall.startUpgrade(ResourceLocation.parse("marches:test"),2);
                hall.markUnderConstruction();v.getPathManager().recalculatePaths(l,v,true);
                check(v.getBuildings().size()==4 && hall.isOperational() && !hall.isUpgradesAllowed() && v.getPendingProject()==null && v.getTerraformProject()==null && v.computeVillageChunks().isEmpty(),"growth or chunk ticket");
                System.out.println("GATE_PRESSURE rejected extra building, upgrade, rush and path rebuild");
                if(Files.exists(marker)){
                    var data=new Properties();try(var in=Files.newInputStream(marker)){data.load(in);}
                    id=Integer.parseInt(data.getProperty("id"));cash=Integer.parseInt(data.getProperty("cash"));price=Integer.parseInt(data.getProperty("paid"));
                    check(v.getId().uuid().toString().equals(data.getProperty("village")),"village identity changed");
                    check(((List<?>)get(r,"trips")).stream().anyMatch(t->{try{return num(t,"id")==id && (boolean)get(t,"atCityGate") && num(t,"load")==32;}catch(Exception ex){throw new RuntimeException(ex);}}),"gate manifest missing after restart");
                    check(goods(city).get(good("GRAIN"))==0 && num(citizen,"coins")==cash,"premature unloading or payment");
                    stage=3;
                }else{
                    s.getCommands().performPrefixedCommand(source,"tp @s 1344 79 64");
                    s.getCommands().performPrefixedCommand(source,"give @s minecraft:wheat 32");
                    int carried=p.getInventory().countItem(Items.WHEAT);
                    s.getCommands().performPrefixedCommand(source,"marches send minas_tirith grain 32 road");
                    check(p.getInventory().countItem(Items.WHEAT)==carried-32,"player cargo not debited");
                    Object trip=((List<?>)get(r,"trips")).getLast();id=num(trip,"id");price=num(trip,"paid");cash=num(citizen,"coins");
                    goods(city).put(good("GRAIN"),0);goods(city).put(good("BREAD"),0);
                    for(Object worker:(List<?>)get(city,"residents"))if(get(worker,"job").equals("farmer"))field(worker,"employer").set(worker,"qa");
                    field(trip,"guards").setInt(trip,1);field(trip,"end").setInt(trip,num(r,"hour")+1);
                    s.getCommands().performPrefixedCommand(source,"tp @s 78322 68 66240");stage=1;
                }
            }else if(stage==1 || stage==3){
                field(r,"lastTick").setLong(r,s.overworld().getGameTime()-1000);
                stage++;
            }else if(stage==2){
                Object trip=((List<?>)get(r,"trips")).stream().filter(t->{try{return num(t,"id")==id;}catch(Exception ex){throw new RuntimeException(ex);}}).findFirst().orElseThrow();
                if(!(boolean)get(trip,"atCityGate"))return;
                var nearGate=new net.minecraft.world.phys.AABB(gate).inflate(10);
                if(l.getEntities((net.minecraft.world.entity.Entity)null,nearGate,en->en.getTags().contains("mar_trip_"+id+"_driver")).isEmpty())return;
                check(goods(city).get(good("GRAIN"))==0 && num(trip,"load")==32 && !l.getBlockState(gate.below()).isAir(),"gate before unloading");
                var clerk=l.getEntities((net.minecraft.world.entity.Entity)null,nearGate,en->en.getTags().contains("mar_gate_clerk"));
                if(clerk.isEmpty())return;
                p.interactOn(clerk.getFirst(),net.minecraft.world.InteractionHand.MAIN_HAND);
                check(p.containerMenu.getClass().getSimpleName().equals("TownWindow") && get(p.containerMenu,"page").toString().equals("COUNCIL"),"gate council");
                p.closeContainer();s.saveEverything(false,true,true);
                Files.writeString(marker,"id="+id+"\ncash="+cash+"\npaid="+price+"\nvillage="+v.getId().uuid()+"\n");
                System.out.println("GATE_CHECKPOINT trip="+id+" grain=32 town=0 council=COUNCIL pos="+gate); done=true;quit();
            }else if(stage==4){
                Object receipt=get(city,"lastDelivery");
                if(receipt==null || num(receipt,"tripId")!=id)return;
                check(num(receipt,"stockBefore")==0 && num(receipt,"stockAfter")==32 && num(receipt,"quantity")==32 && num(citizen,"coins")==cash+price,"receipt or payment mismatch");
                System.out.println("GATE_UNLOAD "+receipt+" balance="+num(citizen,"coins"));
                s.getCommands().performPrefixedCommand(source,"tp @s 78003.5 189 66127.5");stage=5;
            }else if(stage==5){
                Object batch=get(city,"lastBatch");Object receipt=get(city,"lastDelivery");
                if(batch==null || num(batch,"hour")<=num(receipt,"hour")){
                    field(r,"lastTick").setLong(r,s.overworld().getGameTime()-1000);return;
                }
                check(num(batch,"drawn")==12 && num(batch,"consumed")==12 && num(batch,"loaves")==4,"native production batch");
                var bakery=v.getBuildings().stream().filter(b->b.getChestPositions().contains(pantry)).findFirst().orElseThrow();
                check(bakery.getInventory()!=null && bakery.getInventory().getCount(l,Items.WHEAT)==0,"native bakery stock");
                int bread=p.getInventory().countItem(Items.BREAD),market=goods(city).get(good("BREAD")),coins=num(citizen,"coins");
                s.getCommands().performPrefixedCommand(source,"marches market");
                p.containerMenu.clicked(2,0,ClickType.PICKUP,p);
                check(p.getInventory().countItem(Items.BREAD)==bread+1 && goods(city).get(good("BREAD"))==market-1 && num(citizen,"coins")<coins,"market transaction");
                check(num(city,"projects")==0,"city planned construction");
                s.saveEverything(false,true,true);
                System.out.println("GATE_PASS "+batch+" market="+market+"->"+(market-1)+" silver="+coins+"->"+num(citizen,"coins"));done=true;quit();
            }
        } catch(Throwable problem){problem.printStackTrace();System.out.println("GATE_FAILED "+problem);done=true;quit();}
    }
}
