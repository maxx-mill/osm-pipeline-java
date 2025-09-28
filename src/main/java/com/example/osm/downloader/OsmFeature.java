package com.example.osm.downloader;

import java.util.Map;

import org.locationtech.jts.geom.Geometry;

/**
 * Represents an OSM feature with its metadata and geometry
 */
public class OsmFeature {
    private final long id;
    private final String type;
    private final Map<String, String> tags;
    private final Geometry geometry;

    public OsmFeature(long id, String type, Map<String, String> tags, Geometry geometry) {
        this.id = id;
        this.type = type;
        this.tags = tags;
        this.geometry = geometry;
    }

    // Getters
    public long getId() { return id; }
    public String getType() { return type; }
    public Map<String, String> getTags() { return tags; }
    public Geometry getGeometry() { return geometry; }
}