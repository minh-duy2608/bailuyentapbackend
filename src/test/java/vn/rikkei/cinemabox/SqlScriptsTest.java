package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SqlScriptsTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void testI1PhimHanhDong() throws IOException {
        String sql = Files.readString(Path.of("sql/intern/i1_phim_hanh_dong.sql")).trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertFalse(rows.isEmpty(), "I1 phải trả về kết quả");
        assertTrue(rows.get(0).containsKey("TITLE") || rows.get(0).containsKey("title"));
        assertTrue(rows.get(0).containsKey("RELEASE_DATE") || rows.get(0).containsKey("release_date"));
    }

    @Test
    void testI2SuatChieu0512() throws IOException {
        String sql = Files.readString(Path.of("sql/intern/i2_suat_chieu_05_12.sql")).trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertFalse(rows.isEmpty(), "I2 phải trả về kết quả");
        Map<String, Object> first = rows.get(0);
        assertTrue(first.containsKey("TITLE") || first.containsKey("title"));
        assertTrue(first.containsKey("ROOM_NAME") || first.containsKey("room_name"));
        assertTrue(first.containsKey("START_TIME") || first.containsKey("start_time"));
        assertTrue(first.containsKey("AVAILABLE_SEATS") || first.containsKey("available_seats"));
    }

    @Test
    void testI3VeCuaKhach() throws IOException {
        String sql = Files.readString(Path.of("sql/intern/i3_ve_cua_khach.sql")).trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertFalse(rows.isEmpty(), "I3 phải trả về kết quả");
        Map<String, Object> first = rows.get(0);
        assertTrue(first.containsKey("BOOKING_ID") || first.containsKey("booking_id"));
        assertTrue(first.containsKey("TITLE") || first.containsKey("title"));
        assertTrue(first.containsKey("START_TIME") || first.containsKey("start_time"));
        assertTrue(first.containsKey("QUANTITY") || first.containsKey("quantity"));
        assertTrue(first.containsKey("TOTAL_AMOUNT") || first.containsKey("total_amount"));
    }

    @Test
    void testF1Reviews() throws IOException {
        String sql = Files.readString(Path.of("sql/fresher/f1_reviews.sql")).trim();
        assertDoesNotThrow(() -> jdbcTemplate.execute(sql));
        // Thử chèn bản ghi hợp lệ
        assertDoesNotThrow(() -> jdbcTemplate.update(
                "INSERT INTO reviews (customer_id, movie_id, rating, content) VALUES (1, 1, 5, 'Phim hay')"));
        // Thử chèn trùng khách và phim -> phải vi phạm UNIQUE
        assertThrows(Exception.class, () -> jdbcTemplate.update(
                "INSERT INTO reviews (customer_id, movie_id, rating, content) VALUES (1, 1, 4, 'Đánh giá lại')"));
        // Thử chèn rating > 5 -> phải vi phạm CHECK
        assertThrows(Exception.class, () -> jdbcTemplate.update(
                "INSERT INTO reviews (customer_id, movie_id, rating, content) VALUES (2, 1, 6, 'Rating sai')"));
    }

    @Test
    void testF2DoanhThuTheoPhim() throws IOException {
        String sql = Files.readString(Path.of("sql/fresher/f2_doanh_thu_theo_phim.sql")).trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertEquals(10, rows.size(), "Phải có đủ 10 phim");
        Map<String, Object> first = rows.get(0);
        assertTrue(first.containsKey("TITLE") || first.containsKey("title"));
        assertTrue(first.containsKey("SO_VE") || first.containsKey("so_ve"));
        assertTrue(first.containsKey("DOANH_THU") || first.containsKey("doanh_thu"));
    }

    @Test
    void testF3KhachChiTieuCao() throws IOException {
        String sql = Files.readString(Path.of("sql/fresher/f3_khach_chi_tieu_cao.sql")).trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertFalse(rows.isEmpty(), "F3 phải có khách chi tiêu cao");
        Map<String, Object> first = rows.get(0);
        assertTrue(first.containsKey("FULL_NAME") || first.containsKey("full_name"));
        assertTrue(first.containsKey("EMAIL") || first.containsKey("email"));
        assertTrue(first.containsKey("SO_LAN_DAT") || first.containsKey("so_lan_dat"));
        assertTrue(first.containsKey("TONG_CHI_TIEU") || first.containsKey("tong_chi_tieu"));
    }
}
