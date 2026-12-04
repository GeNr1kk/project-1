package ru.middleearth.marches;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/** Install the verified Anvil snapshot before any Middle-earth chunk storage opens. */
final class CitySnapshot {
    private static final String ROOT="/marches/atlas/";
    static void install(ServerAboutToStartEvent event) {
        Path dimensions=event.getServer().getWorldPath(LevelResource.ROOT).resolve("dimensions/lotr");
        Path target=dimensions.resolve("middle_earth");
        if(Files.exists(target))return;
        try(InputStream index=CitySnapshot.class.getResourceAsStream(ROOT+"manifest.tsv")) {
            if(index==null)return; // Development builds can generate the master without a snapshot.
            Files.createDirectories(dimensions);
            byte[] manifest=index.readAllBytes();
            String revision=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(manifest));
            Path stage=dimensions.resolve(".marches-atlas-"+revision);
            Files.createDirectories(stage);
            try(var reader=new BufferedReader(new InputStreamReader(new ByteArrayInputStream(manifest),StandardCharsets.UTF_8))) {
                if(!("seed="+StaticMap.SEED).equals(reader.readLine()))throw new IOException("Atlas seed mismatch");
                int count=0;
                for(String line;(line=reader.readLine())!=null;) {
                    String[] fields=line.split("\t");
                    if(fields.length!=2 || !fields[0].matches("(region|entities|poi)/(r\\.-?[0-9]+\\.-?[0-9]+\\.mca|c\\.-?[0-9]+\\.-?[0-9]+\\.mcc)")
                            || !fields[1].matches("[0-9a-f]{64}"))throw new IOException("Invalid atlas index");
                    Path file=stage.resolve(fields[0]);
                    Files.createDirectories(file.getParent());
                    var digest=MessageDigest.getInstance("SHA-256");
                    try(var source=CitySnapshot.class.getResourceAsStream(ROOT+fields[0])) {
                        if(source==null)throw new IOException("Missing atlas file "+fields[0]);
                        try(var stream=new DigestInputStream(source,digest)) {
                            Files.copy(stream,file,StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                    if(!HexFormat.of().formatHex(digest.digest()).equals(fields[1]))throw new IOException("Damaged atlas file "+fields[0]);
                    count++;
                }
                if(count==0)throw new IOException("Empty atlas");
            }
            try {
                Files.move(stage,target,StandardCopyOption.ATOMIC_MOVE);
            } catch(AtomicMoveNotSupportedException ex) {
                Files.move(stage,target);
            }
            LogUtils.getLogger().info("Installed the verified Middle-earth city snapshot");
        } catch(IOException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Could not install Middle-earth city snapshot",ex);
        }
    }
}
