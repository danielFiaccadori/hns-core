package net.dndats.hackersandslashers.config;

import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import me.shedaniel.autoconfig.serializer.PartitioningSerializer;
import net.dndats.hackersandslashers.HackersAndSlashers;

@Config(name = HackersAndSlashers.MODID)
public class ClientConfigWrapper extends PartitioningSerializer.GlobalData {

    @ConfigEntry.Category("client")
    @ConfigEntry.Gui.TransitiveObject
    public ClientConfig clientConfig = new ClientConfig();

}
