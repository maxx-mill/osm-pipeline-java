package com.example.osm.cleaner;

import java.util.HashMap;
import java.util.Map;

import org.locationtech.jts.geom.Geometry;

/**
 * Represents a cleaned OSM feature with validated and standardized data
 */
public class CleanedOsmFeature {
    private final long id;
    private final String type;
    private final Map<String, String> tags;
    private final Geometry geometry;
    private final double area;
    private final boolean isValid;
    private final String cleaningNotes;

    public CleanedOsmFeature(long id, String type, Map<String, String> tags, 
                           Geometry geometry, double area, boolean isValid, 
                           String cleaningNotes) {
        this.id = id;
        this.type = type;
        this.tags = tags;
        this.geometry = geometry;
        this.area = area;
        this.isValid = isValid;
        this.cleaningNotes = cleaningNotes;
    }

    // Getters
    public long getId() { return id; }
    public String getType() { return type; }
    public Map<String, String> getTags() { return tags; }
    public Geometry getGeometry() { return geometry; }
    public double getArea() { return area; }
    public boolean isValid() { return isValid; }
    public String getCleaningNotes() { return cleaningNotes; }
    
    /**
     * Returns the feature attributes as a map of key-value pairs for database storage
     * This includes the tags plus some computed attributes
     */
    public Map<String, Object> getAttributes() {
        Map<String, Object> attributes = new HashMap<>();
        
        // Add all tags as attributes
        attributes.putAll(tags);
        
        // Add computed attributes
        attributes.put("osm_type", type);
        attributes.put("osm_area", area);
        attributes.put("is_valid", isValid);
        
        // Extract common attributes from tags for easier querying
        attributes.put("name", tags.get("name"));
        attributes.put("category", determineCategory());
        
        return attributes;
    }
    
    /**
     * Determines the general category of this feature based on its tags
     */
    private String determineCategory() {
        if (tags.containsKey("building")) {
            return "building";
        }
        if (tags.containsKey("highway")) {
            return "transportation";
        }
        if (tags.containsKey("landuse")) {
            return "landuse";
        }
        if (tags.containsKey("amenity")) {
            return "amenity";
        }
        if (tags.containsKey("natural")) {
            return "natural";
        }
        if (tags.containsKey("leisure")) {
            return "leisure";
        }
        if (tags.containsKey("shop")) {
            return "commercial";
        }
        return "other";
    }
}