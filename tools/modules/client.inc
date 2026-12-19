    static boolean focusCareer;
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){
        if(Marches.solo()){e.register(TALENTS);e.register(CAREER);e.register(INVOKE);e.register(ULTIMATE);}
    }
    static void requestCareer(){request(true);focusCareer=true;}
    static void request(boolean paths){if(paths){focusCareer=false;send("paths");}}
    static void send(String cmd){
        var mc=Minecraft.getInstance();
        if(mc.player!=null&&mc.screen==null)mc.player.connection.sendCommand(cmd);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(!Marches.solo())return;
        if(TALENTS.consumeClick())request(true);
        if(CAREER.consumeClick())requestCareer();
        if(INVOKE.consumeClick())send("paths invoke");
        if(ULTIMATE.consumeClick())send("paths ultimate");
    }
}
