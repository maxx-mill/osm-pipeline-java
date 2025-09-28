package com.example.osm.downloader;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKTReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.osm.config.OsmConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class OsmDownloader {
    private static final Logger logger = LoggerFactory.getLogger(OsmDownloader.class);
    
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String OVERPASS_API_URL = "https://overpass-api.de/api/interpreter";
    private final String NOMINATIM_API_URL = "https://nominatim.openstreetmap.org/search";

    public OsmDownloader() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    public List<OsmFeature> downloadOsmData(OsmConfig config) throws IOException {
        logger.info("Starting OSM data download for location: {}", config.getLocationName());
        
        // First, get the bounding box for the location
        String bbox = getBoundingBox(config.getLocationName());
        logger.info("Retrieved bounding box: {}", bbox);
        
        // Build Overpass query
        String overpassQuery = buildOverpassQuery(bbox, config.getTags());
        logger.debug("Overpass query: {}", overpassQuery);
        
        // Execute query and parse results
        String response = executeOverpassQuery(overpassQuery, config.getTimeout());
        List<OsmFeature> features = parseOverpassResponse(response);
        
        // Save raw data if destination folder is specified
        if (config.getDestinationFolder() != null) {
            saveRawData(response, config.getDestinationFolder(), config.getLocationName());
        }
        
        logger.info("Downloaded {} OSM features", features.size());
        return features;
    }

    private String getBoundingBox(String locationName) throws IOException {
        String encodedLocation = URLEncoder.encode(locationName, StandardCharsets.UTF_8);
        String url = NOMINATIM_API_URL + "?q=" + encodedLocation + "&format=json&limit=1";
        
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", "OSM-Pipeline-Java/1.0")
                .build();
        
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Failed to get location data: " + response);
            }
            
            String responseBody = response.body().string();
            JsonNode locations = objectMapper.readTree(responseBody);
            
            if (locations.isEmpty()) {
                throw new IOException("Location not found: " + locationName);
            }
            
            JsonNode location = locations.get(0);
            JsonNode boundingBox = location.get("boundingbox");
            
            // Nominatim returns [south, north, west, east]
            double south = boundingBox.get(0).asDouble();
            double north = boundingBox.get(1).asDouble();
            double west = boundingBox.get(2).asDouble();
            double east = boundingBox.get(3).asDouble();
            
            return String.format("%.6f,%.6f,%.6f,%.6f", south, west, north, east);
        }
    }

    private String buildOverpassQuery(String bbox, Map<String, Boolean> tags) {
        StringBuilder query = new StringBuilder();
        query.append("[out:json][timeout:300];\n");
        query.append("(\n");
        
        for (Map.Entry<String, Boolean> tag : tags.entrySet()) {
            if (tag.getValue()) {
                String tagName = tag.getKey();
                // Add ways for each tag type
                query.append(String.format("  way[\"%s\"](bbox:%s);\n", tagName, bbox));
                // Add relations for some tag types
                if (tagName.equals("building") || tagName.equals("landuse")) {
                    query.append(String.format("  relation[\"%s\"](bbox:%s);\n", tagName, bbox));
                }
            }
        }
        
        query.append(");\n");
        query.append("out geom;\n");
        
        return query.toString();
    }

    private String executeOverpassQuery(String query, int timeout) throws IOException {
        RequestBody requestBody = RequestBody.create(
            MediaType.parse("text/plain; charset=utf-8"), query);
        
        Request request = new Request.Builder()
                .url(OVERPASS_API_URL)
                .post(requestBody)
                .header("User-Agent", "OSM-Pipeline-Java/1.0")
                .build();
        
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Overpass API request failed: " + response);
            }
            
            return response.body().string();
        }
    }

    private List<OsmFeature> parseOverpassResponse(String response) throws IOException {
        List<OsmFeature> features = new ArrayList<>();
        JsonNode root = objectMapper.readTree(response);
        JsonNode elements = root.get("elements");
        
        if (elements != null) {
            for (JsonNode element : elements) {
                try {
                    OsmFeature feature = parseElement(element);
                    if (feature != null) {
                        features.add(feature);
                    }
                } catch (Exception e) {
                    logger.warn("Failed to parse OSM element: {}", e.getMessage());
                }
            }
        }
        
        return features;
    }

    private OsmFeature parseElement(JsonNode element) {
        String type = element.get("type").asText();
        long id = element.get("id").asLong();
        
        // Extract tags
        Map<String, String> tags = new HashMap<>();
        JsonNode tagsNode = element.get("tags");
        if (tagsNode != null) {
            tagsNode.fields().forEachRemaining(entry -> 
                tags.put(entry.getKey(), entry.getValue().asText()));
        }
        
        // Extract geometry
        Geometry geometry = null;
        if ("way".equals(type)) {
            geometry = parseWayGeometry(element);
        } else if ("relation".equals(type)) {
            geometry = parseRelationGeometry(element);
        }
        
        if (geometry != null) {
            return new OsmFeature(id, type, tags, geometry);
        }
        
        return null;
    }

    private Geometry parseWayGeometry(JsonNode way) {
        // This is a simplified implementation
        // In practice, you'd need to handle complex polygons, multipolygons, etc.
        JsonNode geometry = way.get("geometry");
        if (geometry != null && geometry.isArray() && geometry.size() >= 3) {
            try {
                StringBuilder wkt = new StringBuilder("LINESTRING(");
                for (int i = 0; i < geometry.size(); i++) {
                    JsonNode point = geometry.get(i);
                    if (i > 0) wkt.append(",");
                    wkt.append(point.get("lon").asDouble())
                       .append(" ")
                       .append(point.get("lat").asDouble());
                }
                wkt.append(")");
                
                // Check if it's a closed way (building, area)
                JsonNode firstPoint = geometry.get(0);
                JsonNode lastPoint = geometry.get(geometry.size() - 1);
                if (Math.abs(firstPoint.get("lon").asDouble() - lastPoint.get("lon").asDouble()) < 0.000001 &&
                    Math.abs(firstPoint.get("lat").asDouble() - lastPoint.get("lat").asDouble()) < 0.000001) {
                    // Convert to polygon
                    wkt = new StringBuilder("POLYGON((");
                    for (int i = 0; i < geometry.size(); i++) {
                        JsonNode point = geometry.get(i);
                        if (i > 0) wkt.append(",");
                        wkt.append(point.get("lon").asDouble())
                           .append(" ")
                           .append(point.get("lat").asDouble());
                    }
                    wkt.append("))");
                }
                
                WKTReader reader = new WKTReader();
                return reader.read(wkt.toString());
            } catch (ParseException e) {
                logger.warn("Failed to parse geometry: {}", e.getMessage());
            }
        }
        return null;
    }

    private Geometry parseRelationGeometry(JsonNode relation) {
        // Simplified implementation for relations
        // In practice, you'd need to handle multipolygons properly
        return null;
    }

    private void saveRawData(String data, String destinationFolder, String locationName) throws IOException {
        Path dir = Paths.get(destinationFolder);
        Files.createDirectories(dir);
        
        String filename = locationName.replaceAll("[^a-zA-Z0-9.-]", "_") + ".json";
        Path file = dir.resolve(filename);
        
        Files.write(file, data.getBytes(StandardCharsets.UTF_8));
        logger.info("Raw data saved to: {}", file);
    }
}
