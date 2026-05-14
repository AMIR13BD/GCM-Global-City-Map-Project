package full.server.db;

import full.dto.SupportResponseDTO;
import full.dto.SupportTicketDTO;
import full.server.AssistantBot;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Save support ticket and run simple bot (keyword-based). Spec 10: bot responds from system info;
 * if not sufficient or human needed, forward to rep.
 */
public class SupportTicketRepository {

    private static final String SQL_INSERT = "INSERT INTO support_ticket (customer_id, message, bot_response, forwarded_to_rep) VALUES (?, ?, ?, ?)";

    public SupportResponseDTO submit(int customerId, String message) throws Exception {
        if (message == null || message.trim().isEmpty()) {
            throw new IllegalArgumentException("Message required");
        }
        AssistantBot.TicketAnalysis ta = AssistantBot.analyzeTicketSubmission(message);
        boolean forward = ta.isForwardToRep();
        String botResponse = ta.getBotReply();
        if (botResponse == null) {
            botResponse =
                    "Your inquiry has been received and will be handled by a customer service representative shortly.";
        }

        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            ps.setInt(1, customerId);
            ps.setString(2, message.trim());
            ps.setString(3, botResponse);
            ps.setInt(4, forward ? 1 : 0);
            ps.executeUpdate();
        }

        return new SupportResponseDTO(botResponse, forward);
    }

    private static final String SQL_LIST_ALL =
        "SELECT t.ticket_id AS ticket_id, t.customer_id AS customer_id, c.full_name AS customer_name, t.message AS message, " +
        " t.bot_response AS bot_response, t.forwarded_to_rep AS forwarded_to_rep, t.admin_response AS admin_response, " +
        " t.responded_at AS responded_at, t.created_at AS created_at FROM support_ticket t JOIN customer c ON c.customer_id = t.customer_id ORDER BY t.created_at DESC";
    private static final String SQL_BY_CUSTOMER =
        "SELECT t.ticket_id AS ticket_id, t.customer_id AS customer_id, c.full_name AS customer_name, t.message AS message, " +
        " t.bot_response AS bot_response, t.forwarded_to_rep AS forwarded_to_rep, t.admin_response AS admin_response, " +
        " t.responded_at AS responded_at, t.created_at AS created_at FROM support_ticket t JOIN customer c ON c.customer_id = t.customer_id WHERE t.customer_id = ? ORDER BY t.created_at DESC";
    private static final String SQL_LIST_NO_ADMIN =
        "SELECT t.ticket_id AS ticket_id, t.customer_id AS customer_id, c.full_name AS customer_name, t.message AS message, " +
        " t.bot_response AS bot_response, t.forwarded_to_rep AS forwarded_to_rep, t.created_at AS created_at FROM support_ticket t JOIN customer c ON c.customer_id = t.customer_id ";
    private static final String SQL_RESPOND = "UPDATE support_ticket SET admin_response = ?, responded_at = NOW() WHERE ticket_id = ?";
    private static final String SQL_RESPOND_NO_DATE = "UPDATE support_ticket SET admin_response = ? WHERE ticket_id = ?";

    public List<SupportTicketDTO> getAllTickets() throws Exception {
        return listTickets(SQL_LIST_ALL, null);
    }

    public List<SupportTicketDTO> getTicketsByCustomer(int customerId) throws Exception {
        return listTickets(SQL_BY_CUSTOMER, customerId);
    }

    private List<SupportTicketDTO> listTickets(String sql, Integer customerId) throws Exception {
        List<SupportTicketDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (customerId != null) ps.setInt(1, customerId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(mapRow(rs));
            }
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("admin_response")) {
                return listTicketsWithoutAdminResponse(customerId);
            }
            throw e;
        }
        return out;
    }

    private List<SupportTicketDTO> listTicketsWithoutAdminResponse(Integer customerId) throws Exception {
        String sql = SQL_LIST_NO_ADMIN + (customerId != null ? "WHERE t.customer_id = ? " : "") + "ORDER BY t.created_at DESC";
        List<SupportTicketDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (customerId != null) ps.setInt(1, customerId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new SupportTicketDTO(
                    rs.getInt("ticket_id"), rs.getInt("customer_id"), rs.getString("customer_name"),
                    rs.getString("message"), rs.getString("bot_response"), rs.getInt("forwarded_to_rep") == 1,
                    null, null, rs.getObject("created_at", LocalDateTime.class)
                ));
            }
        }
        return out;
    }

    private SupportTicketDTO mapRow(ResultSet rs) throws Exception {
        return new SupportTicketDTO(
            rs.getInt("ticket_id"),
            rs.getInt("customer_id"),
            rs.getString("customer_name"),
            rs.getString("message"),
            rs.getString("bot_response"),
            rs.getInt("forwarded_to_rep") == 1,
            rs.getString("admin_response"),
            rs.getObject("responded_at", LocalDateTime.class),
            rs.getObject("created_at", LocalDateTime.class)
        );
    }

    public boolean setAdminResponse(int ticketId, String responseText) throws Exception {
        String text = responseText != null ? responseText.trim() : "";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_RESPOND)) {
            ps.setString(1, text);
            ps.setInt(2, ticketId);
            if (ps.executeUpdate() == 1) return true;
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            if (msg.contains("responded_at") || msg.contains("Unknown column")) {
                try (Connection conn = DB.getConnection();
                     PreparedStatement ps = conn.prepareStatement(SQL_RESPOND_NO_DATE)) {
                    ps.setString(1, text);
                    ps.setInt(2, ticketId);
                    return ps.executeUpdate() == 1;
                }
            }
            throw e;
        }
        return false;
    }
}
