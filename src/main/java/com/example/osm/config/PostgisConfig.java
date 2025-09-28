package com.example.osm.config;

import com.fasterxml.jackson.annotation.JsonProperty;

public class PostgisConfig {
    private String user;
    private String password;
    private String host = "localhost";
    private int port = 5432;
    private String database;
    private String schema = "public";
    
    @JsonProperty("table_name")
    private String tableName;
    
    @JsonProperty("if_exists")
    private String ifExists = "replace";
    
    @JsonProperty("chunk_size")
    private int chunkSize = 5000;
    
    @JsonProperty("geometry_type")
    private String geometryType = "GEOMETRY";
    
    @JsonProperty("create_index")
    private boolean createIndex = true;

    // Getters and setters
    public String getUser() { return user; }
    public void setUser(String user) { this.user = user; }
    
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    
    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }
    
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    
    public String getDatabase() { return database; }
    public void setDatabase(String database) { this.database = database; }
    
    public String getSchema() { return schema; }
    public void setSchema(String schema) { this.schema = schema; }
    
    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }
    
    public String getIfExists() { return ifExists; }
    public void setIfExists(String ifExists) { this.ifExists = ifExists; }
    
    public int getChunkSize() { return chunkSize; }
    public void setChunkSize(int chunkSize) { this.chunkSize = chunkSize; }
    
    public String getGeometryType() { return geometryType; }
    public void setGeometryType(String geometryType) { this.geometryType = geometryType; }
    
    public boolean isCreateIndex() { return createIndex; }
    public void setCreateIndex(boolean createIndex) { this.createIndex = createIndex; }
}
