package full.server.db;

import full.dto.CustomerDTO;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class CustomerRepository {

    private static final String SQL_INSERT =
            "INSERT INTO customer (full_name, username, password_hash, phone, email, card_number, card_expiry, card_cvv) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_BY_USERNAME_PASSWORD =
            "SELECT customer_id, full_name, username, phone, email, card_number, card_expiry "
                    + "FROM customer WHERE username = ? AND password_hash = ?";
    private static final String SQL_USERNAME_EXISTS =
            "SELECT 1 FROM customer WHERE username = ?";
    private static final String SQL_FIND_ALL =
            "SELECT customer_id, full_name, username, phone, email, card_number, card_expiry "
                    + "FROM customer ORDER BY customer_id";
    private static final String SQL_MERGE_ROW_BY_ID =
            "SELECT full_name, username, password_hash, phone, email, card_number, card_expiry, card_cvv "
                    + "FROM customer WHERE customer_id = ?";
    private static final String SQL_UPDATE_PROFILE =
            "UPDATE customer SET full_name = ?, phone = ?, email = ?, password_hash = ?, "
                    + "card_number = ?, card_expiry = ?, card_cvv = ? WHERE customer_id = ?";

    public CustomerDTO register(String fullName, String username, String password, String phone, String email,
                                String cardNumber, String expiryInput, String cvvInput) throws Exception {
        if (usernameExists(username)) {
            throw new IllegalArgumentException("Username already exists");
        }
        ensurePaymentCardColumns();
        String cardDigits = normalizeCardDigits(cardNumber);
        if (cardDigits.length() < 13 || cardDigits.length() > 19) {
            throw new IllegalArgumentException("Card number must have 13–19 digits.");
        }
        String expiry = normalizeExpiryMmYy(expiryInput);
        String cvv = normalizeCvv(cvvInput);
        String hash = hashPassword(password);
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, fullName);
            ps.setString(2, username);
            ps.setString(3, hash);
            ps.setString(4, phone != null ? phone : "");
            ps.setString(5, email);
            ps.setString(6, cardDigits);
            ps.setString(7, expiry);
            ps.setString(8, cvv);
            ps.executeUpdate();
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) {
                int id = keys.getInt(1);
                return new CustomerDTO(id, fullName, username, phone != null ? phone : "", email,
                        maskCardDigits(cardDigits), expiry);
            }
        }
        throw new IllegalStateException("Insert did not return id");
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String maskCardDigits(String normalizedDigitsStored) {
        if (normalizedDigitsStored == null || normalizedDigitsStored.isEmpty()) {
            return "—";
        }
        String d = normalizedDigitsStored.replaceAll("\\D", "");
        if (d.length() < 4) {
            return "—";
        }
        return "···· ···· ···· " + d.substring(d.length() - 4);
    }

    private static CustomerDTO rowToCustomerDto(ResultSet rs) throws SQLException {
        String digits = nullToEmpty(rs.getString("card_number"));
        String exp = nullToEmpty(rs.getString("card_expiry")).trim();
        return new CustomerDTO(
                rs.getInt("customer_id"),
                rs.getString("full_name"),
                rs.getString("username"),
                nullToEmpty(rs.getString("phone")),
                nullToEmpty(rs.getString("email")),
                maskCardDigits(digits),
                exp
        );
    }

    /** Replace contact row; empty {@code cardNumberRaw} keeps stored payment details. Password blank = unchanged. */
    public CustomerDTO updateCustomerProfile(int customerId, String fullName, String phone, String email,
                                             String newPasswordPlain,
                                             String cardNumberRaw, String expiryRaw, String cvvRaw) throws Exception {
        String fn = fullName != null ? fullName.trim() : "";
        String em = email != null ? email.trim() : "";
        String ph = phone != null ? phone.trim() : "";
        if (fn.isEmpty()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        if (em.isEmpty()) {
            throw new IllegalArgumentException("Email is required.");
        }

        ensurePaymentCardColumns();

        try (Connection conn = DB.getConnection()) {
            boolean prevAuto = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                CustomerDTO dto;
                try (PreparedStatement psSel = conn.prepareStatement(SQL_MERGE_ROW_BY_ID)) {
                    psSel.setInt(1, customerId);
                    try (ResultSet rs = psSel.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Customer not found.");
                        }
                        String username = rs.getString("username");

                        String pwdHash = rs.getString("password_hash");
                        if (newPasswordPlain != null && !newPasswordPlain.isEmpty()) {
                            pwdHash = hashPassword(newPasswordPlain);
                        }

                        String mergedDigits = nullToEmpty(rs.getString("card_number")).trim();
                        String mergedExpiry = nullToEmpty(rs.getString("card_expiry")).trim();
                        String mergedCvv = nullToEmpty(rs.getString("card_cvv")).trim();

                        String newDigits = normalizeCardDigits(cardNumberRaw);
                        boolean expTouched =
                                expiryRaw != null && !expiryRaw.replaceAll("\\D", "").isEmpty();
                        boolean cvvTouched =
                                cvvRaw != null && !cvvRaw.replaceAll("\\D", "").isEmpty();
                        if (!newDigits.isEmpty()) {
                            if (newDigits.length() < 13 || newDigits.length() > 19) {
                                throw new IllegalArgumentException("Card number must have 13–19 digits.");
                            }
                            mergedDigits = newDigits;
                            mergedExpiry = normalizeExpiryMmYy(expiryRaw);
                            mergedCvv = normalizeCvv(cvvRaw);
                        } else if (expTouched || cvvTouched) {
                            throw new IllegalArgumentException(
                                    "Leave payment fields blank to keep your current card, or enter full card number, expiry, and CVV to replace it.");
                        }

                        try (PreparedStatement psU = conn.prepareStatement(SQL_UPDATE_PROFILE)) {
                            psU.setString(1, fn);
                            psU.setString(2, ph);
                            psU.setString(3, em);
                            psU.setString(4, pwdHash);
                            psU.setString(5, mergedDigits);
                            psU.setString(6, mergedExpiry);
                            psU.setString(7, mergedCvv);
                            psU.setInt(8, customerId);
                            int n = psU.executeUpdate();
                            if (n != 1) {
                                throw new IllegalStateException("Profile update affected no rows.");
                            }
                        }

                        dto = new CustomerDTO(customerId, fn, username, ph, em,
                                maskCardDigits(mergedDigits), mergedExpiry);
                    }
                }

                conn.commit();
                return dto;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(prevAuto);
            }
        }
    }

    private static String normalizeCardDigits(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("\\D", "");
    }

    /** Normalizes to MM/YY (five characters). */
    private static String normalizeExpiryMmYy(String raw) throws IllegalArgumentException {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("Card expiry is required when updating payment (MM / YY).");
        }
        String d = raw.replaceAll("\\D", "");
        if (d.length() != 4) {
            throw new IllegalArgumentException("Card expiry must be MM/YY (e.g. 08/27).");
        }
        int month = Integer.parseInt(d.substring(0, 2));
        int yy = Integer.parseInt(d.substring(2, 4));
        if (month < 1 || month > 12 || yy < 0 || yy > 99) {
            throw new IllegalArgumentException("Invalid expiry month or year.");
        }
        return d.substring(0, 2) + "/" + d.substring(2, 4);
    }

    private static String normalizeCvv(String raw) throws IllegalArgumentException {
        if (raw == null) {
            raw = "";
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.length() != 3) {
            throw new IllegalArgumentException("CVV must be exactly 3 digits when updating payment.");
        }
        return digits;
    }

    private static void ensurePaymentCardColumns() throws SQLException {
        try (Connection conn = DB.getConnection(); Statement st = conn.createStatement()) {
            tryAlter(st, "ALTER TABLE customer ADD COLUMN card_number VARCHAR(19) NOT NULL DEFAULT ''");
            tryAlter(st, "ALTER TABLE customer ADD COLUMN card_expiry VARCHAR(7) NOT NULL DEFAULT ''");
            tryAlter(st, "ALTER TABLE customer ADD COLUMN card_cvv VARCHAR(3) NOT NULL DEFAULT ''");
        }
    }

    private static void tryAlter(Statement st, String sql) throws SQLException {
        try {
            st.executeUpdate(sql);
        } catch (SQLException e) {
            if (isDuplicateColumn(e)) {
                return;
            }
            throw e;
        }
    }

    private static boolean isDuplicateColumn(SQLException e) {
        if (e.getErrorCode() == 1060) {
            return true;
        }
        String msg = e.getMessage();
        return msg != null && msg.toLowerCase().contains("duplicate column");
    }

    public CustomerDTO findByUsernamePassword(String username, String password) throws Exception {
        ensurePaymentCardColumns();
        String hash = hashPassword(password);
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_BY_USERNAME_PASSWORD)) {
            ps.setString(1, username);
            ps.setString(2, hash);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rowToCustomerDto(rs);
            }
        }
        return null;
    }

    public boolean usernameExists(String username) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_USERNAME_EXISTS)) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            return rs.next();
        }
    }

    /** List all customers (for employee view). Does not include password or CVV. */
    public List<CustomerDTO> findAll() throws Exception {
        ensurePaymentCardColumns();
        List<CustomerDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(rowToCustomerDto(rs));
            }
        }
        return out;
    }

    private static String hashPassword(String password) {
        return String.valueOf(password != null ? password.hashCode() : 0);
    }
}
