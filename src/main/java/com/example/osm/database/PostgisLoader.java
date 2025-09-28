package com.example.osm.database;

import com.example.osm.cleaner.CleanedOsmFeature;
import com.example.osm.config.PostgisConfig;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.WKTWriter;
import org.postgresql.PGConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.*;

public class PostgisLoader {
    private static final Logger logger = LoggerFactory.getLogger(PostgisLoader.class);
    
    private final PostgisConfig config;
    private final WKTWriter wktWriter;

    public PostgisLoader(PostgisConfig config) {
        this.config = config;
        this.wktWriter = new WKTWriter();
    }

    public void loadData(List<CleanedOsmFeature> features) throws SQLException {
        logger.info("Starting data load to PostGIS for {} features", features.size());
        
        try (Connection conn = createConnection()) {
            // Enable PostGIS extension if needed
            enablePostgisExtension(conn);
            
            // Create or replace table
            createTable(conn, features);
            
            // Load data in chunks
            loadDataInChunks(conn, features);
            
            // Create indexes
            if (config.isCreateIndex()) {
                createIndexes(conn);
            }
        }
        
        logger.info("Data loading completed successfully");
    }

    private Connection createConnection() throws SQLException {
        String url = String.format("jdbc:postgresql://%s:%d/%s", 
                                  config.getHost(), config.getPort(), config.getDatabase());
        
        Properties props = new Properties();
        props.setProperty("user", config.getUser());
        props.setProperty("password", config.getPassword());
        
        Connection conn = DriverManager.getConnection(url, props);
        
        // PostGIS JDBC driver will be loaded automatically
        return conn;
    }

    private void enablePostgisExtension(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE EXTENSION IF NOT EXISTS postgis");
            logger.info("PostGIS extension enabled");
        } catch (SQLException e) {
            logger.warn("Could not enable PostGIS extension: {}", e.getMessage());
        }
    }

    private void createTable(Connection conn, List<CleanedOsmFeature> features) throws SQLException {
        String fullTableName = config.getSchema() + "." + config.getTableName();
        
        // Drop table if exists and replace mode
        if ("replace".equals(config.getIfExists())) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("DROP TABLE IF EXISTS " + fullTableName);
                logger.info("Dropped existing table: {}", fullTableName);
            }
        }
        
        // Analyze feature attributes to determine schema
        Set<String> allAttributes = new HashSet<>();
        for (CleanedOsmFeature feature : features) {
            allAttributes.addAll(feature.getAttributes().keySet());
            if (allAttributes.size() > 100) break; // Sample to avoid memory issues
        }
        
        // Create table
        StringBuilder createTableSql = new StringBuilder();
        createTableSql.append("CREATE TABLE IF NOT EXISTS ").append(fullTableName).append(" (\n");
        createTableSql.append("    id BIGSERIAL PRIMARY KEY,\n");
        createTableSql.append("    osm_id BIGINT,\n");
        createTableSql.append("    osm_type VARCHAR(20),\n");
        createTableSql.append("    category VARCHAR(50),\n");
        createTableSql.append("    name TEXT,\n");
        createTableSql.append("    building_type VARCHAR(100),\n");
        createTableSql.append("    road_type VARCHAR(100),\n");
        createTableSql.append("    amenity_type VARCHAR(100),\n");
        createTableSql.append("    land_use_type VARCHAR(100),\n");
        createTableSql.append("    natural_type VARCHAR(100),\n");
        createTableSql.append("    addr_housenumber VARCHAR(20),\n");
        createTableSql.append("    addr_street TEXT,\n");
        createTableSql.append("    addr_city VARCHAR(100),\n");
        createTableSql.append("    addr_postcode VARCHAR(20),\n");
        createTableSql.append("    geometry_type VARCHAR(50),\n");
        createTableSql.append("    area_sqm DOUBLE PRECISION,\n");
        createTableSql.append("    length_m DOUBLE PRECISION,\n");
        createTableSql.append("    num_points INTEGER,\n");
        createTableSql.append("    bbox_minx DOUBLE PRECISION,\n");
        createTableSql.append("    bbox_miny DOUBLE PRECISION,\n");
        createTableSql.append("    bbox_maxx DOUBLE PRECISION,\n");
        createTableSql.append("    bbox_maxy DOUBLE PRECISION,\n");
        createTableSql.append("    centroid_x DOUBLE PRECISION,\n");
        createTableSql.append("    centroid_y DOUBLE PRECISION,\n");
        createTableSql.append("    all_tags TEXT,\n");
        createTableSql.append("    geom ").append(config.getGeometryType()).append("(GEOMETRY, 4326)\n");
        createTableSql.append(")");
        
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(createTableSql.toString());
            logger.info("Created table: {}", fullTableName);
        }
    }

    private void loadDataInChunks(Connection conn, List<CleanedOsmFeature> features) throws SQLException {
        String fullTableName = config.getSchema() + "." + config.getTableName();
        
        String insertSql = "INSERT INTO " + fullTableName + " (" +
            "osm_id, osm_type, category, name, building_type, road_type, amenity_type, " +
            "land_use_type, natural_type, addr_housenumber, addr_street, addr_city, " +
            "addr_postcode, geometry_type, area_sqm, length_m, num_points, " +
            "bbox_minx, bbox_miny, bbox_maxx, bbox_maxy, centroid_x, centroid_y, " +
            "all_tags, geom) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,ST_GeomFromText(?, 4326))";
        
        try (PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
            conn.setAutoCommit(false);
            
            int processed = 0;
            for (CleanedOsmFeature feature : features) {
                try {
                    setParametersForFeature(pstmt, feature);
                    pstmt.addBatch();
                    processed++;
                    
                    if (processed % config.getChunkSize() == 0) {
                        pstmt.executeBatch();
                        conn.commit();
                        logger.info("Loaded {} features", processed);
                    }
                } catch (Exception e) {
                    logger.warn("Failed to load feature {}: {}", feature.getId(), e.getMessage());
                }
            }
            
            // Execute remaining batch
            pstmt.executeBatch();
            conn.commit();
            conn.setAutoCommit(true);
            
            logger.info("Successfully loaded {} features", processed);
        }
    }

    private void setParametersForFeature(PreparedStatement pstmt, CleanedOsmFeature feature) throws SQLException {
        Map<String, Object> attrs = feature.getAttributes();
        
        pstmt.setLong(1, feature.getId());
        pstmt.setString(2, (String) attrs.get("osm_type"));
        pstmt.setString(3, (String) attrs.get("category"));
        pstmt.setString(4, (String) attrs.get("name"));
        pstmt.setString(5, (String) attrs.get("building_type"));
        pstmt.setString(6, (String) attrs.get("road_type"));
        pstmt.setString(7, (String) attrs.get("amenity_type"));
        pstmt.setString(8, (String) attrs.get("land_use_type"));
        pstmt.setString(9, (String) attrs.get("natural_type"));
        pstmt.setString(10, (String) attrs.get("addr_housenumber"));
        pstmt.setString(11, (String) attrs.get("addr_street"));
        pstmt.setString(12, (String) attrs.get("addr_city"));
        pstmt.setString(13, (String) attrs.get("addr_postcode"));
        pstmt.setString(14, (String) attrs.get("geometry_type"));
        
        setDoubleParameter(pstmt, 15, attrs.get("area_sqm"));
        setDoubleParameter(pstmt, 16, attrs.get("length_m"));
        setIntParameter(pstmt, 17, attrs.get("num_points"));
        setDoubleParameter(pstmt, 18, attrs.get("bbox_minx"));
        setDoubleParameter(pstmt, 19, attrs.get("bbox_miny"));
        setDoubleParameter(pstmt, 20, attrs.get("bbox_maxx"));
        setDoubleParameter(pstmt, 21, attrs.get("bbox_maxy"));
        setDoubleParameter(pstmt, 22, attrs.get("centroid_x"));
        setDoubleParameter(pstmt, 23, attrs.get("centroid_y"));
        
        pstmt.setString(24, (String) attrs.get("all_tags"));
        pstmt.setString(25, wktWriter.write(feature.getGeometry()));
    }

    private void setDoubleParameter(PreparedStatement pstmt, int index, Object value) throws SQLException {
        if (value instanceof Number) {
            pstmt.setDouble(index, ((Number) value).doubleValue());
        } else {
            pstmt.setNull(index, Types.DOUBLE);
        }
    }

    private void setIntParameter(PreparedStatement pstmt, int index, Object value) throws SQLException {
        if (value instanceof Number) {
            pstmt.setInt(index, ((Number) value).intValue());
        } else {
            pstmt.setNull(index, Types.INTEGER);
        }
    }

    private void createIndexes(Connection conn) throws SQLException {
        String fullTableName = config.getSchema() + "." + config.getTableName();
        
        String[] indexes = {
            "CREATE INDEX IF NOT EXISTS idx_" + config.getTableName() + "_geom ON " + fullTableName + " USING GIST (geom)",
            "CREATE INDEX IF NOT EXISTS idx_" + config.getTableName() + "_osm_id ON " + fullTableName + " (osm_id)",
            "CREATE INDEX IF NOT EXISTS idx_" + config.getTableName() + "_category ON " + fullTableName + " (category)",
            "CREATE INDEX IF NOT EXISTS idx_" + config.getTableName() + "_name ON " + fullTableName + " (name) WHERE name IS NOT NULL"
        };
        
        try (Statement stmt = conn.createStatement()) {
            for (String indexSql : indexes) {
                try {
                    stmt.execute(indexSql);
                    logger.debug("Created index: {}", indexSql);
                } catch (SQLException e) {
                    logger.warn("Failed to create index: {}", e.getMessage());
                }
            }
        }
        
        logger.info("Created spatial and attribute indexes");
    }
}
