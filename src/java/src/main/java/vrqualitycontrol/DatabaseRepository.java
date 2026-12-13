package vrqualitycontrol;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class DatabaseRepository {
    private final DatabaseConfig config;

    public DatabaseRepository(DatabaseConfig config) {
        this.config = config;
    }

    public QualityControl load() throws SQLException {
        try (Connection conn = config.openConnection()) {
            Map<Integer, HelmetModel> models = loadModels(conn);
            Map<Integer, CheckItem> checkItems = loadCheckItems(conn, models);
            Map<String, Helmet> helmets = loadHelmets(conn, models);
            Map<Integer, Employee> employees = loadEmployees(conn);
            Map<Integer, ControlAct> actsById = loadActs(conn, helmets, employees);
            loadResults(conn, actsById, checkItems);

            return new QualityControl(
                    models,
                    checkItems,
                    helmets,
                    employees,
                    new ArrayList<>(actsById.values()),
                    this
            );
        }
    }

    public void insertHelmet(String serial, int modelId, String batch) throws SQLException {
        String sql = "INSERT INTO helmet (serial, model_id, batch) VALUES (?, ?, ?)";
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, serial);
            ps.setInt(2, modelId);
            ps.setString(3, batch);
            ps.executeUpdate();
        }
    }

    public int[] createAct(String serial, String date, String inspectorName) throws SQLException {
        try (Connection conn = config.openConnection()) {
            conn.setAutoCommit(false);
            try {
                int employeeId = findOrInsertEmployee(conn, inspectorName);
                int actId = insertAct(conn, serial, date, employeeId);
                conn.commit();
                return new int[]{actId, employeeId};
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public void insertCheckResult(int actId, int itemId, boolean passed, String defect) throws SQLException {
        String sql = "INSERT INTO check_result (act_id, item_id, passed, defect) VALUES (?, ?, ?, ?)";
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, actId);
            ps.setInt(2, itemId);
            ps.setBoolean(3, passed);
            ps.setString(4, defect);
            ps.executeUpdate();
        }
    }

    public void updateActDecision(int actId, String decision) throws SQLException {
        String sql = "UPDATE control_act SET decision = ? WHERE act_id = ?";
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, decision);
            ps.setInt(2, actId);
            ps.executeUpdate();
        }
    }

    private int findOrInsertEmployee(Connection conn, String fullName) throws SQLException {
        String findSql = "SELECT employee_id FROM employee WHERE full_name = ?";
        try (PreparedStatement ps = conn.prepareStatement(findSql)) {
            ps.setString(1, fullName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("employee_id");
                }
            }
        }

        String insertSql = "INSERT INTO employee (full_name) VALUES (?) RETURNING employee_id";
        try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setString(1, fullName);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt("employee_id");
            }
        }
    }

    private int insertAct(Connection conn, String serial, String date, int employeeId) throws SQLException {
        String sql = "INSERT INTO control_act (serial, act_date, inspector_id, decision) VALUES (?, ?, ?, NULL) RETURNING act_id";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, serial);
            ps.setDate(2, Date.valueOf(date));
            ps.setInt(3, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt("act_id");
            }
        }
    }

    private Map<Integer, HelmetModel> loadModels(Connection conn) throws SQLException {
        Map<Integer, HelmetModel> models = new LinkedHashMap<>();
        String sql = "SELECT model_id, name FROM helmet_model ORDER BY model_id";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int modelId = rs.getInt("model_id");
                models.put(modelId, new HelmetModel(modelId, rs.getString("name")));
            }
        }
        return models;
    }

    private Map<Integer, CheckItem> loadCheckItems(Connection conn, Map<Integer, HelmetModel> models) throws SQLException {
        Map<Integer, CheckItem> checkItems = new LinkedHashMap<>();
        String sql = "SELECT item_id, model_id, name FROM check_item ORDER BY item_id";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int itemId = rs.getInt("item_id");
                HelmetModel model = models.get(rs.getInt("model_id"));
                checkItems.put(itemId, new CheckItem(itemId, model, rs.getString("name")));
            }
        }
        return checkItems;
    }

    private Map<String, Helmet> loadHelmets(Connection conn, Map<Integer, HelmetModel> models) throws SQLException {
        Map<String, Helmet> helmets = new LinkedHashMap<>();
        String sql = "SELECT serial, model_id, batch FROM helmet ORDER BY serial";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String serial = rs.getString("serial");
                HelmetModel model = models.get(rs.getInt("model_id"));
                helmets.put(serial, new Helmet(serial, model, rs.getString("batch")));
            }
        }
        return helmets;
    }

    private Map<Integer, Employee> loadEmployees(Connection conn) throws SQLException {
        Map<Integer, Employee> employees = new LinkedHashMap<>();
        String sql = "SELECT employee_id, full_name FROM employee ORDER BY employee_id";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int employeeId = rs.getInt("employee_id");
                employees.put(employeeId, new Employee(employeeId, rs.getString("full_name")));
            }
        }
        return employees;
    }

    private Map<Integer, ControlAct> loadActs(Connection conn,
                                              Map<String, Helmet> helmets,
                                              Map<Integer, Employee> employees) throws SQLException {
        Map<Integer, ControlAct> acts = new LinkedHashMap<>();
        String sql = "SELECT act_id, serial, act_date, inspector_id, decision FROM control_act ORDER BY act_id";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int actId = rs.getInt("act_id");
                Helmet helmet = helmets.get(rs.getString("serial"));
                String date = rs.getDate("act_date").toString();
                Employee inspector = employees.get(rs.getInt("inspector_id"));
                String decision = rs.getString("decision");
                acts.put(actId, new ControlAct(actId, helmet, date, inspector, decision));
            }
        }
        return acts;
    }

    private void loadResults(Connection conn,
                             Map<Integer, ControlAct> actsById,
                             Map<Integer, CheckItem> checkItems) throws SQLException {
        String sql = "SELECT act_id, item_id, passed, defect FROM check_result ORDER BY act_id, item_id";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ControlAct act = actsById.get(rs.getInt("act_id"));
                CheckItem item = checkItems.get(rs.getInt("item_id"));
                act.loadResult(item, rs.getBoolean("passed"), rs.getString("defect"));
            }
        }
    }
}