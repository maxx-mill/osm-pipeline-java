package com.example.osm.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public class PipelineConfig {
    @JsonProperty("osm")
    private OsmConfig osmConfig;
    
    @JsonProperty("cleaning")
    private CleaningConfig cleaningConfig;
    
    @JsonProperty("postgis")
    private PostgisConfig postgisConfig;

    // Getters and setters
    public OsmConfig getOsmConfig() { return osmConfig; }
    public void setOsmConfig(OsmConfig osmConfig) { this.osmConfig = osmConfig; }
    
    public CleaningConfig getCleaningConfig() { return cleaningConfig; }
    public void setCleaningConfig(CleaningConfig cleaningConfig) { this.cleaningConfig = cleaningConfig; }
    
    public PostgisConfig getPostgisConfig() { return postgisConfig; }
    public void setPostgisConfig(PostgisConfig postgisConfig) { this.postgisConfig = postgisConfig; }
}
