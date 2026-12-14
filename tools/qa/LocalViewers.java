package qa.marches.profile;

import io.netty.channel.ChannelHandlerContext;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.protocol.common.*;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Non-rendering companions for our disposable offline localhost load lab only. */
@EventBusSubscriber(modid="marches_load_lab",value=Dist.CLIENT)
public final class LocalViewers {
    private static final List<Viewer> viewers=new ArrayList<>();
    private static int ticks;
    private static long sampled;
    @SubscribeEvent public static void after(ClientTickEvent.Post event){
        int count=Integer.getInteger("marches.lab.viewers",0);
        if(count<0||count>14)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||mc.getCurrentServer()==null
                ||!"127.0.0.1:25785".equals(mc.getCurrentServer().ip))return;
        if(System.nanoTime()-sampled>5_000_000_000L){
            sampled=System.nanoTime();
            System.out.println("LAB FPS "+System.currentTimeMillis()+" "+mc.getFps());
        }
        for(var c:viewers)if(c.isConnected()&&!c.playing)c.tick();
        if(++ticks%90!=0||viewers.size()>=count)return;
        String name="LabGuest"+(viewers.size()+1);
        var conn=new Viewer(name);
        viewers.add(conn);
        var data=new ServerData("Test","127.0.0.1:25785",ServerData.Type.OTHER);
        var login=new ClientHandshakePacketListenerImpl(conn,mc,data,null,false,Duration.ZERO,msg->{},null);
        Connection.connect(new InetSocketAddress("127.0.0.1",25785),false,conn).syncUninterruptibly();
        conn.initiateServerboundPlayConnection("127.0.0.1",25785,login);
        conn.send(new ServerboundHelloPacket(name,UUID.randomUUID()));
        System.out.println("VIEWER START "+name);
    }
    private static final class Viewer extends Connection {
        final String name;
        volatile boolean playing;
        Viewer(String name){super(PacketFlow.CLIENTBOUND);this.name=name;}
        @Override protected void channelRead0(ChannelHandlerContext ctx,Packet<?> packet){
            if(packet instanceof ClientboundLoginPacket){
                playing=true;
                System.out.println("VIEWER IN WORLD "+name);
            }
            if(!playing){super.channelRead0(ctx,packet);return;}
            receive(packet);
        }
        void receive(Packet<?> msg){
            if(msg instanceof ClientboundBundlePacket group){
                for(var item:group.subPackets())receive(item);
            }else if(msg instanceof ClientboundKeepAlivePacket keep){
                send(new ServerboundKeepAlivePacket(keep.getId()));
            }else if(msg instanceof ClientboundPingPacket ping){
                send(new ServerboundPongPacket(ping.getId()));
            }else if(msg instanceof ClientboundPlayerPositionPacket pos){
                send(new ServerboundAcceptTeleportationPacket(pos.getId()));

            }else if(msg instanceof ClientboundChunkBatchFinishedPacket){
                send(new ServerboundChunkBatchReceivedPacket(4f));
            }else if(msg instanceof ClientboundDisconnectPacket reason){
                System.out.println("VIEWER DISCONNECT "+name+" "+reason.reason().getString());
                disconnect(reason.reason());
            }
        }
    }
}
