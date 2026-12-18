import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConfig {
    private static final String URL =
            "jdbc:sqlserver://localhost:1433;"
                    + "databaseName=VehicleRentalDB;"
                    + "encrypt=true;"
                    + "trustServerCertificate=true;";

    private static final String USER = "app_user";
    private static final String PASSWORD = "AppUser@123";
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}