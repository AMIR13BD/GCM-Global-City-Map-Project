package full.server.db;

import full.dto.PurchaseDTO;
import full.dto.PurchaseWithCustomerDTO;
import full.dto.SubscriptionReminderDTO;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class PurchaseRepository {

    private static final String SQL_GET_PRICE =
        "SELECT one_time_price, COALESCE(subscription_price, 0) AS subscription_price FROM city_price WHERE city_id = ?";
    private static final String SQL_INSERT =
        "INSERT INTO purchase (customer_id, city_id, purchase_type, amount, subscription_end_date) VALUES (?, ?, ?, ?, ?)";
    private static final String SQL_BY_CUSTOMER =
        "SELECT p.purchase_id, p.city_id, c.name AS city_name, p.purchase_type, p.amount, p.purchase_date, p.subscription_end_date " +
        "FROM purchase p JOIN cities c ON c.city_id = p.city_id WHERE p.customer_id = ? ORDER BY p.purchase_date DESC";
    private static final String SQL_ALL_PURCHASES =
        "SELECT p.purchase_id, cust.full_name AS customer_name, c.name AS city_name, p.purchase_type, p.amount, p.purchase_date " +
        "FROM purchase p JOIN customer cust ON cust.customer_id = p.customer_id JOIN cities c ON c.city_id = p.city_id ORDER BY p.purchase_date DESC";

    /** One-time purchase: subscription_end_date is null. */
    public boolean purchaseOneTime(int customerId, int cityId, double amount) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            ps.setInt(1, customerId);
            ps.setInt(2, cityId);
            ps.setString(3, "ONETIME");
            ps.setDouble(4, amount);
            ps.setObject(5, null);
            return ps.executeUpdate() == 1;
        }
    }

    /** Subscription: subscription_end_date = now + months. */
    public boolean purchaseSubscription(int customerId, int cityId, double amount, int months) throws Exception {
        LocalDateTime end = LocalDateTime.now().plusMonths(months);
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            ps.setInt(1, customerId);
            ps.setInt(2, cityId);
            ps.setString(3, "SUBSCRIPTION");
            ps.setDouble(4, amount);
            ps.setObject(5, end);
            return ps.executeUpdate() == 1;
        }
    }

    public List<PurchaseDTO> getPurchasesByCustomer(int customerId) throws Exception {
        List<PurchaseDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_BY_CUSTOMER)) {
            ps.setInt(1, customerId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new PurchaseDTO(
                    rs.getInt("purchase_id"),
                    rs.getInt("city_id"),
                    rs.getString("city_name"),
                    rs.getString("purchase_type"),
                    rs.getDouble("amount"),
                    rs.getObject("purchase_date", LocalDateTime.class),
                    rs.getObject("subscription_end_date", LocalDateTime.class)
                ));
            }
        }
        return out;
    }

    /** All purchases for admin (with customer name). */
    public List<PurchaseWithCustomerDTO> getAllPurchases() throws Exception {
        List<PurchaseWithCustomerDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_ALL_PURCHASES);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(new PurchaseWithCustomerDTO(
                    rs.getInt("purchase_id"),
                    rs.getString("customer_name"),
                    rs.getString("city_name"),
                    rs.getString("purchase_type"),
                    rs.getDouble("amount"),
                    rs.getObject("purchase_date", LocalDateTime.class)
                ));
            }
        }
        return out;
    }

    private static final String SQL_HAS_PURCHASE =
        "SELECT 1 FROM purchase WHERE customer_id = ? AND city_id = ? LIMIT 1";

    /** True if this customer already has any purchase (one-time or subscription) for this city. */
    public boolean hasPurchase(int customerId, int cityId) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_HAS_PURCHASE)) {
            ps.setInt(1, customerId);
            ps.setInt(2, cityId);
            ResultSet rs = ps.executeQuery();
            return rs.next();
        }
    }

    private static final String SQL_REMINDERS =
        "SELECT p.purchase_id, c.name AS city_name, p.subscription_end_date FROM purchase p " +
        "JOIN cities c ON c.city_id = p.city_id WHERE p.customer_id = ? AND p.purchase_type = 'SUBSCRIPTION' " +
        "AND p.subscription_end_date IS NOT NULL AND p.subscription_end_date >= NOW() " +
        "AND p.subscription_end_date <= DATE_ADD(NOW(), INTERVAL 7 DAY) " +
        "AND NOT EXISTS (SELECT 1 FROM subscription_reminder r WHERE r.purchase_id = p.purchase_id)";
    private static final String SQL_MARK_REMINDER = "INSERT INTO subscription_reminder (purchase_id, reminder_sent_at) VALUES (?, NOW())";

    /** Subscriptions ending within the next 7 days that we haven't reminded yet (one reminder per purchase). */
    public List<SubscriptionReminderDTO> getSubscriptionReminders(int customerId) throws Exception {
        List<SubscriptionReminderDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_REMINDERS)) {
            ps.setInt(1, customerId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new SubscriptionReminderDTO(
                    rs.getInt("purchase_id"),
                    rs.getString("city_name"),
                    rs.getObject("subscription_end_date", LocalDateTime.class)
                ));
            }
        }
        return out;
    }

    public void markReminderSent(int purchaseId) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_MARK_REMINDER)) {
            ps.setInt(1, purchaseId);
            ps.executeUpdate();
        }
    }

    /** Get one-time and subscription price for a city. */
    public double[] getCityPrice(int cityId) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_GET_PRICE)) {
            ps.setInt(1, cityId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new double[] { rs.getDouble("one_time_price"), rs.getDouble("subscription_price") };
            }
        }
        return new double[] { 0, 0 };
    }
}
