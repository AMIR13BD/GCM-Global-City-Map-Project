# GCM Full Project (2026 Winter)

Full GCM system per the **2026-winter-project** spec. Uses the **GCM-Prototype** (server + client + DB) and adds:

- Catalog search (by city name, POI, or description)
- Customer registration and customer login
- One-time purchase and subscription purchase (up to 6 months)
- Purchase history
- Same DB as prototype (`gcm_proto`) with extra tables

---

## Quick run (simplest)

1. **One-time setup:** MySQL with DB `gcm_proto` + run `src/main/resources/schema/full_schema.sql` and add `subscription_price` to `city_price` if needed (see below).
2. **Start server:** Double-click **`run-server.bat`** (or run `.\run-server.bat` in a terminal). Builds prototype + full project, then starts server on port **55556**.
3. **Run client:** Double-click **`run-client.bat`** (or `.\run-client.bat`).

From the project root you can also run **`run-gcm-server.bat`** to start the server.

---

## Prerequisites

- Java 17+
- Maven
- MySQL with the prototype DB **gcm_proto** (from GCM-Prototype)

## Build GCM-Prototype first

Install the prototype into your local Maven repo so this project can depend on it:

```bash
cd "GCM-Prototype (1)/GCM-Prototype"
mvn clean install
cd ../..
```

## Apply full schema

Run the additional schema on the same database used by the prototype:

```bash
mysql -u root -p gcm_proto < GCM-Full-Project/src/main/resources/schema/full_schema.sql
```

**Important:** Add subscription columns to `city_price` if they are not present:

```sql
ALTER TABLE city_price ADD COLUMN subscription_price DECIMAL(10,2) DEFAULT 0;
ALTER TABLE city_price ADD COLUMN subscription_max_months INT DEFAULT 6;
```

(Run once; ignore “Duplicate column” if they already exist.)

## Manual build and run

```bash
cd "GCM-Prototype (1)/GCM-Prototype"
mvn clean install

cd ../../GCM-Full-Project
mvn clean compile
mvn exec:java -Dexec.mainClass="full.server.FullServer"
```

**Run the prototype server** (port 55555) if you still need it for the original 4 operations; the full server implements those too by delegating to the prototype’s logic.

**Run the full client:** `mvn exec:java -Dexec.mainClass="full.client.FullClient"`

## Request types

- **Delegated to GCM-Prototype:** `GET_CITIES`, `GET_CITY_MAPS`, `UPDATE_CITY_PRICE`, `LOGIN` (employee).
- **Full project:** `SEARCH_CATALOG`, `GET_APPROVED_CITIES`, `CUSTOMER_LOGIN`, `REGISTER_CUSTOMER`, `GET_MY_PURCHASES`, `PURCHASE_ONETIME`, `PURCHASE_SUBSCRIPTION`. Others (e.g. `SAVE_POI`, `SAVE_TOUR`, `GET_ACTIVITY_REPORT`, `SEND_SUPPORT_MESSAGE`) are stubbed for future implementation.

## Project layout

- `full.protocol` – `FullRequestType`, `FullRequest`
- `full.dto` – payloads and DTOs for catalog, customer, purchase
- `full.server` – `FullServer`, `FullRequestHandler` (delegates to prototype + new handlers)
- `full.server.db` – `CatalogRepository`, `CustomerRepository`, `PurchaseRepository`
- `full.client` – `FullClient` for talking to the full server

The GCM-Prototype code is **not** modified; this project only uses it as a Maven dependency.
