package com.example.osm.config;

import java.util.Set;

import com.fasterxml.jackson.annotation.JsonProperty;

public class CleaningConfig {
    @JsonProperty("target_crs")
    private String targetCrs = "EPSG:4326";
    
    @JsonProperty("standardize_columns")
    private boolean standardizeColumns = true;
    
    @JsonProperty("minimum_area")
    private double minimumArea = 0.0;
    
    @JsonProperty("filter_small_areas")
    private boolean filterSmallAreas = false;
    
    @JsonProperty("tag_whitelist")
    private Set<String> tagWhitelist;
    
    @JsonProperty("tag_blacklist")
    private Set<String> tagBlacklist;
    
    @JsonProperty("validate_geometry")
    private boolean validateGeometry = true;
    
    @JsonProperty("fix_geometry")
    private boolean fixGeometry = true;

    // Getters and setters
    public String getTargetCrs() { return targetCrs; }
    public void setTargetCrs(String targetCrs) { this.targetCrs = targetCrs; }
    
    public boolean isStandardizeColumns() { return standardizeColumns; }
    public void setStandardizeColumns(boolean standardizeColumns) { this.standardizeColumns = standardizeColumns; }
    
    public double getMinimumArea() { return minimumArea; }
    public void setMinimumArea(double minimumArea) { this.minimumArea = minimumArea; }
    
    public boolean isFilterSmallAreas() { return filterSmallAreas; }
    public void setFilterSmallAreas(boolean filterSmallAreas) { this.filterSmallAreas = filterSmallAreas; }
    
    public Set<String> getTagWhitelist() { return tagWhitelist; }
    public void setTagWhitelist(Set<String> tagWhitelist) { this.tagWhitelist = tagWhitelist; }
    
    public Set<String> getTagBlacklist() { return tagBlacklist; }
    public void setTagBlacklist(Set<String> tagBlacklist) { this.tagBlacklist = tagBlacklist; }
    
    public boolean isValidateGeometry() { return validateGeometry; }
    public void setValidateGeometry(boolean validateGeometry) { this.validateGeometry = validateGeometry; }
    
    public boolean isFixGeometry() { return fixGeometry; }
    public void setFixGeometry(boolean fixGeometry) { this.fixGeometry = fixGeometry; }
}
