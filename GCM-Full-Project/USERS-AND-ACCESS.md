# Users, types, and where they are stored

## Is it related to type of user?

**Yes.** The spec (sections 6, 7, 8) defines two user types with different data and access:

| Type | Who | Where stored | Access (section 6) |
|------|-----|--------------|--------------------|
| **Employee** | Content staff, managers | `user` table | Can view **all** maps and all information |
| **Customer** | People who buy maps | `customer` table | Can view only **city maps they purchased** (by purchase type) |

So access (what you see) depends on user type.

---

## Where do we keep users?

### 1. Employees (company users)

- **Table:** `user` (in database `gcm_proto`)
- **Columns:** `user_id`, `email`, `password`
- **Used for:** Login in the GCM app (content manager / employee).
- **How to add more:**
  - **From the app:** Use “Add employee” in the menu (if added) to create a new row in `user`.
  - **From MySQL:**
    ```sql
    USE gcm_proto;
    INSERT INTO user (email, password) VALUES ('newemployee@company.com', 'their_password');
    ```

The spec says employee **registration and management** (including permissions) are done by an **external system**, not by GCM. So in GCM we only store what we need for login (email + password). Adding a new employee in GCM = adding a new row in `user` so they can log in.

### 2. Customers

- **Table:** `customer` (in database `gcm_proto`)
- **Columns:** `customer_id`, `full_name`, `username`, `password_hash`, `phone`, `email`, `created_at`
- **Related:** `purchase` table stores their purchases (city, one-time or subscription) = “client card” / purchase history.
- **How to add more:**
  - **Preferred:** Customers **register themselves** via the app (we have the API: `REGISTER_CUSTOMER`). We still need a registration screen in the GUI.
  - **From MySQL** (if you add manually):
    ```sql
    USE gcm_proto;
    INSERT INTO customer (full_name, username, password_hash, phone, email)
    VALUES ('Full Name', 'username', 'hash_of_password', '0501234567', 'customer@email.com');
    ```
    (Password is stored as hash; in code we use `String.valueOf(password.hashCode())` for the prototype.)

---

## Did we do sections 6, 7, 8?

| Spec | Done? | Notes |
|------|--------|------|
| **6 – Access** (search by city / POI / description) | Partially | Search by city name and map description exists. POI and full-text search not fully wired. |
| **6 – Employees see all** | Yes | Employee login → sees all cities and maps in the app. |
| **6 – Customers see only purchased** | No | No customer GUI yet that restricts by purchase. |
| **7 – Customer “client card”** | Partially | We have `customer` + `purchase` (purchase history). No “client card” screen. |
| **7 – Employee data in DB** | Partially | We have `user` (email, password) for login. No first name, last name, employee number, role (spec says those are in an external system). |
| **8 – Daily stats & activity report** | No | `daily_stats` table exists but we don’t fill it or show reports. |

So: **user types and where we keep them** are implemented (employees in `user`, customers in `customer` + `purchase`). **Adding more:** employees by inserting into `user` (or “Add employee” in app); customers by self-registration API (GUI still to add) or by SQL above.
