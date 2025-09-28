package com.example.osm;

import java.io.File;
import java.util.List;
import java.util.concurrent.Callable;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.osm.cleaner.CleanedOsmFeature;
import com.example.osm.cleaner.OsmDataCleaner;
import com.example.osm.config.PipelineConfig;
import com.example.osm.database.PostgisLoader;
import com.example.osm.downloader.OsmDownloader;
import com.example.osm.downloader.OsmFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "osm-pipeline", 
         description = "Download, clean, and load OpenStreetMap data into PostGIS",
         mixinStandardHelpOptions = true,
         version = "1.0")
public class OsmPipeline implements Callable<Integer> {
    
    private static final Logger logger = LoggerFactory.getLogger(OsmPipeline.class);

    @Option(names = {"--config", "-c"}, 
            description = "Path to configuration file", 
            defaultValue = "config.json")
    private String configPath;

    @Option(names = {"--location", "-l"}, 
            description = "Override OSM location name")
    private String locationOverride;

    @Option(names = {"--table", "-t"}, 
            description = "Override PostGIS table name")
    private String tableOverride;

    @Option(names = {"--skip-download"}, 
            description = "Skip OSM data download step")
    private boolean skipDownload;

    @Option(names = {"--skip-clean"}, 
            description = "Skip data cleaning step")
    private boolean skipClean;

    @Option(names = {"--skip-db"}, 
            description = "Skip database loading step")
    private boolean skipDb;

    @Option(names = {"--verbose", "-v"}, 
            description = "Show detailed output")
    private boolean verbose;

    @Option(names = {"--debug"}, 
            description = "Show debug traces (implies verbose)")
    private boolean debug;

    public static void main(String[] args) {
        int exitCode = new CommandLine(new OsmPipeline()).execute(args);
        System.exit(exitCode);
    }

    @Override
    public Integer call() throws Exception {
        if (debug) {
            verbose = true;
            // Set debug logging level
            System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "debug");
        } else if (verbose) {
            System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "info");
        }

        logger.info("Starting OSM Pipeline");
        logger.info("Configuration: {}", configPath);
        
        try {
            // Load configuration
            PipelineConfig config = loadConfiguration();
            
            // Apply command line overrides
            applyCommandLineOverrides(config);
            
            // Execute pipeline steps
            List<OsmFeature> rawFeatures = null;
            List<CleanedOsmFeature> cleanedFeatures = null;
            
            // Step 1: Download OSM data
            if (!skipDownload) {
                logger.info("=== Step 1: Downloading OSM data ===");
                OsmDownloader downloader = new OsmDownloader();
                rawFeatures = downloader.downloadOsmData(config.getOsmConfig());
                logger.info("Downloaded {} features", rawFeatures.size());
            } else {
                logger.info("Skipping OSM data download");
            }
            
            // Step 2: Clean data
            if (!skipClean && rawFeatures != null) {
                logger.info("=== Step 2: Cleaning OSM data ===");
                OsmDataCleaner cleaner = new OsmDataCleaner(config.getCleaningConfig());
                cleanedFeatures = cleaner.cleanFeatures(rawFeatures);
                logger.info("Cleaned {} features", cleanedFeatures.size());
            } else if (skipClean) {
                logger.info("Skipping data cleaning");
            }
            
            // Step 3: Load into database
            if (!skipDb && cleanedFeatures != null) {
                logger.info("=== Step 3: Loading into PostGIS ===");
                PostgisLoader loader = new PostgisLoader(config.getPostgisConfig());
                loader.loadData(cleanedFeatures);
                logger.info("Data loading completed");
            } else if (skipDb) {
                logger.info("Skipping database loading");
            }
            
            logger.info("OSM Pipeline completed successfully!");
            return 0;
            
        } catch (Exception e) {
            logger.error("Pipeline failed: {}", e.getMessage(), e);
            return 1;
        }
    }

    private PipelineConfig loadConfiguration() throws Exception {
        File configFile = new File(configPath);
        if (!configFile.exists()) {
            logger.error("Configuration file not found: {}", configPath);
            throw new RuntimeException("Configuration file not found: " + configPath);
        }

        ObjectMapper mapper = new ObjectMapper();
        PipelineConfig config = mapper.readValue(configFile, PipelineConfig.class);
        
        logger.info("Loaded configuration from: {}", configPath);
        if (verbose) {
            logger.info("OSM location: {}", config.getOsmConfig().getLocationName());
            logger.info("Target table: {}.{}", 
                       config.getPostgisConfig().getSchema(),
                       config.getPostgisConfig().getTableName());
        }
        
        return config;
    }

    private void applyCommandLineOverrides(PipelineConfig config) {
        if (locationOverride != null) {
            config.getOsmConfig().setLocationName(locationOverride);
            logger.info("Location override: {}", locationOverride);
        }
        
        if (tableOverride != null) {
            config.getPostgisConfig().setTableName(tableOverride);
            logger.info("Table override: {}", tableOverride);
        }
    }
}
