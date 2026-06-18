/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Database;


/**
 *
 * @author kamogelo-sekati
 */
import java.sql.*;
import javax.sql.DataSource;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public class DatabaseConnection {
    
    private static DatabaseConnection instance;
    private DataSource dataSource;
    private final  String UserName= "spazahub_user";
    private final String URL = "jdbc:mysql://localhost:3306/spazahub?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
    private final String password = "SpazaHub@2026";
    // Private constructor for Singleton pattern
    private DatabaseConnection() {
        initializeConnectionPool();
    }
    
    // Get the single instance (thread-safe)
    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }
    
    // Initialize HikariCP connection pool (Best performance)
    private void initializeConnectionPool() {
        HikariConfig config = new HikariConfig();
       
        // Database configuration
        config.setJdbcUrl(URL);
        config.setUsername(UserName);
        config.setPassword(password);
        
        // Connection pool settings
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(5);
        config.setConnectionTimeout(30000); // 30 seconds
        config.setIdleTimeout(600000); // 10 minutes
        config.setMaxLifetime(1800000); // 30 minutes
        
        // Performance optimizations
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        
        dataSource = new HikariDataSource(config);
    }
    
    // Get connection from pool
    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }
    
    // Close connection pool
    public void closePool() {
        if (dataSource instanceof HikariDataSource) {
            ((HikariDataSource) dataSource).close();
        }
    }
    
    // Test connection
    public boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}