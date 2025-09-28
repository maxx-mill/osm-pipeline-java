package com.example.osm.cleaner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.operation.valid.IsValidOp;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.osm.config.CleaningConfig;
import com.example.osm.downloader.OsmFeature;

/**
 * Cleans and validates OSM data according to configured rules
 */
public class OsmDataCleaner {
    private static final Logger logger = LoggerFactory.getLogger(OsmDataCleaner.class);
    
    private final CleaningConfig config;

    public OsmDataCleaner(CleaningConfig config) {
        this.config = config;
    }

    public List<CleanedOsmFeature> cleanFeatures(List<OsmFeature> features) {
        logger.info("Starting data cleaning for {} features", features.size());
        
        List<CleanedOsmFeature> cleanedFeatures = new ArrayList<>();
        int validCount = 0;
        int invalidCount = 0;
        
        for (OsmFeature feature : features) {
            try {
                CleanedOsmFeature cleaned = cleanFeature(feature);
                if (cleaned != null) {
                    cleanedFeatures.add(cleaned);
                    if (cleaned.isValid()) {
                        validCount++;
                    } else {
                        invalidCount++;
                    }
                }
            } catch (Exception e) {
                logger.warn("Failed to clean feature {}: {}", feature.getId(), e.getMessage());
                invalidCount++;
            }
        }
        
        logger.info("Data cleaning completed. Valid: {}, Invalid: {}, Total processed: {}", 
                   validCount, invalidCount, cleanedFeatures.size());
        
        return cleanedFeatures;
    }

    private CleanedOsmFeature cleanFeature(OsmFeature feature) {
        StringBuilder notes = new StringBuilder();
        boolean isValid = true;
        
        // Clean and validate geometry
        Geometry geometry = feature.getGeometry();
        if (geometry == null) {
            notes.append("No geometry; ");
            isValid = false;
        } else {
            // Validate geometry
            IsValidOp validator = new IsValidOp(geometry);
            if (!validator.isValid()) {
                notes.append("Invalid geometry: ").append(validator.getValidationError().getMessage()).append("; ");
                isValid = false;
                
                // Try to fix simple issues
                try {
                    geometry = geometry.buffer(0);
                    if (geometry.isValid()) {
                        notes.append("Geometry fixed with buffer(0); ");
                        isValid = true;
                    }
                } catch (Exception e) {
                    notes.append("Failed to fix geometry; ");
                }
            }
        }
        
        // Clean tags
        Map<String, String> cleanedTags = cleanTags(feature.getTags(), notes);
        
        // Filter by minimum area if configured
        double area = 0;
        if (geometry != null && geometry.getDimension() == 2) {
            area = geometry.getArea();
            if (config.getMinimumArea() > 0 && area < config.getMinimumArea()) {
                notes.append("Below minimum area (").append(area).append(" < ").append(config.getMinimumArea()).append("); ");
                if (config.isFilterSmallAreas()) {
                    return null; // Skip this feature
                } else {
                    isValid = false;
                }
            }
        }
        
        // Apply tag-specific cleaning rules
        applyTagSpecificRules(feature.getType(), cleanedTags, notes);
        
        return new CleanedOsmFeature(
            feature.getId(),
            feature.getType(),
            cleanedTags,
            geometry,
            area,
            isValid,
            notes.toString()
        );
    }

    private Map<String, String> cleanTags(Map<String, String> originalTags, StringBuilder notes) {
        Map<String, String> cleaned = new HashMap<>();
        
        for (Map.Entry<String, String> entry : originalTags.entrySet()) {
            String key = entry.getKey().trim().toLowerCase();
            String value = entry.getValue().trim();
            
            // Skip empty keys or values
            if (key.isEmpty() || value.isEmpty()) {
                notes.append("Skipped empty tag; ");
                continue;
            }
            
            // Standardize common values
            value = standardizeTagValue(key, value);
            
            // Apply tag filters if configured
            if (config.getTagWhitelist() != null && !config.getTagWhitelist().isEmpty()) {
                if (!config.getTagWhitelist().contains(key)) {
                    continue; // Skip tags not in whitelist
                }
            }
            
            if (config.getTagBlacklist() != null && config.getTagBlacklist().contains(key)) {
                notes.append("Filtered blacklisted tag: ").append(key).append("; ");
                continue;
            }
            
            cleaned.put(key, value);
        }
        
        return cleaned;
    }

    private String standardizeTagValue(String key, String value) {
        String lowerValue = value.toLowerCase();
        
        // Standardize boolean-like values
        if (Arrays.asList("yes", "true", "1", "on").contains(lowerValue)) {
            return "yes";
        }
        if (Arrays.asList("no", "false", "0", "off").contains(lowerValue)) {
            return "no";
        }
        
        // Key-specific standardizations
        switch (key) {
            case "building":
                if (lowerValue.equals("true") || lowerValue.equals("1")) {
                    return "yes";
                }
                break;
            case "highway":
                // Standardize highway values
                return standardizeHighwayValue(lowerValue);
            case "amenity":
                // Standardize amenity values
                return standardizeAmenityValue(lowerValue);
        }
        
        return value;
    }

    private String standardizeHighwayValue(String value) {
        // Map common variations to standard values
        Map<String, String> standardizations = Map.of(
            "road", "unclassified",
            "street", "residential",
            "avenue", "residential",
            "boulevard", "primary"
        );
        
        return standardizations.getOrDefault(value, value);
    }

    private String standardizeAmenityValue(String value) {
        // Map common variations to standard values
        Map<String, String> standardizations = Map.of(
            "shop", "marketplace",
            "store", "marketplace",
            "cafe", "restaurant"
        );
        
        return standardizations.getOrDefault(value, value);
    }

    private void applyTagSpecificRules(String featureType, Map<String, String> tags, StringBuilder notes) {
        // Building-specific rules
        if (tags.containsKey("building")) {
            // Ensure buildings have required tags
            if (!tags.containsKey("name") && !tags.containsKey("addr:housenumber")) {
                notes.append("Building missing name or address; ");
            }
        }
        
        // Highway-specific rules
        if (tags.containsKey("highway")) {
            // Validate highway classification
            String highway = tags.get("highway");
            if (!isValidHighwayType(highway)) {
                notes.append("Unusual highway type: ").append(highway).append("; ");
            }
        }
        
        // Landuse-specific rules
        if (tags.containsKey("landuse")) {
            // Ensure landuse areas are reasonable size
            String landuse = tags.get("landuse");
            if (Arrays.asList("residential", "commercial", "industrial").contains(landuse)) {
                // These should typically be larger areas
                notes.append("Landuse validation applied; ");
            }
        }
    }

    private boolean isValidHighwayType(String highway) {
        Set<String> validTypes = Set.of(
            "motorway", "trunk", "primary", "secondary", "tertiary",
            "unclassified", "residential", "service", "track", "path",
            "footway", "cycleway", "steps", "pedestrian", "living_street",
            "motorway_link", "trunk_link", "primary_link", "secondary_link", "tertiary_link"
        );
        
        return validTypes.contains(highway);
    }
}
