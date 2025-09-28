package com.example.osm.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public class OsmConfig {
    @JsonProperty("location_name")
    private String locationName;
    
    @JsonProperty("destination_folder")
    private String destinationFolder = "data/raw";
    
    @JsonProperty("timeout")
    private int timeout = 300;
    
    @JsonProperty("tags")
    private Map<String, Boolean> tags;

    // Getters and setters
    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }
    
    public String getDestinationFolder() { return destinationFolder; }
    public void setDestinationFolder(String destinationFolder) { this.destinationFolder = destinationFolder; }
    
    public int getTimeout() { return timeout; }
    public void setTimeout(int timeout) { this.timeout = timeout; }
    
    public Map<String, Boolean> getTags() { return tags; }
    public void setTags(Map<String, Boolean> tags) { this.tags = tags; }
}
