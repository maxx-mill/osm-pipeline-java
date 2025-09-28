# OSM Pipeline Java

A comprehensive Java application for downloading, cleaning, and loading OpenStreetMap (OSM) data into PostGIS databases. This tool provides an end-to-end pipeline for processing geospatial data from OSM's Overpass API.

## Features

- **OSM Data Download**: Query and download data from OpenStreetMap using the Overpass API
- **Data Cleaning**: Validate geometries, standardize tags, and filter data based on configurable rules
- **PostGIS Integration**: Load processed data into PostgreSQL/PostGIS databases
- **Flexible Configuration**: JSON-based configuration with command-line overrides
- **Command-Line Interface**: Built with PicoCLI for easy automation and scripting
- **Geometry Processing**: Uses JTS (Java Topology Suite) for robust spatial operations
- **Comprehensive Logging**: Detailed logging with configurable verbosity levels

## Requirements

- Java 11 or higher
- Maven 3.6+ (for building)
- PostgreSQL with PostGIS extension (for database loading)

## Installation

### Building from Source

```bash
git clone <repository-url>
cd osm-pipeline-java
mvn clean package
```

This creates a self-contained JAR file at `target/osm-pipeline-java-1.0-SNAPSHOT.jar`.

### Prerequisites

1. **PostgreSQL with PostGIS**: Install PostgreSQL and the PostGIS extension
   ```bash
   # On Ubuntu/Debian
   sudo apt install postgresql postgresql-contrib postgis
   
   # On macOS with Homebrew
   brew install postgresql postgis
   ```

2. **Java 11+**: Ensure Java 11 or higher is installed
   ```bash
   java -version
   ```

## Usage

### Basic Usage

```bash
java -jar target/osm-pipeline-java-1.0-SNAPSHOT.jar
```

This runs the complete pipeline using the default `config.json` file.

### Command Line Options

```bash
java -jar target/osm-pipeline-java-1.0-SNAPSHOT.jar [OPTIONS]

Options:
  -c, --config <file>     Configuration file path (default: config.json)
  -l, --location <name>   Override OSM location name
  -t, --table <name>      Override PostGIS table name
      --skip-download     Skip OSM data download step
      --skip-clean        Skip data cleaning step
      --skip-db          Skip database loading step
  -v, --verbose          Show detailed output
      --debug            Show debug traces (implies verbose)
  -h, --help             Show help message
      --version          Show version information
```

### Examples

```bash
# Basic usage with default config
java -jar osm-pipeline.jar

# Override location and table name
java -jar osm-pipeline.jar -l "Lagos, Nigeria" -t lagos_osm_data

# Skip database loading (download and clean only)
java -jar osm-pipeline.jar --skip-db

# Use custom configuration file
java -jar osm-pipeline.jar -c custom-config.json

# Verbose output for debugging
java -jar osm-pipeline.jar -v

# Download and clean only (skip database)
java -jar osm-pipeline.jar --skip-db --verbose
```

## Configuration

The application uses a JSON configuration file (`config.json` by default). Here's the structure:

```json
{
  "osm": {
    "location_name": "Ikeja, Nigeria",
    "destination_folder": "data/raw",
    "timeout": 300,
    "tags": {
      "building": true,
      "highway": true,
      "amenity": true,
      "landuse": true,
      "natural": true
    }
  },
  "cleaning": {
    "target_crs": "EPSG:4326",
    "standardize_columns": true,
    "minimum_area": 0.0,
    "filter_small_areas": false,
    "validate_geometry": true,
    "fix_geometry": true
  },
  "postgis": {
    "user": "postgres",
    "password": "password",
    "host": "localhost",
    "port": 5432,
    "database": "gis_db",
    "schema": "public",
    "table_name": "osm_data",
    "if_exists": "replace",
    "chunk_size": 5000,
    "geometry_type": "GEOMETRY",
    "create_index": true
  }
}
```

### Configuration Sections

#### OSM Section
- `location_name`: Location to download data for (resolved via Nominatim API)
- `destination_folder`: Directory to save raw OSM data (optional)
- `timeout`: Query timeout in seconds
- `tags`: OSM tags to include in the download

#### Cleaning Section
- `target_crs`: Target coordinate reference system
- `standardize_columns`: Whether to standardize column names
- `minimum_area`: Minimum area threshold for filtering
- `filter_small_areas`: Whether to filter out small areas
- `validate_geometry`: Enable geometry validation
- `fix_geometry`: Attempt to fix invalid geometries

#### PostGIS Section
- Database connection parameters
- `table_name`: Target table name
- `if_exists`: Action when table exists ("replace", "append", "fail")
- `chunk_size`: Batch size for database inserts
- `geometry_type`: PostGIS geometry column type
- `create_index`: Whether to create spatial indexes

## Architecture

The application follows a modular pipeline architecture:

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   OSM Download  │───▶│  Data Cleaning  │───▶│ PostGIS Loading │
└─────────────────┘    └─────────────────┘    └─────────────────┘
```

### Components

- **OsmDownloader**: Handles Overpass API queries and data retrieval
- **OsmDataCleaner**: Validates and standardizes OSM features
- **PostgisLoader**: Manages database schema creation and data loading
- **Configuration Classes**: Type-safe configuration management

### Data Flow

1. **Download**: Query Overpass API for OSM data based on location and tags
2. **Clean**: Validate geometries, standardize tags, and apply filters
3. **Load**: Create database schema and insert processed data

## Dependencies

- **OkHttp**: HTTP client for API communication
- **Jackson**: JSON processing and configuration parsing
- **JTS (Java Topology Suite)**: Geometry operations and validation
- **PostgreSQL JDBC**: Database connectivity
- **PostGIS JDBC**: PostGIS-specific database operations
- **PicoCLI**: Command-line interface framework
- **SLF4J + Logback**: Logging framework

## Database Schema

The application creates a PostGIS table with the following structure:

```sql
CREATE TABLE osm_data (
    osm_id BIGINT PRIMARY KEY,
    osm_type VARCHAR(20),
    category VARCHAR(50),
    name VARCHAR(255),
    tags JSONB,
    geometry GEOMETRY,
    area DOUBLE PRECISION,
    is_valid BOOLEAN,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Spatial index
CREATE INDEX idx_osm_data_geom ON osm_data USING GIST (geometry);
```

## Logging

The application uses structured logging with the following levels:

- **ERROR**: Critical errors that stop execution
- **WARN**: Non-critical issues that don't stop execution
- **INFO**: General information about pipeline progress
- **DEBUG**: Detailed information for troubleshooting

Configure logging verbosity using the `--verbose` or `--debug` flags.

## Troubleshooting

### Common Issues

1. **"Location not found" error**
   - Verify the location name is recognizable by Nominatim
   - Try more specific location names (e.g., "Lagos, Nigeria" instead of just "Lagos")

2. **Database connection errors**
   - Verify PostgreSQL is running and accessible
   - Check database credentials in config.json
   - Ensure PostGIS extension is installed: `CREATE EXTENSION IF NOT EXISTS postgis;`

3. **Out of memory errors**
   - Reduce the area of your query
   - Decrease `chunk_size` in configuration
   - Increase JVM heap size: `java -Xmx4g -jar osm-pipeline.jar`

4. **Overpass API timeout**
   - Increase the `timeout` value in configuration
   - Reduce the query area or number of tags
   - Try running during off-peak hours

### Debug Mode

Enable debug mode for detailed troubleshooting:

```bash
java -jar osm-pipeline.jar --debug
```

This provides:
- Detailed HTTP request/response logs
- Geometry processing details
- SQL statement logging
- Performance timing information

## Contributing

1. Fork the repository
2. Create a feature branch: `git checkout -b feature-name`
3. Make your changes and add tests
4. Commit your changes: `git commit -am 'Add feature'`
5. Push to the branch: `git push origin feature-name`
6. Submit a pull request

## License

This project is licensed under the MIT License. See the LICENSE file for details.

## Support

For questions, issues, or contributions:

- Create an issue in the GitHub repository
- Check the troubleshooting section above
- Review the logs with `--debug` mode enabled

## Version History

- **1.0-SNAPSHOT**: Initial release
  - OSM data download via Overpass API
  - Configurable data cleaning pipeline
  - PostGIS database integration
  - Command-line interface with multiple options