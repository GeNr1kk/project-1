package ru.middleearth.marches;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class TreeKeys {
    private static final String CATEGORY="key.categories.marches";
    static final KeyMapping CAREER=new KeyMapping("key.marches.career",InputConstants.Type.KEYSYM,'U',CATEGORY);
    static final KeyMapping INVOKE=new KeyMapping("key.marches.invoke",InputConstants.Type.KEYSYM,'R',CATEGORY);
    static final KeyMapping ULTIMATE=new KeyMapping("key.marches.ultimate",InputConstants.Type.KEYSYM,'Y',CATEGORY);
    static final KeyMapping SPECIAL=new KeyMapping("key.marches.special",InputConstants.Type.KEYSYM,'X',CATEGORY);
    static final KeyMapping PARRY=new KeyMapping("key.marches.parry",InputConstants.Type.KEYSYM,'G',CATEGORY);
    static final KeyMapping STEP=new KeyMapping("key.marches.step",InputConstants.Type.KEYSYM,'V',CATEGORY);
    static final KeyMapping TALENTS=new KeyMapping("key.marches.talents",InputConstants.Type.KEYSYM,'H',CATEGORY);
    static final KeyMapping MAGIC=new KeyMapping("key.marches.magic",InputConstants.Type.KEYSYM,'J',CATEGORY);

    static final KeyMapping BOOK=new KeyMapping("key.marches.book",InputConstants.Type.KEYSYM,'O',CATEGORY);
    static final KeyMapping SWAP=new KeyMapping("key.marches.swap",InputConstants.Type.KEYSYM,'B',CATEGORY);
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){
        event.register(CAREER);event.register(INVOKE);event.register(ULTIMATE);
        event.register(TALENTS);event.register(PARRY);event.register(STEP);event.register(SPECIAL);
        event.register(MAGIC);
        event.register(SWAP);
        event.register(BOOK);
    }
    static boolean focusCareer;
    static void requestCareer(){request(true);focusCareer=true;}
    static void request(boolean paths){
        focusCareer=false;
        PacketDistributor.sendToServer(new Spellcraft.OpenTree(paths));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        boolean talents=false,magic=false,swap=false;
        while(TALENTS.consumeClick())talents=true;
        while(MAGIC.consumeClick())magic=true;
        while(SWAP.consumeClick())swap=true;
        boolean book=false;
        while(BOOK.consumeClick())book=true;
        boolean parry=false,step=false,special=false;
        while(SPECIAL.consumeClick())special=true;
        while(PARRY.consumeClick())parry=true;
        while(STEP.consumeClick())step=true;
        boolean menu=CAREER.consumeClick(),invoke=INVOKE.consumeClick(),ultimate=ULTIMATE.consumeClick();
        if(!menu&&!invoke&&!ultimate&&!special&&!parry&&!step&&!talents&&!magic&&!swap&&!book)return;
        var game=Minecraft.getInstance();
        if(game.screen!=null||game.getOverlay()!=null||game.player==null||game.player.isSpectator()
                ||!game.player.isAlive()||game.player.isSleeping()||game.player.containerMenu!=game.player.inventoryMenu)return;
        if(menu)requestCareer();
        else if(invoke||ultimate)PacketDistributor.sendToServer(new Duel.Input(ultimate?6:5));
        else if(special)PacketDistributor.sendToServer(new Duel.Input(4));
        else if(step||parry){
            int dir=!step?0:game.options.keyLeft.isDown()?1:game.options.keyRight.isDown()?2:3;
            PacketDistributor.sendToServer(new Duel.Input(dir));
        }else if(book)game.player.connection.sendCommand("marches journal");
        else if(talents||magic)request(talents);
        else if(Spellcraft.holding(game.player))PacketDistributor.sendToServer(new Spellcraft.Swap());
    }
}
