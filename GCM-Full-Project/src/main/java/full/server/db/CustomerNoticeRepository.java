package full.server.db;

import full.dto.CustomerMapNoticeDTO;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/** In-app notices to customers who purchased a city when its maps change. */
public class CustomerNoticeRepository {

    private static final String SQL_NOTIFY =
            "INSERT INTO customer_map_update_notice (customer_id, city_id, message) "
                    + "SELECT DISTINCT p.customer_id, ?, ? FROM purchase p WHERE p.city_id = ?";

    private static final String SQL_LIST =
            "SELECT n.notice_id, n.city_id, c.name, n.message, n.created_at, n.is_read "
                    + "FROM customer_map_update_notice n JOIN cities c ON c.city_id = n.city_id "
                    + "WHERE n.customer_id = ? ORDER BY n.created_at DESC LIMIT 50";

    private static final String SQL_MARK_READ =
            "UPDATE customer_map_update_notice SET is_read = 1 WHERE notice_id = ? AND customer_id = ?";

    public void notifyPurchasersOfCityChange(int cityId, String message) throws Exception {
        if (cityId <= 0 || message == null || message.isEmpty()) return;
        ApprovalQueueSchema.ensureCustomerMapUpdateNoticeTable();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_NOTIFY)) {
            ps.setInt(1, cityId);
            ps.setString(2, message);
            ps.setInt(3, cityId);
            ps.executeUpdate();
        }
    }

    public List<CustomerMapNoticeDTO> listForCustomer(int customerId) throws Exception {
        ApprovalQueueSchema.ensureCustomerMapUpdateNoticeTable();
        List<CustomerMapNoticeDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST)) {
            ps.setInt(1, customerId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new CustomerMapNoticeDTO(
                        rs.getInt("notice_id"),
                        rs.getInt("city_id"),
                        rs.getString("name"),
                        rs.getString("message"),
                        rs.getString("created_at"),
                        rs.getInt("is_read") != 0));
            }
        }
        return out;
    }

    public boolean markRead(int noticeId, int customerId) throws Exception {
        ApprovalQueueSchema.ensureCustomerMapUpdateNoticeTable();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_MARK_READ)) {
            ps.setInt(1, noticeId);
            ps.setInt(2, customerId);
            return ps.executeUpdate() == 1;
        }
    }
}
