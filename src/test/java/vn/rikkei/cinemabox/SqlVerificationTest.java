package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SqlVerificationTest {

    @Autowired
    private JdbcTemplate jdbc;

    private String readSql(String relativePath) throws Exception {
        String raw = Files.readString(Path.of("sql", relativePath));
        return raw.replaceAll("(?m)^--.*$", "").trim().replaceAll(";$", "");
    }

    @Test
    void i1PhimThang11() throws Exception {
        List<Map<String, Object>> rows = jdbc.queryForList(readSql("intern/i1_phim_thang_11.sql"));
        assertEquals(3, rows.size());
        assertEquals("Chú Mèo Phi Hành Gia", rows.get(0).get("title"));
        assertEquals("Biệt Đội Sấm Sét", rows.get(1).get("title"));
        assertEquals("Ngôi Nhà Trong Sương", rows.get(2).get("title"));
    }

    @Test
    void i2SuatBuoiToi() throws Exception {
        List<Map<String, Object>> rows = jdbc.queryForList(readSql("intern/i2_suat_buoi_toi.sql"));
        assertFalse(rows.isEmpty());
        for (Map<String, Object> row : rows) {
            assertTrue(((Number) row.get("available_seats")).intValue() >= 1);
            assertNotNull(row.get("room_name"));
        }
    }

    @Test
    void i3VeKhachGold() throws Exception {
        List<Map<String, Object>> rows = jdbc.queryForList(readSql("intern/i3_ve_khach_gold.sql"));
        assertEquals(6, rows.size());
        assertEquals(540000L, ((Number) rows.get(0).get("total_amount")).longValue());
    }

    @Test
    void f1EmployeesConstraints() throws Exception {
        jdbc.execute("DROP TABLE IF EXISTS employees");
        jdbc.execute(readSql("fresher/f1_employees.sql"));
        try {
            jdbc.update("INSERT INTO employees (full_name, email, role, salary) VALUES ('NV 1', 'nv1@cinema.vn', 'CASHIER', 4000000)");
            Map<String, Object> row = jdbc.queryForMap("SELECT room_id, hired_at FROM employees WHERE email = 'nv1@cinema.vn'");
            assertEquals(null, row.get("room_id"));
            assertNotNull(row.get("hired_at"));

            // Trùng email
            assertThrows(DataAccessException.class, () ->
                    jdbc.update("INSERT INTO employees (full_name, email, role, salary) VALUES ('NV 2', 'nv1@cinema.vn', 'MANAGER', 5000000)"));
            // Role sai
            assertThrows(DataAccessException.class, () ->
                    jdbc.update("INSERT INTO employees (full_name, email, role, salary) VALUES ('NV 3', 'nv3@cinema.vn', 'INTERN', 5000000)"));
            // Lương < 4.000.000
            assertThrows(DataAccessException.class, () ->
                    jdbc.update("INSERT INTO employees (full_name, email, role, salary) VALUES ('NV 4', 'nv4@cinema.vn', 'TECHNICIAN', 3999999)"));
            // room_id không tồn tại
            assertThrows(DataAccessException.class, () ->
                    jdbc.update("INSERT INTO employees (full_name, email, role, room_id, salary) VALUES ('NV 5', 'nv5@cinema.vn', 'CASHIER', 999, 5000000)"));
        } finally {
            jdbc.execute("DROP TABLE IF EXISTS employees");
        }
    }

    @Test
    void f2VeTheoTheLoai() throws Exception {
        List<Map<String, Object>> rows = jdbc.queryForList(readSql("fresher/f2_ve_theo_the_loai.sql"));
        assertEquals(5, rows.size());
        Map<String, Object> last = rows.get(rows.size() - 1);
        assertEquals("COMEDY", last.get("genre"));
        assertEquals(1L, ((Number) last.get("so_phim")).longValue());
        assertEquals(1L, ((Number) last.get("so_ve")).longValue());
    }

    @Test
    void f3KhachMuaNhieu() throws Exception {
        List<Map<String, Object>> rows = jdbc.queryForList(readSql("fresher/f3_khach_mua_nhieu.sql"));
        assertEquals(3, rows.size());
        assertEquals("binh.tran@example.com", rows.get(0).get("email"));
        assertEquals(8L, ((Number) rows.get(0).get("tong_ve")).longValue());
    }
}

