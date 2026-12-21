package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.api.annotations.HnsProperty;

import java.util.ArrayList;
import java.util.List;

public class ApplyToConfig {

    @HnsProperty("byIdentifier")
    public List<String> byIdentifier = new ArrayList<>();

    @HnsProperty("byKeywords")
    public List<String> byKeywords = new ArrayList<>();
}
