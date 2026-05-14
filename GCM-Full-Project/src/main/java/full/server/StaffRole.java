package full.server;

/**
 * Internal employee roles stored in {@code user.role}.
 */
public enum StaffRole {

    EMPLOYEE,
    MANAGER,
    CONTENT_MANAGER,
    AGENT;

    public static StaffRole parseDb(String raw) {
        if (raw == null || raw.isBlank()) {
            return EMPLOYEE;
        }
        String u = raw.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        if ("CONTENTMANAGER".equals(u)) {
            return CONTENT_MANAGER;
        }
        try {
            return StaffRole.valueOf(u);
        } catch (IllegalArgumentException e) {
            return EMPLOYEE;
        }
    }

    /** Cities & Maps workspace (browse cities, maps, pricing, edits). Agents use support only. */
    public boolean canUseCitiesAndMapsWorkspace() {
        return this == MANAGER || this == EMPLOYEE || this == CONTENT_MANAGER;
    }

    /** Approve pending map edits from employees. */
    public boolean canApproveMaps() {
        return this == MANAGER || this == CONTENT_MANAGER;
    }

    /** Direct map publish (no approval queue). */
    public boolean publishesMapsDirectly() {
        return canApproveMaps();
    }

    public boolean canAddCity() {
        return this == MANAGER || this == EMPLOYEE || this == CONTENT_MANAGER;
    }

    public boolean canManageTeamRoles() {
        return this == MANAGER;
    }

    public boolean canAddEmployeeAccount() {
        return canManageTeamRoles();
    }

    public boolean canViewCustomersList() {
        return this == MANAGER || this == EMPLOYEE;
    }

    public boolean canViewPurchasesAndActivityReports() {
        return this == MANAGER || this == EMPLOYEE;
    }

    public boolean canUseSupportInbox() {
        return this == MANAGER || this == EMPLOYEE || this == AGENT;
    }

    /** Only dedicated agents can post ticket responses to customers. */
    public boolean canRespondToSupportTickets() {
        return this == AGENT;
    }

    public boolean isAgentOnly() {
        return this == AGENT;
    }

    public boolean canEditPlacesAndTourCopy() {
        return this == MANAGER || this == EMPLOYEE || this == CONTENT_MANAGER;
    }

    /** Submit catalog price proposals queued for a manager approval (manager may self-approve in the approvals tab). */
    public boolean canProposeCatalogPriceChange() {
        return this == CONTENT_MANAGER || this == MANAGER;
    }

    /** Apply pending catalog price proposals to {@code city_price}. */
    public boolean canApproveCatalogPriceChange() {
        return this == MANAGER;
    }
}
