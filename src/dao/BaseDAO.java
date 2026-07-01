package dao;

import db.DatabaseConnection;
import java.sql.Connection;
public abstract class BaseDAO {
    protected final Connection connection;

    protected BaseDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
    }
    protected boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}