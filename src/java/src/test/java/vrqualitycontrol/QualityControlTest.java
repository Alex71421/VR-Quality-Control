package vrqualitycontrol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QualityControlTest {
    private DatabaseConfig config;
    private DatabaseRepository repository;
    private QualityControl control;

    @BeforeEach
    void setUp() throws IOException, SQLException {
        config = DatabaseConfig.fromEnv();
        resetDatabase(config);
        repository = new DatabaseRepository(config);
        control = repository.load();
    }

    @Test
    void t01_registerHelmetAndCreateAct() throws SQLException {
        assertTrue(control.registerHelmet("VR1-0003", 1, "P-12"));
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");

        assertEquals(5, act.getActId());
        assertEquals(1, countQuery("SELECT COUNT(*) FROM helmet WHERE serial = ?", "VR1-0003"));
        assertEquals(1, countQuery("SELECT COUNT(*) FROM control_act WHERE act_id = ?", 5));
    }

    @Test
    void t02_registerDuplicateHelmetRejected() throws SQLException {
        assertFalse(control.registerHelmet("VR1-0001", 1, "P-10"));
        assertEquals(3, countQuery("SELECT COUNT(*) FROM helmet"));
    }

    @Test
    void t03_registerHelmetWithUnknownModelFails() throws SQLException {
        assertThrows(SQLException.class, () -> control.registerHelmet("VR1-9999", 999, "P-99"));
        assertEquals(0, countQuery("SELECT COUNT(*) FROM helmet WHERE serial = ?", "VR1-9999"));
    }

    @Test
    void t04_createActTransactionRollbacksNewEmployeeOnUnknownSerial() throws SQLException {
        assertThrows(SQLException.class, () -> control.createAct("NO-SUCH", "2026-10-25", "Новиков Д. В."));
        assertEquals(0, countQuery("SELECT COUNT(*) FROM employee WHERE full_name = ?", "Новиков Д. В."));
        assertEquals(4, countQuery("SELECT COUNT(*) FROM control_act"));
    }

    @Test
    void t05_addCheckResultSavedToDb() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");

        assertTrue(control.addResult(act, control.getCheckItem(1), true, ""));
        assertEquals(1, countQuery("SELECT COUNT(*) FROM check_result WHERE act_id = ? AND item_id = ?", 5, 1));
    }

    @Test
    void t06_addDuplicateCheckResultRejected() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");

        assertTrue(control.addResult(act, control.getCheckItem(1), true, ""));
        assertFalse(control.addResult(act, control.getCheckItem(1), false, "Повтор"));
        assertEquals(1, countQuery("SELECT COUNT(*) FROM check_result WHERE act_id = ? AND item_id = ?", 5, 1));
    }

    @Test
    void t07_addFailedResultWithoutDefectRejectedByCheckConstraint() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");

        assertThrows(SQLException.class, () -> control.addResult(act, control.getCheckItem(1), false, ""));
        assertEquals(0, countQuery("SELECT COUNT(*) FROM check_result WHERE act_id = ?", 5));
    }

    @Test
    void t08_addCheckItemFromAnotherModelRejected() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");

        assertFalse(control.addResult(act, control.getCheckItem(5), true, ""));
        assertEquals(0, countQuery("SELECT COUNT(*) FROM check_result WHERE act_id = ?", 5));
    }

    @Test
    void t09_closeActAllPassedReturnsGood() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");
        control.addResult(act, control.getCheckItem(1), true, "");
        control.addResult(act, control.getCheckItem(2), true, "");
        control.addResult(act, control.getCheckItem(3), true, "");
        control.addResult(act, control.getCheckItem(4), true, "");

        assertEquals("годен", control.closeAct(act));
        assertEquals("годен", stringQuery("SELECT decision FROM control_act WHERE act_id = ?", 5));
    }

    @Test
    void t10_closeActWithDefectReturnsDefect() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");
        control.addResult(act, control.getCheckItem(1), true, "");
        control.addResult(act, control.getCheckItem(2), true, "");
        control.addResult(act, control.getCheckItem(3), true, "");
        control.addResult(act, control.getCheckItem(4), false, "Нечёткость изображения по краям");

        assertEquals("брак", control.closeAct(act));
        assertEquals("брак", stringQuery("SELECT decision FROM control_act WHERE act_id = ?", 5));
    }

    @Test
    void t11_closeEmptyActRemainsUnclosed() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");

        assertNull(control.closeAct(act));
        assertNull(stringQuery("SELECT decision FROM control_act WHERE act_id = ?", 5));
    }

    @Test
    void t12_addResultToClosedActRejected() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");
        control.addResult(act, control.getCheckItem(1), true, "");
        control.addResult(act, control.getCheckItem(2), true, "");
        control.addResult(act, control.getCheckItem(3), true, "");
        control.addResult(act, control.getCheckItem(4), true, "");
        assertEquals("годен", control.closeAct(act));

        assertFalse(control.addResult(act, control.getCheckItem(1), false, "Сколы корпуса"));
        assertEquals(4, countQuery("SELECT COUNT(*) FROM check_result WHERE act_id = ?", 5));
    }

    @Test
    void t13_persistenceAfterReloadAndDefectReport() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");
        control.addResult(act, control.getCheckItem(1), true, "");
        control.addResult(act, control.getCheckItem(2), true, "");
        control.addResult(act, control.getCheckItem(3), true, "");
        control.addResult(act, control.getCheckItem(4), false, "Нечёткость изображения по краям");
        control.closeAct(act);

        QualityControl reloaded = new DatabaseRepository(config).load();
        ControlAct persistedAct = reloaded.getAct(5);
        assertNotNull(persistedAct);
        assertEquals("брак", persistedAct.getDecision());
        assertEquals(4, persistedAct.getResults().size());

        String protocolText = capturePrint(new InspectionProtocol(persistedAct));
        assertTrue(protocolText.contains("Протокол контроля, акт 5"));
        assertTrue(protocolText.contains("Решение: брак"));

        String reportText = capturePrint(new DefectReport(reloaded.getModels(), reloaded.getActs(), "2026-10-20", "2026-10-31"));
        assertTrue(reportText.contains("VR-One - 2"));
        assertTrue(reportText.contains("VR-One Pro - 1"));

        String emptyPeriodText = capturePrint(new DefectReport(reloaded.getModels(), reloaded.getActs(), "2026-11-01", "2026-11-30"));
        assertTrue(emptyPeriodText.contains("VR-One - 0"));
        assertTrue(emptyPeriodText.contains("VR-One Pro - 0"));
    }

    @Test
    void t14_closePartiallyFilledActRemainsUnclosed() throws SQLException {
        control.registerHelmet("VR1-0003", 1, "P-12");
        ControlAct act = control.createAct("VR1-0003", "2026-10-25", "Петров И. С.");
        control.addResult(act, control.getCheckItem(1), true, "");

        assertNull(control.closeAct(act));
        assertNull(stringQuery("SELECT decision FROM control_act WHERE act_id = ?", 5));
    }

    private static void resetDatabase(DatabaseConfig config) throws IOException, SQLException {
        Path seedPath = Path.of("../../db/seed.sql");
        if (!Files.exists(seedPath)) {
            seedPath = Path.of("db/seed.sql");
        }
        String sql = Files.readString(seedPath, StandardCharsets.UTF_8);
        try (Connection conn = config.openConnection();
             Statement stmt = conn.createStatement()) {
            for (String part : sql.split(";")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
        }
    }

    private int countQuery(String sql, Object... params) throws SQLException {
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private String stringQuery(String sql, Object... params) throws SQLException {
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        }
    }

    private static String capturePrint(Report report) {
        PrintStream original = System.out;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
            report.print();
        } finally {
            System.setOut(original);
        }
        return out.toString(StandardCharsets.UTF_8);
    }
}